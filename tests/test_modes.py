import asyncio
import unittest
import base64
import test_workspace as base


class Modes(unittest.IsolatedAsyncioTestCase):
    setUp=base.TestWorkspace.setUp

    async def test_requires_local_grant(self):
        with self.assertRaises(base.Error):
            await self.w.request(dict(self.msg,full=True))
        self.assertEqual(self.w.rpc.calls,[])

    async def test_legacy_and_malformed(self):
        for value in ('true',1,{},None):
            with self.assertRaises(base.Error):
                await self.w.request(dict(self.msg,full=value))
        await self.w.request(self.msg)
        self.assertEqual(self.w.rpc.calls[-1][1]['sandboxPolicy']['type'],'workspaceWrite')

    async def test_full_start_and_resume(self):
        (self.w.root/'full-access.enabled').touch(mode=0o600)
        for i in range(2):
            self.w.rpc.calls.clear()
            old=self.w.rpc.call
            async def echo(method,args):
                value=await old(method,args)
                if method in ('thread/start','thread/resume'):
                    value.update(sandbox={'type':'dangerFullAccess'},approvalPolicy='never')
                return value
            self.w.rpc.call=echo
            await self.w.request(dict(self.msg,remote='first' if i else None,nonce=str(i)*32,full=True))
            self.w.rpc.call=old
            (op,t),(_,u)=self.w.rpc.calls[-2:]
            self.assertEqual(op,'thread/resume' if i else 'thread/start')
            self.assertEqual(t['sandbox'],'danger-full-access')
            self.assertEqual(u['sandboxPolicy'],{'type':'dangerFullAccess'})
            self.assertEqual((t['approvalPolicy'],u['approvalPolicy']),('never','never'))
            self.w.notice(dict(id=4,method='item/commandExecution/requestApproval',
                               params=dict(threadId='first',turnId='turn-1',command='pwd')))
            self.assertFalse(self.w.approvals)
            self.assertEqual(self.w.rpc.responses[-1]['result']['decision'],'decline')
            self.w.notice(dict(method='turn/completed',params=dict(threadId='first',turn=dict(id='turn-1',status='completed'))))

    async def test_mismatched_policy_stops_before_turn(self):
        (self.w.root/'full-access.enabled').touch(mode=0o600)
        with self.assertRaises(base.Error):
            await self.w.request(dict(self.msg,full=True))
        self.assertNotIn('turn/start',[op for op,_ in self.w.rpc.calls])

    async def test_plan_and_missing_readonly_stay_readonly(self):
        (self.w.root/'full-access.enabled').touch(mode=0o600)
        for i,opts in enumerate([dict(plan=True,readonly=False),dict(readonly=True),{}]):
            msg=dict(self.msg,full=True,nonce=str(i)*32)
            del msg['readonly']
            await self.w.request(dict(msg,**opts))
            settings=self.w.rpc.calls[-1][1]
            self.assertEqual(settings['sandboxPolicy'],dict(type='readOnly',networkAccess=False))
            self.assertEqual(settings['approvalPolicy'],'never')
            self.w.notice(dict(method='turn/completed',params=dict(threadId='first',turn=dict(id='turn-1',status='completed'))))

    async def test_concurrent_sends_and_nonce(self):
        batch=[self.w.request(dict(self.msg,remote='first',nonce=f'{i:032x}')) for i in range(60)]
        values=await asyncio.gather(*batch,return_exceptions=True)
        self.assertEqual(sum(isinstance(v,dict) for v in values),1)
        self.assertEqual(sum(m=='turn/start' for m,_ in self.w.rpc.calls),1)

    async def test_started_notice_recovers_lost_ack(self):
        call=self.w.rpc.call
        async def delayed(method, args):
            if method!='turn/start':
                return await call(method,args)
            self.w.notice(dict(method='turn/started',params=dict(threadId='first',turn=dict(id='real-turn'))))
            raise TimeoutError
        self.w.rpc.call=delayed
        result=await self.w.request(self.msg)
        ack=await self.w.request(dict(op='recover',nonce=self.msg['nonce']))
        self.assertEqual(result['turn'],'real-turn')
        self.assertEqual(ack['turn'],result['turn'])
        self.assertEqual(self.w.journal.items(self.cwd)[0]['status'],'inProgress')

    def test_input_limits(self):
        def inputs(text='x',files=None):
            return self.w.inputs(dict(text=text,attachments=files or []),self.cwd)
        self.assertEqual(len(inputs('字'*64000)[0]['text']),64000)
        ref=dict(px='PX-'+'0'*16)
        inputs(files=[ref]*16)
        def attachment(size,mime='text/plain'):
            return dict(name='test',mime=mime,data=base64.b64encode(b'x'*size).decode())
        inputs(files=[attachment(96*1024)])
        image=attachment(3*1024*1024,'image/png')
        self.assertEqual(len(inputs(files=[image]*3)),4)
        for t,files in [('x'*64001,[]),('x',[ref]*17),('x',[attachment(96*1024+1)]),
                        ('x',[image]*3+[attachment(1)]),('x',[dict(image,data='!')]),(None,[]),
                        ('x',[None]),('x',[dict(px=None)]),('x',[{}])]:
            with self.subTest(textLength=len(t or ''),count=len(files)),self.assertRaises(base.Error):
                inputs(t,files)

    async def test_presets(self):
        call=self.w.rpc.call
        async def echo(method,args):
            value=await call(method,args)
            if method=='thread/start':
                value.update(approvalsReviewer=args['approvalsReviewer'],approvalPolicy=args['approvalPolicy'],
                    sandbox={'type':'readOnly' if args['sandbox']=='read-only' else 'workspaceWrite'})
            return value
        self.w.rpc.call=echo
        for i,(mode,kind,reviewer) in enumerate([('default','workspaceWrite','user'),
                ('auto','workspaceWrite','auto_review'),('read','readOnly','user')]):
            await self.w.request(dict(self.msg,nonce=str(i)*32,permissionMode=mode,readonly=mode=='read'))
            start,turn=[v for _,v in self.w.rpc.calls[-2:]]
            for args in (start,turn):
                self.assertEqual(args['approvalPolicy'],'on-request')
                self.assertEqual(args['approvalsReviewer'],reviewer)
            self.assertEqual(turn['sandboxPolicy']['type'],kind)
            self.w.notice(dict(method='turn/completed',params=dict(threadId='first',turn=dict(id='turn-1',status='completed'))))

    async def test_custom_uses_effective_project_config(self):
        call=self.w.rpc.call
        policy=dict(type='workspaceWrite',networkAccess=True,writableRoots=[self.cwd],
                    excludeTmpdirEnvVar=True,excludeSlashTmp=True)
        async def echo(method,args):
            value=await call(method,args)
            if method in ('thread/start','thread/resume'):
                value.update(approvalsReviewer='auto_review',approvalPolicy='on-request',sandbox=policy)
                if args.get('ephemeral'):
                    value['thread']['id']='probe'
                    self.assertNotIn('sandbox',args)
            return value
        self.w.rpc.call=echo
        await self.w.request(dict(self.msg,remote='first',permissionMode='custom'))
        self.assertIn(('thread/unsubscribe',dict(threadId='probe')),self.w.rpc.calls)
        turn=self.w.rpc.calls[-1][1]
        self.assertEqual(turn['sandboxPolicy'],policy)
        self.assertEqual(turn['approvalsReviewer'],'auto_review')

    async def test_unrecognized_mode_and_policy_mismatch(self):
        for mode in ('oops',[],None,'auto'):
            with self.assertRaises(base.Error):
                await self.w.request(dict(self.msg,permissionMode=mode))
        self.assertNotIn('turn/start',[m for m,_ in self.w.rpc.calls])

    async def test_cached_writer_must_reload_before_turn(self):
        call=self.w.rpc.call
        async def cached(method,args):
            value=await call(method,args)
            if method=='thread/resume':
                fresh=any(m=='thread/unsubscribe' for m,_ in self.w.rpc.calls)
                value.update(sandbox=dict(type='workspaceWrite' if fresh else 'dangerFullAccess'),
                             approvalsReviewer='auto_review' if fresh else 'user',
                             approvalPolicy='on-request' if fresh else 'never')
            return value
        self.w.rpc.call=cached
        await self.w.request(dict(self.msg,remote='first',permissionMode='auto'))
        ops=[m for m,_ in self.w.rpc.calls]
        self.assertEqual(ops[-3:],['thread/unsubscribe','thread/resume','turn/start'])
        self.assertEqual(ops.count('turn/start'),1)
