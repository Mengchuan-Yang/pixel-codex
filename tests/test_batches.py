import asyncio
import unittest
from unittest.mock import AsyncMock

import test_workspace as base
from test_titles import sample


class BatchTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.names = {'a':'手动起名', 'b':None, 'c':'进行中', 'outside':'无关'}
        self.active = {'c'}
        self.pages = [['a','outside','c'], ['b','a']]
        self.seen = []
        self.failed = set()
        self.w.rpc.call = self.call
        self.w.titles.infer = AsyncMock(side_effect=self.infer)

    def thread(self, tid):
        return dict(id=tid, cwd=self.other if tid=='outside' else self.cwd,
            name=self.names[tid], preview='预览'+tid, createdAt=10, updatedAt=11,
            status=dict(type='active' if tid in self.active else 'idle'))

    async def call(self, method, args):
        if method=='thread/list':
            i=int(args.get('cursor') or 0)
            return dict(data=[self.thread(t) for t in self.pages[i]],
                        nextCursor=str(i+1) if i+1<len(self.pages) else None)
        tid=args['threadId']
        if method=='thread/read':
            return dict(thread=self.thread(tid))
        if method=='thread/turns/list':
            return dict(data=[sample(tid)],nextCursor=None)
        if method=='thread/name/set':
            self.names[tid]=args['name']
            return {}
        raise AssertionError(method)

    async def infer(self, content, recap):
        self.assertTrue(recap)
        tid=content[0]['user'][-1]
        self.seen.append(tid)
        if tid in self.failed:
            raise base.Error('失败')
        return '新标题'+tid, '摘要'

    async def batch(self, action='status', **kwargs):
        return await self.w.request(dict(op='projectTitles',cwd=self.cwd,action=action,**kwargs))

    async def finish(self):
        for _ in range(200):
            state=await self.batch()
            if not state['running']:
                return state
            await asyncio.sleep(.005)
        self.fail('batch stuck')

    async def test_pages_scope_and_restore(self):
        result=await self.batch('start',token='a'*32)
        again=await self.batch('start',token='b'*32)
        self.assertEqual(again['id'],result['id'])
        state=await self.finish()
        self.assertEqual((state['total'],state['changed'],state['skipped']), (3,2,1))
        self.assertEqual(self.seen,['a','b'])
        self.assertEqual(self.names['outside'],'无关')
        self.assertEqual(self.names['c'],'进行中')
        self.names['a']='稍后手动修改'
        await self.batch('undo',batch=state['id'],token='c'*32)
        result=await self.finish()
        self.assertEqual(self.names['a'],'稍后手动修改')
        self.assertEqual(self.names['b'],'预览b')
        self.assertEqual(self.seen,['a','b'])

    async def test_retry_and_no_replay(self):
        self.failed={'a'}
        await self.batch('start',token='a'*32)
        state=await self.finish()
        self.assertEqual(state['failed'],1)
        self.assertEqual(self.names['a'],'手动起名')
        self.assertEqual(self.names['b'],'新标题b')
        self.assertFalse((await self.batch('start',token='a'*32))['running'])
        self.failed.clear()
        await self.batch('retry',batch=state['id'],token='b'*32)
        self.assertEqual((await self.finish())['failed'],0)
        self.assertEqual(self.seen,['a','b','a'])

    async def test_stop_and_later_restore(self):
        started,go=asyncio.Event(),asyncio.Event()
        async def wait(*args):
            started.set()
            await go.wait()
            return await self.infer(*args)
        self.w.titles.infer=wait
        run=await self.batch('start',token='c'*32)
        await asyncio.wait_for(started.wait(),2)
        await self.batch('stop',batch=run['id'])
        go.set()
        state=await self.finish()
        self.assertTrue(state['stopped'])
        self.assertEqual(self.seen,['a'])
        self.assertEqual(self.names['b'],None)
        from batches import ProjectTitles
        self.w.batches=ProjectTitles(self.w)
        self.assertEqual((await self.batch())['id'],run['id'])
        await self.batch('undo',batch=run['id'],token='d'*32)
        await self.finish()
        self.assertEqual(self.names['a'],'手动起名')

    async def test_guard_moved_or_edited(self):
        async def edit(*args):
            self.names['a']='刚改的名字'
            self.names['b']='排队时改的名字'
            return await self.infer(*args)
        self.w.titles.infer=edit
        await self.batch('start',token='d'*32)
        state=await self.finish()
        self.assertEqual(self.names['a'],'刚改的名字')
        self.assertEqual(self.names['b'],'排队时改的名字')
        self.assertEqual(state['changed'],0)

    async def test_empty_and_stale_command(self):
        self.pages=[[]]
        with self.assertRaises(base.Error):
            await self.batch('start',token='invalid')
        await self.batch('start',token='a'*32)
        state=await self.finish()
        self.assertEqual(state['total'],0)
        with self.assertRaises(base.Error):
            await self.batch('undo',batch='wrong',token='b'*32)

    async def test_incomplete_scan_keeps_previous_undo(self):
        await self.batch('start',token='a'*32)
        old=await self.finish()
        self.w.project_page=AsyncMock(return_value=dict(data=[self.thread('a')],nextCursor='again'))
        await self.batch('start',token='b'*32)
        result=await self.finish()
        self.assertIn('本次未改名',result['error'])
        self.assertEqual(result['id'],old['id'])
        self.assertEqual(self.seen,['a','b'])
        await self.batch('undo',batch=old['id'],token='c'*32)
        self.assertEqual((await self.finish())['changed'],2)

    async def test_stop_before_scan(self):
        job=await self.batch('start',token='c'*32)
        await self.batch('stop',batch=job['id'])
        result=await self.finish()
        self.assertIn('本次未改名',result['error'])
        self.assertEqual(result['total'],0)
        self.assertEqual(self.seen,[])
