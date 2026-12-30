"""Typed operations for the phone. Never forward an arbitrary RPC method."""
import asyncio
import os
import json
import base64
import re
import secrets
import sqlite3
import time
from pathlib import Path
from rpc import Codex, Error
from suggestions import topics
from journal import Journal
from checkpoints import Checkpoints
from titles import Titles
from batches import ProjectTitles
from files import output, groups
from usage import account, usage
import profile_sync
import explorer
import versioning
import recall
import releases
from schedules import Schedules
from terminal_ui import Console


def project(value, create=False):
    if not isinstance(value, str) or not value.strip() or '\0' in value:
        raise Error('请填写项目路径')
    path = Path(value).expanduser()
    home = Path.home().resolve()
    if not path.is_absolute():
        path = home / path
    path = path.resolve()
    if home not in path.parents or path.relative_to(home).parts[0].startswith('.'):
        raise Error('项目必须位于 Termux 主目录中的普通子目录')
    if create:
        path.mkdir(mode=0o700, parents=True, exist_ok=True)
    if not path.is_dir():
        raise Error('目录不存在，请检查路径或选择创建目录')
    return str(path)


def folder_parts(parts):
    if not isinstance(parts,list) or any(
            not isinstance(p,str) or not p or p.startswith('.') or '/' in p or '\0' in p
            for p in parts):
        raise Error('文件夹选择无效')
    return parts


def create_folder(parts, name):
    """Create exactly one child of an existing folder, without following links."""
    parts=folder_parts(parts)
    if (not isinstance(name,str) or not name.strip() or name.startswith('.')
            or name!=name.strip() or re.search(r'[/\\\x00-\x1f\x7f\ud800-\udfff]',name)):
        raise Error('请使用有效名称，不能以点开头或包含路径分隔符')
    if len(name.encode('utf-8'))>255:
        raise Error('文件夹名称过长，请缩短后重试')
    home=Path.home().resolve()
    flags=os.O_RDONLY|os.O_DIRECTORY|os.O_NOFOLLOW
    try:
        fd=os.open(home,flags)
        try:
            for part in parts:
                child=os.open(part,flags,dir_fd=fd)
                os.close(fd)
                fd=child
            os.mkdir(name,mode=0o700,dir_fd=fd)
        finally:
            os.close(fd)
    except FileExistsError as exc:
        raise Error('同名文件或文件夹已存在，请换个名称或返回列表选择') from exc
    except (FileNotFoundError,NotADirectoryError) as exc:
        raise Error('上级文件夹已移动或不可用，请返回重新选择') from exc
    except PermissionError as exc:
        raise Error('没有在此位置新建文件夹的权限') from exc
    except OSError as exc:
        raise Error('无法创建文件夹，请检查名称和剩余空间') from exc
    return dict(cwd=str(home.joinpath(*parts,name)))


def folders(parts):
    """List a single ordinary directory. Do not traverse links or hidden application data."""
    path = Path.home().resolve()
    try:
        for part in folder_parts(parts):
            path /= part
            if path.is_symlink() or not path.is_dir():
                raise Error('文件夹已移动或不可用')
        if path.resolve() != path:
            raise Error('文件夹路径已变化')
        with os.scandir(path) as items:
            names = [x.name for x in items if not x.name.startswith('.')
                     and x.is_dir(follow_symlinks=False)
                     and os.access(x.path, os.R_OK | os.X_OK)]
    except OSError as exc:
        raise Error('无法读取这个文件夹') from exc
    return dict(cwd=str(path), names=sorted(names, key=str.casefold))


def summary(t):
    first = (t.get('name') or t.get('preview') or '新对话').strip()
    return dict(remote=t['id'], title=first.split('\n')[0][:120 if t.get('name') else 48], named=bool(t.get('name')),
                created=t['createdAt'], updated=t['updatedAt'])


def step(item):
    kind = item['type']
    if kind == 'commandExecution':
        return item.get('command', '')[:2000]
    if kind == 'fileChange':
        return '修改文件 · ' + '、'.join(c['path'] for c in item['changes'])[:2000]
    if kind == 'mcpToolCall':
        return str(item['server']) + ' / ' + item['tool']
    if kind == 'webSearch':
        return '搜索 · ' + item.get('query', '')[:300]
    if kind == 'dynamicToolCall':
        return '工具 · ' + item['tool']
    return ''


def present(turn):
    question, answer, steps = [], [], []
    for item in turn['items']:
        kind = item['type']
        if kind == 'userMessage':
            for v in item['content']:
                if v['type'] == 'text':
                    question.append(v['text'])
                elif v['type'] in ('localImage', 'image'):
                    question.append('▧ 图片')
        elif kind in ('agentMessage', 'plan'):
            answer.append(item['text'])
        elif s := step(item):
            steps.append(s)
    msg = (turn.get('error') or {}).get('message', '')
    return dict(id=turn['id'], q='\n'.join(question), a='\n\n'.join(answer),
                status=turn['status'], steps=steps, error=msg[:500])


