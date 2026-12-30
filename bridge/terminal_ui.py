"""Use Termux's own terminal, IME, shortcuts and font with the paired server."""
import asyncio
import json
import os
from pathlib import Path
import secrets
import sys


def run_in_termux(path):
    """The Termux session owns the TTY. The private socket only controls lifetime."""
    import signal
    import socket
    import subprocess
    import threading
    if not os.isatty(0):
        return
    with socket.socket(socket.AF_UNIX) as link:
        link.settimeout(8)
        link.connect(path)
        with link.makefile('rb') as f:
            config = json.loads(f.readline(32768))
        link.settimeout(None)
        env = os.environ.copy()
        for key in ('CODEX_THREAD_ID', 'CODEX_SESSION_ID', 'CODEX_TOOL_CALL_ID', 'NO_COLOR'):
            env.pop(key, None)
        if config['home']:
            env['CODEX_HOME'] = config['home']
        cmd = [config['codex'], 'resume', '--remote', 'unix://' + config['server'],
               config['thread']]
        with subprocess.Popen(cmd, cwd=config['cwd'], env=env) as tui:
            # Ctrl+C belongs to the foreground TUI, never to this supervisor.
            signal.signal(signal.SIGINT, signal.SIG_IGN)
            link.sendall(b'ready\n')

            def disconnected():
                try:
                    link.recv(1)
                except OSError:
                    pass
                if tui.poll() is None:
                    tui.terminate()
                    try:
                        tui.wait(timeout=2)
                    except subprocess.TimeoutExpired:
                        tui.kill()

            threading.Thread(target=disconnected, daemon=True).start()
            tui.wait()


if __name__ == '__main__':
    try:
        run_in_termux(sys.argv[1])
    except (OSError, ValueError):
        print('本机连接已结束，请从 Pixel Codex 重新打开。')
    sys.exit(0)


from rpc import Error


class Terminal:
    def __init__(self, owner, thread, cwd, mode):
        self.owner, self.thread, self.cwd, self.mode = owner, thread, cwd, mode
        self.connected = asyncio.Event()
        self.done = asyncio.Event()
        self.server = self.writer = self.timer = None

    @property
    def alive(self):
        return not self.done.is_set()

    async def launch(self, path):
        # Called under Termux's own UID. No RUN_COMMAND grants, shell strings,
        # arbitrary commands or app-provided arguments cross the Intent boundary.
        prefix = Path(sys.executable).parent
        args = ['-I', '-S', str(Path(__file__).resolve()), path]
        if any(',' in arg for arg in args):
            raise Error('终端服务路径不能含有逗号')
        proc = await asyncio.create_subprocess_exec(
            prefix / 'am', 'startservice', '-n', 'com.termux/.app.TermuxService',
            '-a', 'com.termux.service_execute', '-d', 'com.termux.file:' + sys.executable,
            '--esa', 'com.termux.execute.arguments', ','.join(args),
            '--es', 'com.termux.execute.cwd', str(Path.home()),
            '--es', 'com.termux.execute.session_action', '2',
            '--ez', 'com.termux.execute.background', 'false',
            stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.STDOUT)
        try:
            msg, _ = await asyncio.wait_for(proc.communicate(), 6)
        except BaseException:
            if proc.returncode is None:
                proc.kill()
                await proc.wait()
            raise
        if proc.returncode or b'Error' in msg or b'Exception' in msg:
            raise Error('无法启动 Termux 会话，请检查本机 Termux 版本')

    async def start(self):
        rpc = self.owner.rpc
        self.socket = rpc.socket
        path = str(Path(self.socket).with_name('tty-' + secrets.token_hex(8)))
        try:
            self.server = await asyncio.start_unix_server(self.attach, path)
            self.timer = asyncio.get_running_loop().call_later(15, self.close)
            await self.launch(path)
            if not self.alive:
                raise Error('终端已退出，请重试')
        except BaseException:
            self.close()
            raise

    async def attach(self, reader, writer):
        if not self.alive or self.writer or self.socket != self.owner.rpc.socket:
            writer.close()
            return
        self.writer = writer
        self.server.close()
        try:
            config = dict(thread=self.thread, cwd=self.cwd, server=self.socket,
                          home=os.getenv('CODEX_HOME'), codex=str(Path(sys.executable).with_name('codex')))
            writer.write(json.dumps(config).encode() + b'\n')
            if await reader.readline() != b'ready\n' or not self.alive:
                return
            self.timer.cancel()
            self.connected.set()
            await reader.read(1)
        except OSError:
            pass
        finally:
            self.close()

    def close(self):
        if self.timer:
            self.timer.cancel()
        if self.server:
            self.server.close()
        if self.writer:
            self.writer.close()
        self.done.set()


class Console:
    def __init__(self, owner):
        self.owner = owner
        self.session = None
        self.guard = asyncio.Lock()

    def close(self):
        if self.session:
            self.session.close()
            self.session = None

    def owns(self, tid):
        return self.session and self.session.alive and self.session.thread == tid

    async def release(self, tid):
        async with self.guard:
            if not self.owns(tid):
                return
            status = await self.owner.check_thread(tid, self.session.cwd)
            if status['status']['type'] == 'active':
                raise Error('Termux 正在执行，请返回终端查看进度')
            self.close()

    async def open(self, d, tid, cwd):
        w = self.owner
        if not w.rpc.socket:
            raise Error('本机服务缺少 websockets 支持，请更新服务')
        if not isinstance(tid, str) or not tid or tid.startswith('-'):
            raise Error('请先打开已保存的会话')
        async with self.guard:
            if tid in w.starting or w.titles.busy(tid):
                raise Error('会话正在初始化，请稍后重试')
            state = await w.check_thread(tid, cwd)
            active = state['status']['type'] == 'active'
            mode = None if active else await w.permissions(d, cwd)
            old = self.session
            if old and old.alive:
                if old.thread == tid and old.cwd == cwd and (active or old.mode == mode):
                    return dict(thread=tid, reused=True)
                if old.thread != tid and (await w.check_thread(old.thread, old.cwd))['status']['type'] == 'active':
                    raise Error('另一个终端任务仍在执行')
                self.close()
            if not active:
                sandbox, approval, reviewer, policy = mode
                options = dict(threadId=tid, cwd=cwd, excludeTurns=True, sandbox=sandbox,
                               approvalPolicy=approval, approvalsReviewer=reviewer)
                for attempt in range(2):
                    reply = await w.rpc.call('thread/resume', options)
                    if reply.get('cwd') != cwd or reply['thread']['id'] != tid:
                        raise Error('会话与项目不一致')
                    if (reply.get('approvalPolicy') == approval and reply.get('approvalsReviewer') == reviewer
                            and reply['sandbox']['type'] == policy['type']):
                        break
                    if attempt or (await w.check_thread(tid, cwd))['status']['type'] == 'active':
                        raise Error('会话权限不一致，请在对话中核对')
                    await w.rpc.call('thread/unsubscribe', dict(threadId=tid))
            if tid in w.starting:
                raise Error('正在提交，请稍后再试')
            s = Terminal(w, tid, cwd, mode)
            await s.start()
            self.session = s
            return dict(thread=tid, reused=False)
