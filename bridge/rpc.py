"""One app server shared by the paired app and its local Codex TUI."""
import asyncio
import json
import os
import tempfile
try:
    from websockets.asyncio.client import unix_connect
    from websockets.exceptions import ConnectionClosed
except ImportError:
    unix_connect = None
    ConnectionClosed = ConnectionError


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
        self.socket = None
        self.channel = None
        self.outbox = None
        self.writer = None
        self.transport = None

    async def connect(self):
        async with self.guard:
            if self.proc and self.proc.returncode is None:
                return
            if self.proc:
                await self.reader
            env = {k: v for k, v in os.environ.items() if k not in
                   ('CODEX_THREAD_ID', 'CODEX_SESSION_ID', 'CODEX_TOOL_CALL_ID')}
            # A private, short-lived socket has no TCP listener. Older
            # installations retain stdio support until websockets is available.
            self.transport = tempfile.TemporaryDirectory(prefix='px-') if unix_connect else None
            self.socket = os.path.join(self.transport.name,'rpc.sock') if self.transport else None
            endpoint = 'unix://'+self.socket if self.socket else 'stdio://'
            self.proc = await asyncio.create_subprocess_exec(
                'codex', 'app-server', '--listen', endpoint,
                env=env, cwd=os.path.expanduser('~'), limit=64 << 20,
                stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE if not self.socket else asyncio.subprocess.DEVNULL,
                stderr=asyncio.subprocess.DEVNULL)
            if self.socket:
                try:
                    for _ in range(150):
                        if self.proc.returncode is not None:
                            raise Error('本机 Codex 服务无法启动')
                        if os.path.exists(self.socket):
                            break
                        await asyncio.sleep(.04)
                    self.channel = await unix_connect(self.socket, 'ws://localhost/rpc',
                        max_size=64<<20, open_timeout=5, compression=None, ping_interval=None)
                except BaseException:
                    if self.proc.returncode is None:
                        self.proc.terminate()
                    await self.proc.wait()
                    self.proc = self.socket = None
                    self.transport.cleanup()
                    self.transport = None
                    raise
                self.outbox = asyncio.Queue()
                self.writer = asyncio.create_task(self.write(self.channel,self.outbox))
            self.reader = asyncio.create_task(self.listen(self.proc))
            try:
                init = await self.call('initialize', {'clientInfo': {
                    'name': 'pixel_codex', 'title': 'Pixel Codex', 'version': '3.2.1'}, 'capabilities': {'experimentalApi':True,'requestAttestation':False}})
                self.version = init.get('userAgent', '').split(' ')[0]
                self.send({'method': 'initialized'})
            except BaseException:
                if self.proc and self.proc.returncode is None:
                    self.proc.terminate()
                raise

    async def write(self, channel, outbox):
        try:
            while True:
                await channel.send(await outbox.get())
        except ConnectionClosed:
            pass

    async def packets(self, proc, channel):
        if channel:
            try:
                async for raw in channel:
                    yield raw
            except ConnectionClosed:
                pass
        else:
            while raw := await proc.stdout.readline():
                yield raw

    def send(self, obj):
        if not self.proc or self.proc.stdin.is_closing():
            raise Error('Codex 已断开，请刷新会话')
        raw = json.dumps(obj, ensure_ascii=False)
        if self.channel:
            self.outbox.put_nowait(raw)
        else:
            self.proc.stdin.write(raw.encode() + b'\n')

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
            async for raw in self.packets(proc,self.channel):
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
                self.proc = self.channel = self.socket = None
                if self.writer:
                    self.writer.cancel()
                    self.writer = self.outbox = None
                if self.transport:
                    self.transport.cleanup()
                    self.transport = None
                for f in self.pending.values():
                    if not f.done():
                        f.set_exception(Error('Codex 已断开，请核对会话状态'))
                self.disconnected()