def turn_details(path, tid, ids, limit=8 << 20):
    """Read only matching local runtime metadata. Never return transcript payloads."""
    rows = {}
    if not path or not ids:
        return rows
    try:
        file = Path(path).resolve(strict=True)
        if not (file.is_relative_to(Path.home()/'.codex/sessions') and file.is_file()
                and file.name.endswith('-'+tid+'.jsonl')):
            return rows
        with file.open('rb') as src:
            start = max(0, src.seek(0, 2) - limit)
            src.seek(start)
            lines = src.read(limit).splitlines()
        for line in lines[bool(start):]:
            if not (b'"turn_context"' in line or b'"token_usage_record"' in line):
                continue
            try:
                obj = json.loads(line)
            except (ValueError, UnicodeError):
                continue
            if not isinstance(obj, dict) or not isinstance(obj.get('payload'), dict):
                continue
            d = obj['payload']
            key = d.get('turn_id')
            model = d.get('model')
            if not isinstance(key, str) or key not in ids or not isinstance(model, str) or not model:
                continue
            if obj.get('type') == 'turn_context':
                row = rows.setdefault(key, {})
                row['contextModel'] = model
                if isinstance(d.get('effort'), str):
                    row['effort'] = d['effort']
            elif obj.get('type') == 'token_usage_record' and d.get('thread_id') == tid:
                used = rows.setdefault(key, {}).setdefault('used', [])
                if model not in used:
                    used.append(model)
    except (OSError, RuntimeError, ValueError):
        pass
    return rows


