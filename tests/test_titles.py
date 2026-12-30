import asyncio
import json
import unittest
from unittest.mock import AsyncMock

import test_workspace as base
from titles import clean, history, parse


def sample(number):
    return dict(id=str(number), status='completed',items=[
        dict(type='userMessage',content=[dict(type='text',text=f'话题 {number}\n\n附件 a.txt\nPRIVATE')]),
        dict(type='commandExecution',command='PRIVATE'),
        dict(type='agentMessage',phase='commentary',text='PRIVATE'),
        dict(type='agentMessage',text=f'答复 {number}')])


class TitleTests(unittest.IsolatedAsyncioTestCase):
    setUp=base.TestWorkspace.setUp

    async def test_first_message_only(self):
        self.w.titles.infer=AsyncMock(return_value=('整理销售表',''))
        receipt=await self.w.request(dict(self.msg,autoTitle=True,text='整理销售表',
                                         attachments=[dict(name='private.txt',mime='text/plain',data='YWJj')]))
        self.assertTrue(receipt['titlePending'])
        await self.w.titles.jobs['first']
        self.w.titles.infer.assert_awaited_once_with([dict(user='整理销售表')],False)
        result=await self.w.request(dict(op='titleStatus',cwd=self.cwd,remote='first'))
        self.assertEqual(result['title'],'整理销售表')
        self.w.notice(dict(method='turn/completed',params=dict(threadId='first',turn=dict(id='turn-1',status='completed'))))
        again=await self.w.request(dict(self.msg,remote='first',nonce='b'*32,autoTitle=True))
        self.assertFalse(again['titlePending'])
        self.assertEqual(self.w.titles.infer.await_count,1)

    async def test_opt_out_and_legacy(self):
        self.w.titles.infer=AsyncMock()
        result=await self.w.request(self.msg)
        self.assertFalse(result['titlePending'])
        self.w.titles.infer.assert_not_awaited()

    async def test_manual_wins_over_delayed_auto(self):
        wait=asyncio.Event()
        async def slow(*args):
            await wait.wait()
            return '不应覆盖',''
        self.w.titles.infer=slow
        task=self.w.titles.start('first',self.cwd,'first')
        await asyncio.sleep(0)
        with self.assertRaises(base.Error):
            self.w.titles.start('first',self.cwd)
        await self.w.request(dict(op='renameThread',remote='first',cwd=self.cwd,name='手动名称'))
        wait.set()
        with self.assertRaises(base.Error):
            await task
        self.assertEqual(self.w.rpc.title,'手动名称')

    async def test_failure_does_not_change_send(self):
        self.w.titles.infer=AsyncMock(side_effect=TimeoutError())
        await self.w.request(dict(self.msg,autoTitle=True))
        with self.assertRaises(base.Error):
            await self.w.titles.jobs['first']
        self.assertEqual(self.w.runs['first']['status'],'inProgress')
        self.assertNotIn('thread/name/set',[op for op,_ in self.w.rpc.calls])
        self.assertFalse(self.w.titles.jobs)

    async def test_retitle_all_pages_without_private_material(self):
        old=self.w.rpc.call
        async def paged(method,args):
            if method=='thread/turns/list':
                if args['cursor']:
                    return dict(data=[sample(1)],nextCursor=None)
                return dict(data=[sample(3),sample(2)],nextCursor='p2')
            return await old(method,args)
        self.w.rpc.call=paged
        self.w.titles.infer=AsyncMock(return_value=('话题变更','话题由一变为三'))
        result=await self.w.request(dict(op='aiTitle',remote='first',cwd=self.cwd))
        self.assertEqual(result['recap'],'话题由一变为三')
        self.assertEqual(self.w.rpc.title,'话题变更')
        rows,recap=self.w.titles.infer.await_args.args
        self.assertTrue(recap)
        self.assertEqual([r['user'] for r in rows],['话题 1','话题 2','话题 3'])
        self.assertNotIn('PRIVATE',str(rows))

    async def test_history_limits(self):
        self.w.rpc.call=AsyncMock(return_value=dict(data=[sample(n) for n in range(250,0,-1)],nextCursor=None))
        rows=await history(self.w.rpc,'first')
        self.assertEqual(len(rows),100)
        self.assertEqual((rows[0]['user'],rows[-1]['user']),('话题 1','话题 250'))
        for page in [dict(data=[],nextCursor=None),dict(data=[],nextCursor='cycle'),
                     dict(data=[dict(status='inProgress')],nextCursor=None)]:
            self.w.rpc.call=AsyncMock(return_value=page)
            with self.assertRaises(base.Error):
                await history(self.w.rpc,'first')

    async def test_wrong_directory_rejected(self):
        self.w.titles.infer=AsyncMock()
        with self.assertRaises(base.Error):
            await self.w.request(dict(op='aiTitle',remote='first',cwd=self.other))
        self.w.titles.infer.assert_not_called()

    def test_invalid_response_and_link_redaction(self):
        for name in ['','标题\n注入','https://example.com','PX-'+'1'*16,'太长'*16,None]:
            with self.assertRaises(base.Error):
                parse(json.dumps(dict(title=name)),False)
        self.assertNotIn('private',clean('https://x.com/private?id=1，帮我整理'))
        self.assertNotIn('PX-',clean('PX-'+'b'*16))
