"""Local, read-only timed prompts. Advance each occurrence before dispatch."""
import asyncio
import secrets
import time
from rpc import Error


class Schedules:
    def __init__(self,w):
        self.w=w
        self.db=w.db
        self.dispatching=False
        self.db.execute("""CREATE TABLE IF NOT EXISTS schedules(
             id TEXT PRIMARY KEY,cwd TEXT,prompt TEXT,due INTEGER,period INTEGER,
             enabled INTEGER,last TEXT,issue TEXT)""")
        self.db.execute("UPDATE schedules SET issue='提交状态待核对',enabled=0 WHERE issue='提交中'")

    def rows(self,cwd):
        data=self.db.execute('SELECT id,prompt,due,period,enabled,last,issue FROM schedules WHERE cwd=? ORDER BY due',(cwd,))
        results=[]
        for key,text,due,period,enabled,nonce,issue in data:
            jobs=self.w.journal.items(nonce=nonce) if nonce else []
            results.append(dict(id=key,text=text,due=due,period=period,enabled=bool(enabled),
                issue=issue,last=jobs[0] if jobs else None))
        return results

    def request(self,cwd,d):
        action=d['action']
        now=int(time.time())
        if action=='create':
            text=d.get('text','').strip()
            due=d.get('due')
            period=d.get('period',0)
            if not 0<len(text)<=6000 or type(due)!=int or not now<due<now+366*86400 or period not in (0,3600,86400,604800):
                raise Error('请填写任务与未来一年内的执行时间')
            if self.db.execute('SELECT COUNT(*) FROM schedules WHERE cwd=?',(cwd,)).fetchone()[0]>=100:
                raise Error('每个项目最多保留 100 条计划')
            self.db.execute('INSERT INTO schedules VALUES(?,?,?,?,?,1,NULL,NULL)',
                (secrets.token_hex(16),cwd,text,due,period))
        elif action!='list':
            item=next((r for r in self.rows(cwd) if r['id']==d['id']),None)
            if not item:raise Error('未找到计划')
            cond=(d['id'],cwd)
            if item['issue']=='提交中':raise Error('正在提交，请稍后再试')
            if action=='remove':
                self.db.execute('DELETE FROM schedules WHERE id=? AND cwd=?',cond)
            elif action=='pause':
                self.db.execute('UPDATE schedules SET enabled=0 WHERE id=? AND cwd=?',cond)
            elif action=='resume':
                if item['due']<=now:raise Error('已过期，请重新安排')
                self.db.execute('UPDATE schedules SET enabled=1,issue=NULL WHERE id=? AND cwd=?',cond)
            else:raise Error('计划操作无效')
        return self.rows(cwd)

    async def tick(self,now):
        if self.dispatching or (getattr(self.w,'checkpoints',None) and self.w.checkpoints.reserved()):return
        row=self.db.execute('SELECT id,cwd,prompt,due,period,last FROM schedules WHERE enabled=1 AND due<=? ORDER BY due LIMIT 1',(now,)).fetchone()
        if not row:return
        key,cwd,text,due,period,last=row
        nonce=secrets.token_hex(16)
        future=due+((now-due)//period+1)*period if period else due
        previous=self.w.journal.items(nonce=last) if last else []
        if previous and previous[0]['status']!='completed':
            self.db.execute('UPDATE schedules SET enabled=0,issue=? WHERE id=?',('上一轮未正常完成，已暂停',key))
            return
        if now-due>900:
            self.db.execute('UPDATE schedules SET enabled=?,due=?,issue=? WHERE id=?',
                (int(bool(period)),future,'错过执行时间，未补发',key))
            return
        self.dispatching=True
        self.db.execute("UPDATE schedules SET enabled=?,due=?,last=?,issue='提交中' WHERE id=?",
            (int(bool(period)),future,nonce,key))
        try:
            from workspace import project
            if project(cwd)!=cwd:raise Error('项目已变化')
            await self.w.rpc.connect()
            await self.w.send(dict(text=text,nonce=nonce,readonly=True),None,cwd)
            self.db.execute('UPDATE schedules SET issue=NULL WHERE id=?',(key,))
        except Exception:
            self.db.execute("UPDATE schedules SET enabled=0,issue='提交失败或状态未知，请核对历史' WHERE id=?",(key,))
        finally:
            self.dispatching=False

    async def loop(self):
        while True:
            try:
                await self.tick(int(time.time()))
            except Exception:
                await asyncio.sleep(20)
            await asyncio.sleep(10)