class Workspace:
    def __init__(self, root):
        self.root = root
        self.profile_lock=asyncio.Lock()
        self.rpc = Codex(self.notice, self.lost)
        self.console = Console(self)
        self.runs = {}
        self.titles = Titles(self)
        self.starting = set()
        self.approvals = {}
        self.changes = {}
        self.skills = {}
        self.models = {}
        self.db = sqlite3.connect(root / 'dispatch.sqlite', isolation_level=None)
        self.db.execute('CREATE TABLE IF NOT EXISTS sent(nonce TEXT PRIMARY KEY, thread TEXT, turn TEXT)')

        self.journal = Journal(self.db)
        self.checkpoints = Checkpoints(self)
        self.batches = ProjectTitles(self)
        self.schedules=Schedules(self)
        self.db.execute('CREATE TABLE IF NOT EXISTS patches(cwd TEXT,tid TEXT,turn TEXT,path TEXT,kind TEXT,stamp INT)')

    def full_access_enabled(self):
        # The operator opts in locally. No RPC changes this setting.
        flag = self.root / 'full-access.enabled'
        return flag.is_file() and not flag.is_symlink()

    async def permissions(self, d, cwd):
        requested = d.get('full', False)
        legacy = 'permissionMode' not in d
        mode = d.get('permissionMode','full' if requested else 'default')
        if type(requested) is not bool or mode not in ('default','auto','read','full','custom'):
            raise Error('权限模式无效')
        if d.get('plan') or d.get('readonly',True) is not False or mode=='read':
            approval = 'on-request' if mode=='read' and not d.get('plan') else 'never'
            return 'read-only', approval, 'user', dict(type='readOnly', networkAccess=False)
        if not legacy and requested!=(mode=='full'):
            raise Error('权限设置不一致，请重新选择')
        if mode=='custom':
            # Resume can inherit a previous turn's overrides. Ask Codex to resolve
            # the active config for this cwd without running or saving a turn.
            probe=await self.rpc.call('thread/start',dict(cwd=cwd,ephemeral=True))
            try:
                policy=probe['sandbox']
                sandbox={'workspaceWrite':'workspace-write','readOnly':'read-only',
                         'dangerFullAccess':'danger-full-access'}.get(policy['type'])
                if probe['cwd']!=cwd or not sandbox:
                    raise Error('当前配置的沙箱暂不支持')
                if sandbox=='danger-full-access' and not self.full_access_enabled():
                    raise Error('自定义配置要求完整访问，本机未启用')
                return sandbox,probe['approvalPolicy'],probe['approvalsReviewer'],policy
            finally:
                await self.rpc.call('thread/unsubscribe',dict(threadId=probe['thread']['id']))
        if mode=='full':
            if not self.full_access_enabled():
                raise Error('本机未开启完整访问，请刷新并核对权限')
            return 'danger-full-access', 'never', 'user', dict(type='dangerFullAccess')
        reviewer = 'auto_review' if mode=='auto' else 'user'
        return 'workspace-write', 'on-request', reviewer, dict(type='workspaceWrite', writableRoots=[cwd],
                   networkAccess=False, excludeTmpdirEnvVar=False, excludeSlashTmp=False)

    def monitor(self, nonce):
        rows = self.journal.items(nonce=nonce)
        if not rows:
            return dict(status='absent')
        row = rows[0]
        if row['status']=='inProgress':
            run=self.runs.get(row['remote'])
            if run and run.get('nonce')==nonce and run['id']==row['turn']:
                row.update(phase=run.get('phase','正在处理'),steps=len(run['steps']),
                           done=run.get('done',0),total=run.get('total',0))
            for token,(owner,_,info) in self.approvals.items():
                if owner == row['remote']:
                    row.update(status='approval', event=token)
                    break
        return row

    def lost(self):
        self.console.close()
        self.titles.lost()
        for run in self.runs.values():
            if run['status'] == 'inProgress':
                run.update(status='failed', error='服务已中断，刷新历史后再决定是否重试')
                self.journal.record(dict(run, status='unknown'))
        self.approvals.clear()
        self.changes.clear()

    def notice(self, packet):
        method, p = packet['method'], packet.get('params') or {}
        tid = p.get('threadId')
        run = self.runs.get(tid)
        if 'id' in packet:
            # A second subscription must not auto-decline TUI-owned prompts.
            if self.console.owns(tid) and (
                    not run or run['status']!='inProgress'):
                return
            if method in ('item/commandExecution/requestApproval', 'item/fileChange/requestApproval'):
                if not run or run.get('noPrompts') or run['status'] != 'inProgress' or run.get('id') not in ('', p.get('turnId')):
                    self.rpc.send(dict(id=packet['id'], result=dict(decision='decline')))
                    return
                token = secrets.token_hex(16)
                detail = p.get('command') or p.get('grantRoot') or run['steps'].get(p.get('itemId'))
                patch = self.changes.get((tid, p.get('itemId')), '')
                if patch:
                    detail = (detail or '文件变更') + '\n\n' + patch
                if not detail and p.get('networkApprovalContext'):
                    detail = str(p['networkApprovalContext'])
                if not detail:
                    self.rpc.send(dict(id=packet['id'], result=dict(decision='decline')))
                    return
                info = dict(token=token, command=detail, reason=p.get('reason') or '',
                            cwd=p.get('cwd') or run['cwd'], expires=int(time.time()) + 120)
                self.approvals[token] = (tid, packet['id'], info)
                asyncio.get_running_loop().call_later(120, self.expire, token)
            else:
                self.rpc.send(dict(id=packet['id'], error=dict(code=-32601, message='Unsupported request')))
            return
        if tid in self.titles.outputs:
            self.titles.notice(method,p)
            return
        if method == 'serverRequest/resolved':
            for token, (_, rid, _) in list(self.approvals.items()):
                if rid == p.get('requestId'):
                    del self.approvals[token]
        if not run or run['status'] != 'inProgress':
            return
        turn = p.get('turn') or {}
        turn_id = p.get('turnId') or turn.get('id')
        if run['id'] and turn_id and run['id'] != turn_id:
            return
        if method == 'turn/started' and turn_id and not run['id']:
            # The start notification can precede the response to turn/start.
            run['id'] = turn_id
            if run.get('nonce'):
                self.db.execute('UPDATE sent SET turn=? WHERE nonce=?', (turn_id,run['nonce']))
                self.journal.record(run)
        elif method == 'turn/plan/updated':
            plan=p.get('plan') or []
            run.update(total=len(plan),done=sum(item.get('status')=='completed' for item in plan))
        elif method == 'thread/tokenUsage/updated':
            u=p.get('tokenUsage') or {}
            run['usage']=dict(window=u.get('modelContextWindow'),context=(u.get('last') or {}).get('totalTokens'),
                              total=(u.get('total') or {}).get('totalTokens'))
        elif method == 'model/rerouted' and p.get('toModel'):
            run['rerouted'] = p['toModel']
        elif method == 'item/agentMessage/delta':
            run['phase']='正在回复'
            key = p['itemId']
            run['parts'][key] = run['parts'].get(key, '') + p['delta']
        elif method in ('item/started', 'item/completed'):
            item = p['item']
            if method=='item/started':
                run['phase']={
                    'reasoning':'正在思考','commandExecution':'执行命令','fileChange':'修改文件',
                    'webSearch':'查找资料','mcpToolCall':'调用工具','dynamicToolCall':'调用工具',
                    'agentMessage':'正在回复','plan':'制定计划','contextCompaction':'整理上下文'
                }.get(item['type'],'正在处理')
            else:
                run['phase']='正在处理'
            if item['type'] == 'fileChange':
                key = (tid, item['id'])
                if method == 'item/started':
                    self.changes[key] = '\n'.join(c['path']+'\n'+c.get('diff','') for c in item['changes'])
                else:
                    self.changes.pop(key, None)
                    if item.get('status')=='completed' and run.get('cwd'):
                        self.record_edits(run,item)
            if item['type'] in ('agentMessage', 'plan') and item.get('text'):
                run['parts'][item['id']] = item['text']
            elif desc := step(item):
                run['steps'][item['id']] = desc
        elif method == 'turn/completed':
            run.update(status=turn['status'], error=(turn.get('error') or {}).get('message', '')[:500])
            self.journal.record(run)
            for key in list(self.changes):
                if key[0] == tid:
                    del self.changes[key]
            for token, (owner, _, _) in list(self.approvals.items()):
                if owner == tid:
                    del self.approvals[token]

    def record_edits(self,run,item):
        cwd=run['cwd']
        for change in item['changes']:
            kind=change.get('kind') or {}
            file=Path(kind.get('move_path') or change['path'])
            try:
                path=(file if file.is_absolute() else Path(cwd)/file).relative_to(cwd).as_posix()
                explorer.parts(path)
            except (Error,ValueError):
                continue
            self.db.execute('INSERT INTO patches VALUES(?,?,?,?,?,?)',
                (cwd,run['tid'],run['id'],path,kind.get('type','update'),int(time.time())))
        self.db.execute('DELETE FROM patches WHERE cwd=? AND rowid NOT IN (SELECT rowid FROM patches WHERE cwd=? ORDER BY rowid DESC LIMIT 300)',(cwd,cwd))

    def expire(self, token):
        if token in self.approvals:
            tid, rid, _ = self.approvals.pop(token)
            self.runs[tid]['steps'][token] = '审批超时，已拒绝'
            self.rpc.send(dict(id=rid, result=dict(decision='decline')))

    def snapshot(self, tid):
        r = self.runs[tid]
        if not r.get('runtime') or r['status'] != 'inProgress':
            details = turn_details(r.get('path'), tid, {r['id']}, 524288 if r['status']=='inProgress' else 8 << 20)
            r.setdefault('runtime', {}).update(details.get(r['id'], {}))
        if r.get('rerouted'):
            r['runtime']['rerouted'] = r['rerouted']
        return dict(id=r['id'], remote=tid,usage=r.get('usage'), runtime=r['runtime'], q=r['q'], a='\n\n'.join(r['parts'].values()),
                    status=r['status'], steps=list(r['steps'].values()), error=r.get('error', ''),
                    approval=next((v for t, _, v in self.approvals.values() if t == tid), None))

    async def catalog(self):
        rows, seen = {}, set()
        cursor = None
        while True:
            page = await self.rpc.call('model/list', dict(cursor=cursor, includeHidden=False))
            for m in page['data']:
                if m['hidden']:
                    continue
                efforts = [e['reasoningEffort'] for e in m['supportedReasoningEfforts']]
                default = m.get('defaultReasoningEffort')
                rows[m['model']] = dict(name=m['model'], label=m['displayName'], efforts=efforts,
                    defaultEffort=default if default in efforts else None, default=m['isDefault'])
            cursor = page.get('nextCursor')
            if not cursor:
                break
            if cursor in seen:
                raise Error('模型列表分页异常，请重新连接')
            seen.add(cursor)
        config = (await self.rpc.call('config/read', {'excludeOrigins': True}))['config']
        name = config.get('model') or next((k for k, v in rows.items() if v['default']), None)
        effort = config.get('model_reasoning_effort') or rows.get(name, {}).get('defaultEffort')
        self.models = rows
        return dict(models=list(rows.values()), followModel=name, followEffort=effort)

    async def hello(self):
        account, catalog = await asyncio.gather(
            self.rpc.call('account/read', {'refreshToken': False}), self.catalog())
        a = account.get('account') or {}
        return dict(version=self.rpc.version, termux=bool(getattr(self.rpc,'socket',None)), home=str(Path.home()), permissionModes=True, fullAccess=self.full_access_enabled(), profile=profile_sync.read(self.root,account), account=a.get('type'), plan=a.get('planType'),
                    resumePoints=self.checkpoints.saved(), **catalog, active=[
                        dict(remote=t, turn=r['id'], cwd=r['cwd'], nonce=r.get('nonce')) for t, r in self.runs.items() if r['status']=='inProgress'])

    async def check_thread(self, tid, cwd):
        thread = (await self.rpc.call('thread/read', dict(threadId=tid, includeTurns=False)))['thread']
        if thread['cwd'] != cwd or thread['id'] != tid:
            raise Error('工作目录与原会话不一致')
        return thread

    async def project_page(self,cwd,cursor):
        return await self.rpc.call('thread/list',dict(cwd=cwd,limit=50,cursor=cursor,
            sortKey='created_at',sortDirection='desc',sourceKinds=['cli','appServer','vscode','exec']))

    async def request(self, d):
        op = d['op']
        if op=='power':
            return await self.checkpoints.power(d.get('action'))
        if self.checkpoints.reserved() and op not in ('monitor','health','tasks','recover','status'):
            raise Error('正在关机，请稍候')
        if op=='patches':
            return [dict(remote=tid,turn=turn,path=path,kind=kind,stamp=stamp)
                    for tid,turn,path,kind,stamp in self.db.execute(
                        'SELECT tid,turn,path,kind,stamp FROM patches WHERE cwd=? ORDER BY rowid DESC LIMIT 100',(project(d['cwd']),))]
        if op=='versions':
            return await asyncio.to_thread(releases.catalog)
        if op=='installVersion':
            if (await self.request({'op':'health'}))['active']:
                raise Error('有任务正在进行，请稍后再试')
            return await asyncio.to_thread(releases.launch,d['version'])
        if op=='memories':
            return await asyncio.to_thread(recall.request,d)
        if op=='schedule':
            return self.schedules.request(project(d['cwd']),d)
        if op=='timedResults':
            rows=self.db.execute('SELECT t.nonce,t.status FROM schedules s JOIN tasks t ON s.last=t.nonce WHERE t.ended IS NOT NULL ORDER BY t.ended DESC LIMIT 100')
            return [dict(id=k,status=v) for k,v in rows]
        if op=='git':
            return await asyncio.to_thread(versioning.run,project(d['cwd']),d)
        if op=='instructions':
            return await asyncio.to_thread(explorer.operate,project(d['cwd']),dict(action='instructions'))
        if op=='explorer':
            return await asyncio.to_thread(explorer.operate,project(d['cwd']),d)
        if op=='document':
            return await asyncio.to_thread(output,project(d['cwd']),d['path'],document=True)
        if op == 'output':
            return await asyncio.to_thread(output,project(d['cwd']),d['path'],d.get('offset'))
        if op == 'monitor':
            if not re.fullmatch('[0-9a-f]{32}',d['nonce']):
                raise Error('无效任务编号')
            return self.monitor(d['nonce'])
        if op == 'tasks':
            return self.journal.items(cwd=project(d['cwd']))
        if op == 'health':
            session=self.console.session
            cli_busy=bool(session and session.alive and
                          (await self.check_thread(session.thread,session.cwd))['status']['type']=='active')
            return dict(active=bool(cli_busy or self.schedules.dispatching or self.batches.active or self.titles.jobs or self.titles.outputs or self.profile_lock.locked() or self.starting or any(r['status']=='inProgress' for r in self.runs.values())))
        if op == 'memoryTopics':
            return dict(topics=await asyncio.to_thread(topics, project(d['cwd'])))
        if op == 'createFolder':
            return await asyncio.to_thread(create_folder, d.get('parts'), d.get('name'))
        if op == 'folders':
            return await asyncio.to_thread(folders, d.get('parts'))
        if op == 'project':
            return dict(cwd=project(d['cwd'], d.get('create') is True))
        await self.rpc.connect()
        if self.checkpoints.reserved():
            raise Error('正在关机，请稍候')
        if op == 'quota':
            return await account(self.rpc)
        if op == 'catalog':
            return await self.catalog()
        if op == 'syncProfile':
            if self.profile_lock.locked() or self.starting or any(r['status']=='inProgress' for r in self.runs.values()):
                raise Error('请等待当前任务结束后再同步')
            async with self.profile_lock:
                return await profile_sync.sync(self.root,self.rpc,d.get('key'))
        if op == 'hello':
            return await self.hello()
        if op == 'recover':
            row = self.db.execute('SELECT thread,turn FROM sent WHERE nonce=?', (d['nonce'],)).fetchone()
            return dict(remote=row[0] if row else None, turn=row[1] if row else None,
                        starting=d['nonce'] in self.starting)
        cwd = project(d['cwd'])
        tid = d.get('remote')
        if op == 'termuxOpen':
            return await self.console.open(d,tid,cwd)
        if op=='codexMemory':
            action=d.get('action')
            if action=='status':
                return await self.rpc.call('memory/status',{})
            if not tid or action not in ('summary','enabled','disabled'):
                raise Error('会话记忆操作无效')
            thread=await self.check_thread(tid,cwd)
            if thread['status']['type']=='active' or self.titles.busy(tid):
                raise Error('请等本轮结束后再管理会话记忆')
            if thread['status']['type']=='notLoaded':
                response=await self.rpc.call('thread/resume',dict(threadId=tid,cwd=cwd,excludeTurns=True))
                if response['thread']['id']!=tid or response['cwd']!=cwd:
                    raise Error('会话或项目已变化')
            if action=='summary':
                return await self.rpc.call('thread/memory/read',dict(threadId=tid))
            return await self.rpc.call('thread/memoryMode/set',dict(threadId=tid,mode=action))
        if op == 'projectTitles':
            return self.batches.request(cwd,d)
        if op == 'compact':
            t=await self.check_thread(tid,cwd)
            if tid in self.starting or self.runs.get(tid,{}).get('status')=='inProgress' or t['status']['type']=='active':
                raise Error('请先等待任务结束')
            self.checkpoints.require_open()
            self.starting.add(tid)
            try:
                ack=await self.rpc.call('thread/resume',dict(threadId=tid,cwd=cwd,excludeTurns=True,
                    approvalPolicy='never',sandbox='read-only'))
                if ack['thread']['id']!=tid or ack['cwd']!=cwd:
                    raise Error('会话不匹配')
                return await self.rpc.call('thread/compact/start',dict(threadId=tid))
            finally:
                self.starting.discard(tid)
        if op == 'fork':
            await self.check_thread(tid,cwd)
            args=dict(threadId=tid, cwd=cwd, approvalPolicy='never', sandbox='read-only', excludeTurns=True)
            if d.get('turn'):
                args['lastTurnId']=d['turn']
            t=(await self.rpc.call('thread/fork',args))['thread']
            if t['cwd']!=cwd or t['id']==tid:
                raise Error('无法核对分支')
            return summary(t)
        if op in ('aiTitle','titleStatus'):
            if not isinstance(tid,str) or not tid:
                raise Error('请先发送第一条消息')
            if op=='titleStatus':
                if tid in self.titles.jobs:
                    return dict(pending=True)
                return summary(await self.check_thread(tid,cwd))
            if tid in self.starting or self.runs.get(tid,{}).get('status')=='inProgress':
                raise Error('请等本轮结束后再总结')
            updated,note=await self.titles.start(tid,cwd)
            return dict(**summary(updated),recap=note)
        if op == 'renameThread':
            name = d.get('name')
            if not isinstance(name, str) or not 1 <= len(name.strip()) <= 120 or re.search(r'[\x00-\x1f]', name):
                raise Error('请输入单行对话名称，最长 120 个字符')
            if not isinstance(tid, str) or not tid:
                raise Error('会话不存在')
            return summary(await self.titles.rename(tid,cwd,name.strip()))
        if op == 'list':
            page=await self.project_page(cwd,d.get('cursor'))
            return dict(chats=[dict(**summary(t),titlePending=t['id'] in self.titles.jobs)
                               for t in page['data'] if t['cwd']==cwd],cursor=page['nextCursor'],
                        titleBatch=self.batches.status(cwd,details=False))
        if op == 'skills':
            entries = await self.rpc.call('skills/list', dict(cwds=[cwd]))
            self.skills[cwd] = {s['name']: s['path'] for e in entries['data']
                                for s in e['skills'] if s.get('enabled', True)}
            return dict(names=sorted(self.skills[cwd]))
        if op == 'find':
            await self.check_thread(tid,cwd)
            q=d['q'].strip().lower()
            kind=d.get('kind')
            patterns={'image':r'▧ 图片|\.(?:png|jpe?g|webp|gif)\b','video':r'\.(?:mp4|mov|mkv|webm)\b',
                      'doc':r'\.(?:pdf|md|txt|epub|docx?|xlsx?|pptx?|csv)\b',
                      'file':r'附件 |▧ 图片|px-[0-9a-f]{16}|\.[a-z0-9]{2,5}\b'}
            page=await self.rpc.call('thread/turns/list',dict(threadId=tid,limit=24,
                cursor=d.get('cursor'),itemsView='full',sortDirection='desc'))
            hits=[]
            for turn in page['data']:
                start=d.get('from')
                if start and not start<=(turn.get('startedAt') or 0)<start+86400:
                    continue
                row=present(turn)
                text=row['q']+'\n'+row['a']
                lower=text.lower()
                at=lower.find(q)
                if at<0 or (kind and not re.search(patterns[kind],lower)):
                    continue
                hits.append(dict(turn=row['id'],snippet=text[max(0,at-36):at+len(q)+94]))
            return dict(hits=hits,cursor=page['nextCursor'])
        if op == 'read':
            thread = await self.check_thread(tid, cwd)
            page = await self.rpc.call('thread/turns/list', dict(threadId=tid, limit=16,
                        cursor=d.get('cursor'), itemsView='full', sortDirection='desc'))
            messages = [present(t) for t in reversed(page['data'])]
            details = await asyncio.to_thread(turn_details, thread.get('path'), tid, {m['id'] for m in messages})
            for message in messages:
                message['runtime'] = details.get(message['id'], {})
                run = self.runs.get(tid)
                if run and run['id'] == message['id']:
                    message['runtime'] = {**run.get('runtime', {}), **message['runtime']}
            usage_info=await asyncio.to_thread(usage,thread.get('path'),tid) if not d.get('cursor') else None
            # A CLI turn can start between thread/read and thread/turns/list.
            active = thread.get('status',{}).get('type')=='active' or bool(
                self.console.owns(tid) and not d.get('cursor') and page['data'] and page['data'][0].get('status')=='inProgress')
            return dict(messages=messages,usage=usage_info,active=active,
                        cursor=page['nextCursor'], **summary(thread))
        if op == 'send':
            return await self.send(d, tid, cwd)
        run = self.runs.get(tid)
        if not run or run['cwd'] != cwd:
            raise Error('任务已不在运行，刷新查看记录')
        if op == 'status':
            if d.get('turn') and run['id'] != d['turn']:
                raise Error('轮次已更新，请核对历史')
            return self.snapshot(tid)
        if not run['id'] or run['id'] != d.get('turn') or run['status'] != 'inProgress':
            raise Error('任务状态已改变')
        if op == 'steer':
            nonce=d['nonce']
            if not re.fullmatch('[a-f0-9]{32}',nonce):
                raise Error('追加编号无效')
            inputs=self.inputs(dict(text=d['text']),cwd)
            try:
                self.db.execute('INSERT INTO sent VALUES(?,?,?)',(nonce,tid,run['id']))
            except sqlite3.IntegrityError:
                raise Error('这条追加已提交，请核对历史')
            result=await self.rpc.call('turn/steer',dict(threadId=tid,expectedTurnId=d['turn'],
                clientUserMessageId=nonce,input=inputs))
            if result['turnId']!=d['turn']:
                raise Error('请核对追加结果')
            run['q']+='\n'+d['text']
            return dict(turn=d['turn'])
        if op == 'stop':
            await self.rpc.call('turn/interrupt', dict(threadId=tid, turnId=run['id']))
            return {}
        if op == 'approve':
            token = d['token']
            if token not in self.approvals or self.approvals[token][0] != tid:
                raise Error('审批已失效')
            _, rid, info = self.approvals.pop(token)
            yes = d.get('allow') is True and time.time() < info['expires']
            self.rpc.send(dict(id=rid, result=dict(decision='accept' if yes else 'decline')))
            run['steps'][token] = '已允许本次操作' if yes else '已拒绝本次操作'
            return dict(allowed=yes)
        raise Error('未知请求')

    def inputs(self, d, cwd):
        text = d['text'].strip() if isinstance(d.get('text'),str) else ''
        if not text or len(text) > 64000:
            raise Error('请输入 1 到 64000 个字符')
        files = []
        if d.get('plan'):
            text = '请先给出计划，暂不修改文件，不执行有副作用的操作。\n' + text
        if skill := d.get('skill'):
            path = self.skills.get(cwd, {}).get(skill)
            if not path:
                raise Error('技能不可用，请在 + 菜单中重新选择')
            files.append(dict(type='skill', name=skill, path=path))
        attachments=d.get('attachments',[])
        if d.get('attachment'):
            attachments=[d['attachment']]
        text=groups(text,attachments)
        if sum(len(f.get('data','')) for f in attachments if 'px' not in f)>12*1024*1024:
            raise Error('直接发送附件总量超过 9 MiB，请用本机引用')
        for f in attachments:
            if 'px' in f:
                continue
            data = f['data']
            if len(data) > 4*1024*1024:
                raise Error('附件过大')
            try:
                raw = base64.b64decode(data, validate=True)
            except ValueError:
                raise Error('附件数据无效，请重新选择')
            if f['mime'] in ('image/jpeg','image/png','image/webp'):
                files.append(dict(type='image', url='data:'+f['mime']+';base64,'+data))
            elif len(raw) <= 96*1024 and b'\0' not in raw:
                try:
                    text += '\n\n附件 ' + f['name'][:100] + '\n' + raw.decode('utf-8-sig')
                except UnicodeError:
                    raise Error('文档需为 UTF-8 文本')
            else:
                raise Error('请选择图片，或不超过 96 KiB 的文本文件')
        return [dict(type='text', text=text, text_elements=[]), *files]

    async def send(self, d, tid, cwd):
        self.checkpoints.require_open()
        nonce = d['nonce']
        if not re.fullmatch('[0-9a-f]{32}', nonce):
            raise Error('缺少有效的发送编号')
        if tid and (tid in self.starting or self.runs.get(tid, {}).get('status') == 'inProgress'):
            raise Error('当前对话仍在执行')
        sandbox, approval, reviewer, policy = await self.permissions(d, cwd)
        inputs = self.inputs(d, cwd)
        model, effort = d.get('model'), d.get('effort')
        if model or effort:
            catalog = await self.catalog()
            choices = self.models.get(model)
            if not choices or (effort and effort not in choices['efforts']) or (
                    d.get('following') and (model, effort) != (catalog['followModel'], catalog['followEffort'])):
                raise Error('模型或强度已变化，请重新选择后发送')
        if tid and (tid in self.starting or self.runs.get(tid, {}).get('status') == 'inProgress'):
            raise Error('当前对话仍在执行')
        self.checkpoints.require_open()
        try:
            self.db.execute('INSERT INTO sent VALUES(?,?,NULL)', (nonce, tid))
        except sqlite3.IntegrityError:
            raise Error('本次发送已登记，请刷新核对会话')
        self.starting.add(nonce)
        original = tid
        if original:
            self.starting.add(original)
        run = None
        try:
            if tid:
                await self.console.release(tid)
            self.journal.start(nonce,cwd,tid,sandbox=='read-only')
            params = dict(cwd=cwd, approvalPolicy=approval, approvalsReviewer=reviewer, sandbox=sandbox)
            def matches(reply):
                return (reply.get('approvalPolicy')==approval
                        and (reply.get('sandbox') or {}).get('type')==policy['type']
                        and ('permissionMode' not in d or reply.get('approvalsReviewer')==reviewer))

            if model:
                params['model'] = model
            if tid:
                thread = await self.check_thread(tid, cwd)
                if thread['status']['type'] == 'active':
                    raise Error('对话正在运行，请等待结束')
                if d.get('after'):
                    last=(await self.rpc.call('thread/turns/list',dict(threadId=tid,limit=1,
                         sortDirection='desc',itemsView='summary')))['data']
                    if not last or last[0]['id']!=d['after'] or last[0]['status']!='completed':
                        raise Error('已有新消息或上一轮未完成，队列已暂停')
                resume = dict(**params, threadId=tid, excludeTurns=True)
                response = await self.rpc.call('thread/resume', resume)
                # A loaded writer may ignore changed overrides on resume. Only
                # release this idle subscription, before submitting any turn.
                if ('permissionMode' in d or sandbox=='danger-full-access') and not matches(response):
                    if response.get('cwd')!=cwd or response['thread']['id']!=tid:
                        raise Error('会话或工作目录发生变化')
                    if (await self.check_thread(tid,cwd))['status']['type']=='active':
                        raise Error('对话正在运行，请等待结束')
                    await self.rpc.call('thread/unsubscribe',dict(threadId=tid))
                    response = await self.rpc.call('thread/resume', resume)
            else:
                response = await self.rpc.call('thread/start', params)
            thread = response['thread']
            if response['cwd'] != cwd or (tid and thread['id'] != tid):
                raise Error('会话或工作目录发生变化，已停止提交')
            if sandbox=='danger-full-access' and not self.full_access_enabled():
                raise Error('本机已关闭完整访问，本轮没有执行')
            if 'permissionMode' in d or sandbox=='danger-full-access':
                if not matches(response):
                    raise Error('Codex 未确认所选权限，本轮没有执行。请检查本机策略')
            tid = thread['id']
            self.db.execute('UPDATE sent SET thread=? WHERE nonce=?', (tid, nonce))
            run = self.runs[tid] = dict(id='', nonce=nonce, tid=tid, noPrompts=approval=='never', cwd=cwd, path=thread.get('path'), parts={}, steps={}, q=d['text'], status='inProgress')
            options = dict(threadId=tid, input=inputs, clientUserMessageId=nonce,
                           approvalPolicy=approval, approvalsReviewer=reviewer, sandboxPolicy=policy)
            if model:
                options['model'] = model
                if effort:
                    options['effort'] = effort
            try:
                result = await self.rpc.call('turn/start', options)
            except TimeoutError:
                if not run['id']:
                    raise
            else:
                run['id'] = result['turn']['id']
            self.db.execute('UPDATE sent SET turn=? WHERE nonce=?', (run['id'], nonce))
            self.journal.record(run)
            self.db.execute('DELETE FROM checkpoints WHERE thread=? AND turn!=?',(tid,run['id']))
            auto = not original and d.get('autoTitle') is True and not thread.get('name')
            if auto and tid not in self.titles.jobs:
                self.titles.start(tid,cwd,d['text'])
            return dict(remote=tid, turn=run['id'], created=thread['createdAt'], mode=sandbox,
                        approval=approval, reviewer=reviewer, titlePending=auto)
        except BaseException:
            if run and run['status']=='inProgress':
                run.update(status='failed', error='发送状态未知，请先核对历史记录')
            self.db.execute("UPDATE tasks SET status=?,ended=? WHERE nonce=? AND status='starting'",
                            ('unknown' if run else 'failed', int(time.time()),nonce))
            raise
        finally:
            self.starting.discard(nonce)
            self.starting.discard(original)
            finished = [k for k, v in self.runs.items() if v['status'] != 'inProgress']
            for k in finished[:-16]:
                del self.runs[k]
