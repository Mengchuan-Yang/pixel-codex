import asyncio
import time
import unittest
import test_workspace as base
from rpc import Error


class Timers(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.s=self.w.schedules
        self.due=int(time.time())+60

    def add(self,period=0):
        return self.s.request(self.cwd,dict(action='create',due=self.due,text='阅读文档',period=period))[0]

    async def test_no_replay(self):
        self.add()
        await asyncio.gather(*(self.s.tick(self.due) for i in range(12)))
        await self.s.tick(self.due+60)
        turns=[p for m,p in self.w.rpc.calls if m=='turn/start']
        self.assertEqual(len(turns),1)
        self.assertEqual(turns[0]['sandboxPolicy'],dict(type='readOnly',networkAccess=False))
        self.assertEqual(turns[0]['approvalPolicy'],'never')
        self.assertFalse(self.s.rows(self.cwd)[0]['enabled'])

    async def test_pause_and_missed(self):
        row=self.add(3600)
        with self.assertRaises(Error):self.s.request(self.other,dict(id=row['id'],action='remove'))
        self.s.request(self.cwd,dict(id=row['id'],action='pause'))
        await self.s.tick(self.due)
        self.s.request(self.cwd,dict(id=row['id'],action='resume'))
        await self.s.tick(self.due+1000)
        self.assertEqual(self.s.rows(self.cwd)[0]['due'],self.due+3600)
        self.assertFalse(self.w.rpc.calls)
        await self.s.tick(self.due+3600)
        await self.s.tick(self.due+7200)
        self.assertFalse(self.s.rows(self.cwd)[0]['enabled'])
        self.assertEqual(sum(m=='turn/start' for m,p in self.w.rpc.calls),1)
