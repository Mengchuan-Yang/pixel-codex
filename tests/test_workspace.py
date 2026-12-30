import asyncio
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'bridge'))
from workspace import Error, Workspace, project, present, turn_details


class Server:
    def __init__(self, directory):
        self.cwd = directory
        self.calls, self.responses = [], []

    async def connect(self):
        pass

    def send(self, v):
        self.responses.append(v)

    async def call(self, name, p):
        self.calls.append((name,p))
        if name == 'model/list':
            return dict(data=[dict(model='test', displayName='Test', hidden=False, isDefault=True,
                    supportedReasoningEfforts=[dict(reasoningEffort=v) for v in ('high','max')],
                    defaultReasoningEffort='high'), dict(hidden=True)])
        if name == 'config/read':
            return dict(config={})
        if name == 'thread/name/set':
            self.title=p['name']
            return {}
        if name == 'turn/start':
            await asyncio.sleep(.01)
            return {'turn':{'id':'turn-1'}}
        return dict(cwd=self.cwd,thread=dict(cwd=self.cwd,id='first',status={'type':'idle'},
                                           createdAt=10, updatedAt=11, name=getattr(self,'title',None)),model='test')


class TestWorkspace(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        root = Path(self.temp.name).resolve()
        env = patch.dict(os.environ, HOME=str(root))
        env.start()
        self.addCleanup(env.stop)
        self.cwd=project('~/test', True)
        self.other=project('~/other', True)
        self.w=Workspace(root)
        self.addCleanup(self.w.db.close)
        self.w.rpc=Server(self.cwd)
        self.msg=dict(op='send',cwd=self.cwd,text='hello',nonce='a'*32,readonly=False)

    def test_paths(self):
        self.assertEqual(project('test'), self.cwd)
        (Path(self.cwd)/'escape').symlink_to('/')
        for path in ['/','~','~/.codex','~/test/../../other','test/escape/tmp','none']:
            with self.assertRaises(Error):
                project(path)

    async def test_directory_picker(self):
        base = Path(self.cwd)
        (base/'项目 甲').mkdir()
        (base/'.private').mkdir()
        (base/'skip').touch()
        (base/'alias').symlink_to(self.other)
        (base/'escape').symlink_to('/')
        result = await self.w.request(dict(op='folders',parts=['test']))
        self.assertEqual(result,dict(cwd=self.cwd,names=['项目 甲']))
        for parts in (['..'],['test','escape'],['test','alias'],['test','.private'],['/'],['~/'],None):
            with self.assertRaises(Error):
                await self.w.request(dict(op='folders',parts=parts))
        self.assertEqual(self.w.rpc.calls,[])

    async def test_create_folder(self):
        for parts in ([], ['test']):
            req=dict(op='createFolder',parts=parts,name='测试 项目🗂️')
            result=await self.w.request(req)
            path=Path.home().joinpath(*parts,req['name'])
            self.assertTrue(path.is_dir())
            self.assertEqual(result,dict(cwd=str(path)))
            self.assertIn(req['name'],(await self.w.request(dict(op='folders',parts=parts)))['names'])
            with self.assertRaisesRegex(Error,'已存在'):
                await self.w.request(req)
        self.assertEqual(self.w.rpc.calls,[])

    async def test_create_folder_limits(self):
        root=Path(self.cwd)
        (root/'file').write_text('keep')
        (root/'alias').symlink_to(self.other)
        (root/'.private').mkdir()
        for name in (None,{},'', '  ', '.', '..', '.hidden', 'a/b', '../x', 'a\\b',
                     'a\0b','a\nb','字'*86,'file','alias'):
            with self.subTest(name=name),self.assertRaises(Error):
                await self.w.request(dict(op='createFolder',parts=['test'],name=name))
        for parts in (None,'test',['test','..'],['test','alias'],['test','.private'],
                      ['test','file'],['test','missing'],['/tmp'],['test','a/b']):
            with self.subTest(parts=parts),self.assertRaises(Error):
                await self.w.request(dict(op='createFolder',parts=parts,name='child'))
        self.assertEqual((root/'file').read_text(),'keep')
        self.assertFalse((Path(self.other)/'child').exists())
        self.assertFalse((root/'missing').exists())

    async def test_create_folder_atomic(self):
        req=dict(op='createFolder',parts=['test'],name='并发创建')
        results=await asyncio.gather(*(self.w.request(req) for _ in range(8)),return_exceptions=True)
        self.assertEqual(sum(isinstance(v,dict) for v in results),1)
        self.assertEqual(sum(isinstance(v,Error) for v in results),7)

    async def test_rename_thread(self):
        req=dict(op='renameThread',remote='first',cwd=self.cwd,name='新名称')
        for change in (dict(cwd=self.other),dict(remote='other'),dict(name='  '),dict(name='a\nb')):
            with self.assertRaises(Error):
                await self.w.request({**req,**change})
        self.assertFalse(any(x=='thread/name/set' for x,_ in self.w.rpc.calls))
        result=await self.w.request(req)
        self.assertEqual((result['title'],result['remote'],result['named']),('新名称','first',True))
        self.assertEqual(self.w.rpc.calls[-2],('thread/name/set',dict(threadId='first',name='新名称')))

    async def test_matching_cwd(self):
        with self.assertRaises(Error):
            await self.w.request(dict(self.msg,remote='first',cwd=self.other))
        self.assertEqual([c[0] for c in self.w.rpc.calls],['thread/read'])

    async def test_no_general_rpc_proxy(self):
        with self.assertRaises(Error):
            await self.w.request(dict(op='command/exec',cwd=self.cwd))
        self.assertEqual(self.w.rpc.calls,[])

    async def test_exactly_one_dispatch(self):
        results=await asyncio.gather(self.w.request(self.msg),self.w.request(self.msg),return_exceptions=True)
        self.assertEqual(sum(isinstance(x,Error) for x in results),1)
        self.assertEqual(sum(m=='turn/start' for m,p in self.w.rpc.calls),1)
        recovered=await self.w.request(dict(op='recover',nonce=self.msg['nonce']))
        self.assertEqual((recovered['remote'],recovered['turn']),('first','turn-1'))
        with self.assertRaises(Error):
            await self.w.request(dict(self.msg,remote='first',nonce='b'*32))

    async def test_composer_parameters(self):
        self.w.models = {'test': {'efforts': ['high', 'max']}}
        with self.assertRaises(Error):
            await self.w.request(dict(self.msg, model='test', effort='invalid'))
        self.assertFalse(any(op.startswith(('thread/', 'turn/')) for op,_ in self.w.rpc.calls))
        with self.assertRaises(Error):
            await self.w.request(dict(self.msg, model='test', effort='max', following=True))
        await self.w.request(dict(self.msg, remote='first', model='test', effort='max'))
        resume, turn = self.w.rpc.calls[-2:]
        self.assertEqual((resume[0], resume[1]['cwd'], resume[1]['model']),
                         ('thread/resume', self.cwd, 'test'))
        self.assertEqual((turn[0], turn[1]['model'], turn[1]['effort']),
                         ('turn/start', 'test', 'max'))

    def test_runtime_by_turn(self):
        folder = Path.home()/'.codex/sessions'
        folder.mkdir(parents=True)
        f = folder/'rollout-first.jsonl'
        f.write_text('\n'.join(json.dumps(dict(type=t, payload=dict(turn_id=i, thread_id=k, model=m,
                    effort='max', secret='excluded'))) for t,i,k,m in [
                        ('turn_context','one','first','test'),
                        ('token_usage_record','one','other','bad'),
                        ('token_usage_record','one','first','real'),
                        ('turn_context','two','first','different')]))
        self.assertEqual(turn_details(f,'first',{'one'}),{'one':dict(contextModel='test',used=['real'],effort='max')})
        self.assertEqual(turn_details(f,'second',{'one'}),{})
        self.assertEqual(turn_details(f,'first',{'missing'}),{})

    async def test_plan_is_read_only(self):
        await self.w.request(dict(self.msg,plan=True))
        method,p=self.w.rpc.calls[-1]
        self.assertEqual(method,'turn/start')
        self.assertEqual(p['sandboxPolicy']['type'],'readOnly')
        self.assertEqual(p['approvalsReviewer'],'user')
        self.assertFalse(p['sandboxPolicy']['networkAccess'])

    async def test_approval_scope_and_replay(self):
        ack=await self.w.request(self.msg)
        self.w.notice(dict(method='item/commandExecution/requestApproval',id=7,
                           params=dict(threadId='first',turnId='turn-1',command='pwd')))
        info=self.w.snapshot('first')['approval']
        request=dict(op='approve',remote='first',cwd=self.cwd,turn=ack['turn'],token=info['token'],allow=True)
        for bad in [dict(cwd=self.other),dict(turn='bad'),dict(token='bad')]:
            with self.assertRaises(Error):
                await self.w.request({**request,**bad})
        self.assertFalse(self.w.rpc.responses)
        await self.w.request(request)
        self.assertEqual(self.w.rpc.responses,[dict(id=7,result=dict(decision='accept'))])
        with self.assertRaises(Error):
            await self.w.request(request)

    async def test_expiration_unknown_requests_and_interrupt(self):
        await self.w.request(self.msg)
        self.w.notice(dict(method='item/fileChange/requestApproval',id=8,
                           params=dict(threadId='first',turnId='turn-1',grantRoot=self.cwd)))
        self.w.expire(self.w.snapshot('first')['approval']['token'])
        self.assertEqual(self.w.rpc.responses[-1]['result']['decision'],'decline')
        self.w.notice(dict(id=9,method='unknown',params={}))
        self.assertIn('error',self.w.rpc.responses[-1])
        await self.w.request(dict(op='stop',cwd=self.cwd,remote='first',turn='turn-1'))
        self.assertEqual(self.w.rpc.calls[-1][0],'turn/interrupt')

    async def test_stream_interleaving_and_disconnect(self):
        await self.w.request(self.msg)
        for tid,part in [('first','A'),('other','wrong'),('first','B')]:
            self.w.notice(dict(method='item/agentMessage/delta',params=dict(threadId=tid,
                        turnId='turn-1',itemId='msg',delta=part)))
        self.assertEqual(self.w.snapshot('first')['a'],'AB')
        self.w.lost()
        self.assertEqual(self.w.snapshot('first')['status'],'failed')

    def test_attachments(self):
        f=dict(mime='text/plain',name='demo',data='aGVsbG8=')
        self.assertIn('hello',self.w.inputs(dict(self.msg,attachment=f),self.cwd)[0]['text'])
        with self.assertRaises(Error):
            self.w.inputs(dict(self.msg,attachment=dict(f,data='AA==')),self.cwd)

    def test_history_projection(self):
        msg=present(dict(id='one',status='completed',items=[
            dict(type='userMessage',content=[dict(type='text',text='hi')]),
            dict(type='reasoning',content=['private']),
            dict(type='agentMessage',text='answer')]))
        self.assertEqual((msg['q'],msg['a']),('hi','answer'))
        self.assertNotIn('private',str(msg))
