"""Typed operations for the phone. Never forward an arbitrary RPC method."""
import asyncio
import base64
import re
import secrets
import sqlite3
import time
from pathlib import Path
from rpc import Codex, Error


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


def summary(t):
    first = (t.get('name') or t.get('preview') or '新对话').strip()
    return dict(remote=t['id'], title=first.split('\n')[0][:48],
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


class Workspace:
    def __init__(self, root):
        self.root = root
        self.rpc = Codex(self.notice, self.lost)
        self.runs = {}
        self.starting = set()
        self.approvals = {}
        self.changes = {}
        self.skills = {}
        self.models = {}
        self.db = sqlite3.connect(root / 'dispatch.sqlite', isolation_level=None)
        self.db.execute('CREATE TABLE IF NOT EXISTS sent(nonce TEXT PRIMARY KEY, thread TEXT, turn TEXT)')

    def lost(self):
        for run in self.runs.values():
            if run['status'] == 'inProgress':
                run.update(status='failed', error='服务已中断，刷新历史后再决定是否重试')
        self.approvals.clear()
        self.changes.clear()

    def notice(self, packet):
        method, p = packet['method'], packet.get('params') or {}
        tid = p.get('threadId')
        run = self.runs.get(tid)
        if 'id' in packet:
            if method in ('item/commandExecution/requestApproval', 'item/fileChange/requestApproval'):
                if not run or run['status'] != 'inProgress' or run.get('id') not in ('', p.get('turnId')):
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
        if method == 'turn/started':
            run['id'] = turn['id']
        elif method == 'item/agentMessage/delta':
            key = p['itemId']
            run['parts'][key] = run['parts'].get(key, '') + p['delta']
        elif method in ('item/started', 'item/completed'):
            item = p['item']
            if item['type'] == 'fileChange':
                key = (tid, item['id'])
                if method == 'item/started':
                    self.changes[key] = '\n'.join(c['path']+'\n'+c.get('diff','') for c in item['changes'])
                else:
                    self.changes.pop(key, None)
            if item['type'] in ('agentMessage', 'plan') and item.get('text'):
                run['parts'][item['id']] = item['text']
            elif desc := step(item):
                run['steps'][item['id']] = desc
        elif method == 'turn/completed':
            run.update(status=turn['status'], error=(turn.get('error') or {}).get('message', '')[:500])
            for key in list(self.changes):
                if key[0] == tid:
                    del self.changes[key]
            for token, (owner, _, _) in list(self.approvals.items()):
                if owner == tid:
                    del self.approvals[token]

    def expire(self, token):
        if token in self.approvals:
            tid, rid, _ = self.approvals.pop(token)
            self.runs[tid]['steps'][token] = '审批超时，已拒绝'
            self.rpc.send(dict(id=rid, result=dict(decision='decline')))

    def snapshot(self, tid):
        r = self.runs[tid]
        return dict(id=r['id'], remote=tid, q=r['q'], a='\n\n'.join(r['parts'].values()),
                    status=r['status'], steps=list(r['steps'].values()), error=r.get('error', ''),
                    approval=next((v for t, _, v in self.approvals.values() if t == tid), None))

    async def hello(self):
        account, models = await asyncio.gather(
            self.rpc.call('account/read', {'refreshToken': False}), self.rpc.call('model/list', {}))
        a = account.get('account') or {}
        self.models = {m['model']: dict(name=m['model'], label=m['displayName'],
                       efforts=[e['reasoningEffort'] for e in m['supportedReasoningEfforts']],
                       default=m['isDefault']) for m in models['data'] if not m['hidden']}
        return dict(version=self.rpc.version, account=a.get('type'), plan=a.get('planType'),
                    models=list(self.models.values()), active=[
                        dict(remote=t, cwd=r['cwd']) for t, r in self.runs.items() if r['status']=='inProgress'])

    async def check_thread(self, tid, cwd):
        thread = (await self.rpc.call('thread/read', dict(threadId=tid, includeTurns=False)))['thread']
        if thread['cwd'] != cwd or thread['id'] != tid:
            raise Error('工作目录与原会话不一致')
        return thread

    async def request(self, d):
        op = d['op']
        if op == 'health':
            return dict(active=bool(self.starting or any(r['status']=='inProgress' for r in self.runs.values())))
        if op == 'project':
            return dict(cwd=project(d['cwd'], d.get('create') is True))
        await self.rpc.connect()
        if op == 'hello':
            return await self.hello()
        if op == 'recover':
            row = self.db.execute('SELECT thread,turn FROM sent WHERE nonce=?', (d['nonce'],)).fetchone()
            return dict(remote=row[0] if row else None, turn=row[1] if row else None,
                        starting=d['nonce'] in self.starting)
        cwd = project(d['cwd'])
        tid = d.get('remote')
        if op == 'list':
            page = await self.rpc.call('thread/list', dict(cwd=cwd, limit=50, cursor=d.get('cursor'),
                        sortKey='created_at', sortDirection='desc', sourceKinds=['cli','appServer','vscode','exec']))
            return dict(chats=[summary(t) for t in page['data'] if t['cwd'] == cwd], cursor=page['nextCursor'])
        if op == 'skills':
            entries = await self.rpc.call('skills/list', dict(cwds=[cwd]))
            self.skills[cwd] = {s['name']: s['path'] for e in entries['data']
                                for s in e['skills'] if s.get('enabled', True)}
            return dict(names=sorted(self.skills[cwd]))
        if op == 'read':
            thread = await self.check_thread(tid, cwd)
            page = await self.rpc.call('thread/turns/list', dict(threadId=tid, limit=16,
                        cursor=d.get('cursor'), itemsView='full', sortDirection='desc'))
            return dict(messages=[present(t) for t in reversed(page['data'])],
                        cursor=page['nextCursor'], **summary(thread))
        if op == 'send':
            return await self.send(d, tid, cwd)
        run = self.runs.get(tid)
        if not run or run['cwd'] != cwd:
            raise Error('任务已不在运行，刷新查看记录')
        if op == 'status':
            return self.snapshot(tid)
        if not run['id'] or run['id'] != d.get('turn') or run['status'] != 'inProgress':
            raise Error('任务状态已改变')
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
        text = d.get('text', '').strip()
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
        if f := d.get('attachment'):
            data = f['data']
            if len(data) > 4*1024*1024:
                raise Error('附件过大')
            raw = base64.b64decode(data, validate=True)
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
        nonce = d['nonce']
        if not re.fullmatch('[0-9a-f]{32}', nonce):
            raise Error('缺少有效的发送编号')
        if tid and (tid in self.starting or self.runs.get(tid, {}).get('status') == 'inProgress'):
            raise Error('当前对话仍在执行')
        inputs = self.inputs(d, cwd)
        model, effort = d.get('model'), d.get('effort')
        if model and (model not in self.models or effort and effort not in self.models[model]['efforts']):
            raise Error('请重新选择模型和推理强度')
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
            readonly = d.get('readonly', True) is not False or bool(d.get('plan'))
            params = dict(cwd=cwd, approvalPolicy='on-request', approvalsReviewer='user',
                          sandbox='read-only' if readonly else 'workspace-write')
            if model:
                params['model'] = model
            if tid:
                thread = await self.check_thread(tid, cwd)
                if thread['status']['type'] == 'active':
                    raise Error('对话正在运行，请等待结束')
                response = await self.rpc.call('thread/resume', dict(**params, threadId=tid, excludeTurns=True))
            else:
                response = await self.rpc.call('thread/start', params)
            thread = response['thread']
            if response['cwd'] != cwd or (tid and thread['id'] != tid):
                raise Error('会话或工作目录发生变化，已停止提交')
            tid = thread['id']
            self.db.execute('UPDATE sent SET thread=? WHERE nonce=?', (tid, nonce))
            run = self.runs[tid] = dict(id='', cwd=cwd, parts={}, steps={}, q=d['text'], status='inProgress')
            options = dict(threadId=tid, input=inputs, clientUserMessageId=nonce,
                           approvalPolicy='on-request', approvalsReviewer='user',
                           sandboxPolicy=dict(type='readOnly', networkAccess=False) if readonly else
                           dict(type='workspaceWrite', writableRoots=[cwd], networkAccess=False,
                                excludeTmpdirEnvVar=False, excludeSlashTmp=False))
            if model:
                options['model'] = model
                if effort:
                    options['effort'] = effort
            result = await self.rpc.call('turn/start', options)
            run['id'] = result['turn']['id']
            self.db.execute('UPDATE sent SET turn=? WHERE nonce=?', (run['id'], nonce))
            return dict(remote=tid, turn=run['id'], created=thread['createdAt'], model=response['model'])
        except BaseException:
            if run:
                run.update(status='failed', error='发送状态未知，请先核对历史记录')
            raise
        finally:
            self.starting.discard(nonce)
            self.starting.discard(original)
            finished = [k for k, v in self.runs.items() if v['status'] != 'inProgress']
            for k in finished[:-16]:
                del self.runs[k]
