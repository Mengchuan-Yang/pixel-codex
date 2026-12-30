"""A bounded PTY for the official Codex client on the private app-server socket."""
import asyncio
import base64
import fcntl
import os
import pty
import secrets
import struct
import sys
import termios
from rpc import Error


def dimensions(d):
    cols, rows = d['cols'], d['rows']
    if type(cols) is not int or type(rows) is not int or not (12 <= cols <= 400 and 3 <= rows <= 240):
        raise Error('终端尺寸无效')
    return struct.pack('HHHH', rows, cols, 0, 0)


class Terminal:
    def __init__(self, owner, thread, cwd):
        self.owner = owner
        self.thread = thread
        self.cwd = cwd
        self.key = secrets.token_hex(16)
        self.fd = self.proc = self.timer = None
        self.output = bytearray()
        self.first = self.sequence = self.idle_errors = 0
        self.ready = asyncio.Event()
        self.writing = asyncio.Lock()
        self.loop = asyncio.get_running_loop()

    async def start(self, d):
        size = dimensions(d)
        env = {k: v for k, v in os.environ.items() if k not in
               ('CODEX_THREAD_ID','CODEX_SESSION_ID','CODEX_TOOL_CALL_ID','NO_COLOR')}
        env.update(TERM='xterm-256color', COLORTERM='truecolor')
        self.fd, slave = pty.openpty()
        try:
            fcntl.ioctl(slave, termios.TIOCSWINSZ, size)
            os.set_blocking(self.fd, False)
            # openpty() ran in the parent. Acquire the slave in the new
            # session so the kernel delivers SIGWINCH after IME/split resize.
            # Exec in a fresh interpreter, avoiding preexec_fn in a threaded host.
            self.proc = await asyncio.create_subprocess_exec(
                sys.executable,'-I','-S','-c',
                'import fcntl,os,sys,termios;fcntl.ioctl(0,termios.TIOCSCTTY,0);os.execvp(sys.argv[1],sys.argv[1:])',
                'codex','resume','--remote','unix://'+self.owner.rpc.socket,
                '--no-alt-screen',self.thread,stdin=slave,stdout=slave,stderr=slave,
                cwd=self.cwd,env=env,start_new_session=True)
            self.loop.add_reader(self.fd,self.drain)
            self.renew()
            asyncio.create_task(self.reap())
        except BaseException:
            self.close()
            raise
        finally:
            os.close(slave)

    async def reap(self):
        await self.proc.wait()
        if self.fd is not None:
            self.drain()
        self.close()

    def drain(self):
        try:
            chunk = os.read(self.fd,65536)
        except BlockingIOError:
            return
        except OSError:
            chunk = b''
        if not chunk:
            self.loop.remove_reader(self.fd)
            return
        self.output.extend(chunk)
        extra = len(self.output) - 2097152
        if extra > 0:
            del self.output[:extra]
            self.first += extra
        self.ready.set()

    def renew(self):
        if self.timer:
            self.timer.cancel()
        if self.fd is not None:
            self.timer = self.loop.call_later(120,self.expire)

    def expire(self):
        asyncio.create_task(self.check_idle())

    async def check_idle(self):
        timer = self.timer
        if self.fd is None:
            return
        try:
            state = await self.owner.check_thread(self.thread,self.cwd)
        except Exception:
            if timer is self.timer:
                self.idle_errors += 1
                if self.idle_errors >= 2:
                    self.close()
                else:
                    self.renew()
            return
        if timer is self.timer:
            self.idle_errors = 0
            if state['status']['type']=='active':
                self.renew()
            else:
                self.close()

    def close(self):
        if self.timer:
            self.timer.cancel()
            self.timer = None
        if self.fd is not None:
            self.loop.remove_reader(self.fd)
            self.loop.remove_writer(self.fd)
            os.close(self.fd)
            self.fd = None
        if self.proc and self.proc.returncode is None:
            try:
                self.proc.terminate()
            except ProcessLookupError:
                pass
        self.ready.set()

    async def poll(self, d):
        offset = d['offset']
        if type(offset) is not int or offset<0 or offset>self.first+len(self.output):
            raise Error('终端位置已失效')
        if offset==self.first+len(self.output) and self.fd is not None:
            self.ready.clear()
            try:
                await asyncio.wait_for(self.ready.wait(),20)
            except TimeoutError:
                pass
        if offset<self.first:
            raise Error('终端输出超过缓冲区，请重新打开')
        start = offset-self.first
        chunk = self.output[start:start+65536]
        return dict(data=base64.b64encode(chunk).decode(),offset=offset+len(chunk),
                    exited=self.fd is None and start+len(chunk)==len(self.output))

    async def input(self,d):
        text=d['text']
        if not isinstance(text,str) or len(text)>65536 or type(d['sequence']) is not int:
            raise Error('终端输入无效')
        async with self.writing:
            if d['sequence']!=self.sequence:
                raise Error('输入已发送或次序发生变化，请核对终端')
            self.sequence+=1
            data=memoryview(text.encode())
            while data:
                if self.fd is None:
                    raise Error('终端已退出')
                try:
                    data=data[os.write(self.fd,data):]
                except BlockingIOError:
                    resume=asyncio.Event()
                    self.loop.add_writer(self.fd,resume.set)
                    try:
                        await asyncio.wait_for(resume.wait(),3)
                    finally:
                        if self.fd is not None:
                            self.loop.remove_writer(self.fd)
        return {}


