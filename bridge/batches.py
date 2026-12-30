"""One cancellable, project-scoped queue. Store only the last batch of titles."""
import asyncio
import json
import re

from rpc import Error
from titles import SkipTitle


class ProjectTitles:
    def __init__(self, workspace):
        self.w = workspace
        self.active = {}
        self.scan_notices = {}
        self.tasks = set()
        self.w.db.execute('CREATE TABLE IF NOT EXISTS title_batches(cwd TEXT PRIMARY KEY, data TEXT)')

    def save(self, cwd, job):
        self.w.db.execute('INSERT OR REPLACE INTO title_batches VALUES(?,?)',
                          (cwd,json.dumps(job,ensure_ascii=False)))

    def get(self, cwd):
        if cwd in self.active:
            return self.active[cwd]
        row = self.w.db.execute('SELECT data FROM title_batches WHERE cwd=?',(cwd,)).fetchone()
        if not row:
            return self.scan_notices.get(cwd)
        job=json.loads(row[0])
        if cwd in self.scan_notices:
            job['error']=self.scan_notices[cwd]['error']+'。以下为上次记录'
        if job['running']:
            job.update(running=False,stopped=True,current='',error='服务已重启，可继续未完成的对话')
        return job

    def status(self, cwd, since=0, details=True):
        job=self.get(cwd)
        if not job:
            return None
        rows=job['rows']
        result={k:v for k,v in job.items() if k!='rows'}
        result.update(total=len(rows),changed=0,failed=0,skipped=0,remaining=0)
        recent=[]
        updates=[]
        for row in rows:
            state=row['state']
            key='skipped' if state=='busy' else state
            result[key]+=1
            if details and state!='remaining':
                recent.append(row)
                if state=='changed' and row['seq']>since:
                    updates.append(dict(remote=row['tid'],before=row['before'],title=row['after']))
        result['retryable']=result['failed']+result['remaining']+sum(r['state']=='busy' for r in rows)
        if details:
            result['recent']=sorted(recent,key=lambda r:r['seq'],reverse=True)[:6]
            result['updates']=updates
        return result

    def request(self, cwd, d):
        action=d.get('action')
        old=self.get(cwd)
        if action=='status':
            since=d.get('since',0) if old and d.get('batch')==old['id'] else 0
            return self.status(cwd,since if type(since)==int else 0)
        if action!='start' and (not old or old['id']!=d.get('batch')):
            raise Error('批次已变化，请重新打开项目菜单')
        if action=='stop':
            if old['running']:
                old['stopped']=True
            return self.status(cwd)
        token=d.get('token')
        if action not in ('start','retry','undo') or not isinstance(token,str) or not re.fullmatch('[0-9a-f]{32}',token):
            raise Error('批量操作无效')
        if old and (old['running'] or old['id']==token):
            return self.status(cwd)
        job=dict(id=token,running=True,stopped=False,scanning=action=='start',
                 undo=action=='undo',rows=[],current='',error='',seq=0)
        if action=='retry':
            job.update(rows=old['rows'],undo=old['undo'],seq=old['seq'])
            for row in job['rows']:
                if row['state'] in ('busy','failed'):
                    row['state']='remaining'
        elif action=='undo':
            if old['undo']:
                raise Error('本次恢复已提交')
            for row in old['rows']:
                if row['state']=='changed':
                    job['rows'].append(dict(tid=row['tid'],name=row['after'],before=row['after'],
                                            restore=row['before'],state='remaining'))
        if action!='start' and not any(r['state']=='remaining' for r in job['rows']):
            raise Error('没有可处理的对话')
        self.scan_notices.pop(cwd,None)
        self.active[cwd]=job
        task=asyncio.create_task(self.run(cwd,job))
        self.tasks.add(task)
        task.add_done_callback(self.tasks.discard)
        return self.status(cwd)

    async def collect(self, cwd, job):
        seen, cursors, cursor=set(),set(),None
        while not job['stopped']:
            if cursor in cursors:
                raise Error('项目分页重复，请刷新后重试')
            cursors.add(cursor)
            page=await self.w.project_page(cwd,cursor)
            for thread in page['data']:
                tid=thread['id']
                if thread['cwd']!=cwd or tid in seen:
                    continue
                seen.add(tid)
                name=thread.get('name')
                preview=(thread.get('preview') or '').strip().split('\n')[0][:48]
                before=name or re.sub(r'[\x00-\x1f]',' ',preview).strip() or '新对话'
                job['rows'].append(dict(tid=tid,name=name,before=before,state='remaining'))
            cursor=page.get('nextCursor')
            if not cursor:
                break

    async def process(self, cwd, row):
        tid=row['tid']
        if tid in self.w.titles.jobs or self.w.titles.busy(tid):
            return 'busy','对话正在处理'
        thread=await self.w.check_thread(tid,cwd)
        if thread.get('name')!=row['name']:
            return 'skipped','名称已被修改'
        if thread['status']['type']=='active':
            return 'busy','对话正在运行'
        if 'restore' in row:
            updated=await self.w.titles.rename(tid,cwd,row['restore'],expected=row['name'],restore=True)
        else:
            updated,_=await self.w.titles.start(tid,cwd,snapshot=row)
        row['after']=updated['name']
        if row['after']==row['before']:
            return 'skipped','名称未变化'
        return 'changed',''

    async def run(self, cwd, job):
        try:
            if job['scanning']:
                await self.collect(cwd,job)
                if job['stopped']:
                    return
                job['scanning']=False
            self.save(cwd,job)
            for row in job['rows']:
                if job['stopped']:
                    break
                if row['state']!='remaining':
                    continue
                job['current']=row['before']
                try:
                    state,reason=await self.process(cwd,row)
                except SkipTitle as exc:
                    state,reason='skipped',str(exc)
                except (Error,TimeoutError,OSError,KeyError,ValueError,TypeError):
                    state,reason='failed','未完成，可重试'
                job['seq']+=1
                row.update(state=state,reason=reason,seq=job['seq'])
                job['current']=''
                self.save(cwd,job)
                await asyncio.sleep(0)
        except Exception:
            job['error']='读取项目或保存进度失败，请刷新核对'
        finally:
            job.update(running=False,current='')
            self.active.pop(cwd,None)
            if job['scanning']:
                # Preserve the last undo snapshot when collection never completed.
                message='已停止读取' if job['stopped'] else '读取项目失败'
                job.update(scanning=False,rows=[],error=message+'，本次未改名')
                self.scan_notices[cwd]=job
            else:
                self.save(cwd,job)
