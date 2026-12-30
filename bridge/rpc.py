"""Own one Codex process. Only Unix pipes carry the App Server protocol."""
import asyncio
import json
import os


class Error(Exception):
    """Safe to display in the paired application."""


class Codex:
    def __init__(self, on_message, on_exit):
        self.notice = on_message
        self.disconnected = on_exit
        self.pending = {}
        self.serial = 0
        self.guard = asyncio.Lock()
        self.proc = None
        self.version = ''

    async def connect(self):
        async with self.guard:
            if self.proc and self.proc.returncode is None:
                return
            env = {k: v for k, v in os.environ.items() if k not in
                   ('CODEX_THREAD_ID', 'CODEX_SESSION_ID', 'CODEX_TOOL_CALL_ID')}
            self.proc = await asyncio.create_subprocess_exec(
                'codex', 'app-server', '--listen', 'stdio://',
                env=env, cwd=os.path.expanduser('~'), limit=64 << 20,
                stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE,
                stderr=asyncio.subprocess.DEVNULL)
            self.reader = asyncio.create_task(self.listen(self.proc))
            try:
                init = await self.call('initialize', {'clientInfo': {
                    'name': 'pixel_codex', 'title': 'Pixel Codex', 'version': '2.7.2'}, 'capabilities': {'experimentalApi':True,'requestAttestation':False}})
                self.version = init.get('userAgent', '').split(' ')[0]
                self.send({'method': 'initialized'})
            except BaseException:
                if self.proc and self.proc.returncode is None:
                    self.proc.terminate()
                raise

    def send(self, obj):
        if not self.proc or self.proc.stdin.is_closing():
            raise Error('Codex 已断开，请刷新会话')
        self.proc.stdin.write(json.dumps(obj, ensure_ascii=False).encode() + b'\n')

    async def call(self, method, params):
        self.serial += 1
        rid = self.serial
        reply = self.pending[rid] = asyncio.get_running_loop().create_future()
        try:
            self.send(dict(id=rid, method=method, params=params))
            return await asyncio.wait_for(reply, 35)
        finally:
            self.pending.pop(rid, None)

    async def listen(self, proc):
        try:
            while raw := await proc.stdout.readline():
                packet = json.loads(raw)
                if 'method' in packet:
                    self.notice(packet)
                    continue
                f = self.pending.get(packet.get('id'))
                if f and not f.done():
                    if 'error' in packet:
                        f.set_exception(Error(packet['error'].get('message', 'Codex 请求失败')[:360]))
                    else:
                        f.set_result(packet.get('result', {}))
        finally:
            if proc.returncode is None:
                proc.terminate()
            if proc is self.proc:
                self.proc = None
                for f in self.pending.values():
                    if not f.done():
                        f.set_exception(Error('Codex 已断开，请核对会话状态'))
                self.disconnected()