class Console:
    def __init__(self, owner):
        self.owner=owner
        self.session=None
        self.guard=asyncio.Lock()

    def close(self):
        if self.session:
            self.session.close()
            self.session=None

    async def release(self,tid):
        async with self.guard:
            s=self.session
            if not s or s.thread!=tid:
                return
            status=await self.owner.check_thread(tid,s.cwd)
            if status['status']['type']=='active':
                raise Error('CLI 正在执行，请返回 CLI 查看进度')
            self.close()

    async def open(self,d,tid,cwd):
        w=self.owner
        if not w.rpc.socket:
            raise Error('本机服务缺少 websockets 支持，请更新服务')
        if not isinstance(tid,str) or not tid or tid.startswith('-'):
            raise Error('请先打开已保存的会话')
        async with self.guard:
            if tid in w.starting or w.titles.busy(tid):
                raise Error('会话正在初始化，请稍后重试')
            state=await w.check_thread(tid,cwd)
            if self.session and self.session.fd is not None:
                old=self.session
                if old.thread!=tid and (await w.check_thread(old.thread,old.cwd))['status']['type']=='active':
                    raise Error('另一个 CLI 任务仍在执行')
            if state['status']['type']!='active':
                sandbox,approval,reviewer,policy=await w.permissions(d,cwd)
                options=dict(threadId=tid,cwd=cwd,excludeTurns=True,sandbox=sandbox,
                             approvalPolicy=approval,approvalsReviewer=reviewer)
                for attempt in range(2):
                    reply=await w.rpc.call('thread/resume',options)
                    if reply.get('cwd')!=cwd or reply['thread']['id']!=tid:
                        raise Error('会话与项目不一致')
                    if (reply.get('approvalPolicy')==approval and reply.get('approvalsReviewer')==reviewer
                            and reply['sandbox']['type']==policy['type']):
                        break
                    if attempt or (await w.check_thread(tid,cwd))['status']['type']=='active':
                        raise Error('会话权限不一致，请在 Chat 核对')
                    await w.rpc.call('thread/unsubscribe',dict(threadId=tid))
            if tid in w.starting:
                raise Error('正在提交，请稍后再试')
            self.close()
            s=Terminal(w,tid,cwd)
            await s.start(d)
            self.session=s
            return dict(key=s.key,thread=tid)

    async def request(self,d,tid,cwd):
        if d['op']=='cliOpen':
            return await self.open(d,tid,cwd)
        s=self.session
        if not s or s.thread!=tid or s.cwd!=cwd or d.get('key')!=s.key:
            raise Error('终端已断开，请重新打开')
        s.renew()
        if d['op']=='cliRead':
            return await s.poll(d)
        if s.fd is None:
            raise Error('终端已退出')
        if d['op']=='cliResize':
            fcntl.ioctl(s.fd,termios.TIOCSWINSZ,dimensions(d))
            return {}
        if d['op']=='cliInput':
            return await s.input(d)
        raise Error('无效的终端操作')
