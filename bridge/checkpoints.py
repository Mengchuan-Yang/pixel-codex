"""Pause a turn through the model. Keep the resume index local to the paired phone."""
import asyncio
import json
import os
from pathlib import Path
import secrets
import time
from rpc import Error


def external_sessions(server):
    """Check foreground TTY jobs and standalone Codex event types. Never read terminal input."""
    if not Path('/system/bin/am').exists():
        return 0
    home = (Path.home()/'.codex/sessions').resolve()
    active, foreground, terminals = set(), set(), set()
    for proc in Path('/proc').iterdir():
        try:
            if not proc.name.isdigit() or int(proc.name) == server or proc.stat().st_uid != os.getuid():
                continue
            exe=Path(os.readlink(proc/'exe')).name
            # Fields 5-8 after pid, comm, state and ppid. Avoid reading argv.
            stat=(proc/'stat').read_text().rsplit(')',1)[-1].split()
            group,session,tty,leader=map(int,stat[2:6])
            if tty and group>0 and group==leader:
                if exe=='codex':
                    terminals.add(group)
                elif group!=session:
                    foreground.add(group)
            if exe!='codex':
                continue
            for fd in (proc/'fd').iterdir():
                try:
                    path = Path(os.readlink(fd))
                    if not path.is_relative_to(home) or not path.match('rollout-*.jsonl'):
                        continue
                    with path.open('rb') as f:
                        header = json.loads(f.readline(65536))['payload']
                        if isinstance(header.get('source'), dict) and 'subagent' in header['source']:
                            continue
                        f.seek(max(0, os.fstat(f.fileno()).st_size - 2**21))
                        recent = f.read().splitlines()
                    for line in reversed(recent):
                        if b'"type":"event_msg"' not in line[:180]:
                            continue
                        try:
                            event = json.loads(line)['payload'].get('type')
                        except (KeyError, ValueError):
                            continue
                        if event in ('turn_aborted','task_complete'):
                            break
                        if event == 'task_started':
                            active.add(path)
                            break
                    else:
                        active.add(path)
                except (KeyError, ValueError, OSError):
                    continue
        except OSError:
            continue
    return len(active)+len(foreground-terminals)


class Checkpoints:
    def __init__(self, w):
        self.w = w
        self.guard = asyncio.Lock()
        self.until = 0
        self.w.db.execute("""CREATE TABLE IF NOT EXISTS checkpoints(
            thread TEXT PRIMARY KEY, cwd TEXT, turn TEXT, marker TEXT, note TEXT, saved INTEGER)""")

    def reserved(self):
        return time.monotonic() < self.until

    def require_open(self):
        if self.reserved():
            raise Error('正在关机，请稍候')

    def saved(self):
        rows = self.w.db.execute("SELECT thread,cwd,turn,note,saved FROM checkpoints WHERE note IS NOT NULL ORDER BY saved DESC")
        return [dict(remote=t,cwd=c,turn=i,note=n,saved=s) for t,c,i,n,s in rows]

    def pending(self):
        return self.w.db.execute("SELECT thread,cwd,turn,marker FROM checkpoints WHERE note IS NULL").fetchall()

    async def scan(self):
        w = self.w
        external = 0
        if w.root.resolve()==(Path.home()/'.local/share/pixel-codex').resolve():
            external=await asyncio.to_thread(external_sessions,getattr(getattr(w.rpc,'proc',None),'pid',None))
        active = {t:(r['cwd'],r['id']) for t,r in w.runs.items() if r['status']=='inProgress'}
        s = w.console.session
        if s and s.alive and s.thread not in active:
            info = await w.check_thread(s.thread,s.cwd)
            turn = await self.last(s.thread)
            if info['status']['type']=='active' or turn.get('status')=='inProgress':
                active[s.thread] = (s.cwd,turn.get('id',''))
        aux = bool(w.starting or w.schedules.dispatching or w.batches.active or w.titles.jobs
                   or w.titles.outputs or w.profile_lock.locked() or w.console.guard.locked())
        active.update({t:(r['cwd'],r['id']) for t,r in w.runs.items() if r['status']=='inProgress'})
        return active,aux,external

    async def last(self,tid):
        page=await self.w.rpc.call('thread/turns/list',dict(threadId=tid,limit=1,itemsView='full',sortDirection='desc'))
        return (page.get('data') or [{}])[0]

    async def settle(self, active):
        for tid,cwd,turn,marker in self.pending():
            if active.get(tid)==(cwd,turn):
                continue
            await self.w.rpc.connect()
            await self.w.check_thread(tid,cwd)
            last=await self.last(tid)
            if last.get('id')!=turn or last.get('status')=='inProgress':
                raise Error('会话进度已变化，未关机。请回到对话核对断点')
            answer=next((i.get('text','') for i in reversed(last.get('items',[]))
                         if i.get('type')=='agentMessage' and i.get('phase')!='commentary'),'')
            note=answer.rpartition(marker)[2].strip() if marker in answer else ''
            if last.get('status')!='completed' or len(note)<8:
                raise Error('未找到完整的 AI 断点，已保留现场。请回到原对话处理')
            self.w.db.execute('UPDATE checkpoints SET note=?, saved=? WHERE thread=? AND turn=?',
                              (note[:4000],int(time.time()),tid,turn))

    async def save(self, active):
        waiting={t:i for t,_,i,_ in self.pending()}
        if self.w.approvals or any(not i for _,i in active.values()):
            raise Error('先处理待确认操作，或等待任务开始后再保存')
        for tid,(cwd,turn) in active.items():
            if tid in waiting:
                if waiting[tid]!=turn:
                    raise Error('任务已变化，请重新检查')
                continue
            nonce=secrets.token_hex(16)
            marker='【续办断点 '+nonce[:10]+'】'
            text=('用户选择保存断点并退出。请在最近一个安全的操作边界停下，避免启动新工作，'
                  '保存已做的修改，确认在途操作的结果。仅在可以安全暂停时用最终回复写下'+marker+
                  '，随后简述目标、已完成、尚未确认的操作、关键文件和下次第一步。不包含凭证。'
                  '如果不能安全暂停，请解释原因，不要写这个标记。')
            self.w.db.execute('INSERT OR REPLACE INTO checkpoints VALUES(?,?,?,?,NULL,NULL)',(tid,cwd,turn,marker))
            reply=await self.w.rpc.call('turn/steer',dict(threadId=tid,expectedTurnId=turn,
                clientUserMessageId=nonce,input=self.w.inputs(dict(text=text),cwd)))
            if reply.get('turnId')!=turn:
                raise Error('无法确定断点请求的接收状态，请回到对话核对')
            run=self.w.runs.get(tid)
            if run and run.get('id')==turn:
                run['q']+='\n'+text

    async def power(self,action):
        if action not in ('check','save','cancel','reserve'):
            raise Error('无效的关机操作')
        async with self.guard:
            if action=='cancel':
                self.until=0
                self.w.db.execute('DELETE FROM checkpoints WHERE note IS NULL')
                return {}
            active,aux,external=await self.scan()
            if self.pending():
                await self.settle(active)
                active,aux,external=await self.scan()
            if action=='save' and active and not external:
                await self.save(active)
            pending=len(self.pending())
            busy=bool(active or aux or pending or external or self.w.approvals)
            if action=='reserve' and not busy:
                # Reject new sends and scheduling until the two processes stop.
                self.until=time.monotonic()+8
            return dict(ready=not busy,active=len(active),other=aux,external=external,
                        waiting=pending,approval=bool(self.w.approvals),saved=len(self.saved()))
