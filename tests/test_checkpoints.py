import unittest
from unittest.mock import patch
import test_workspace as base
from rpc import Error
from checkpoints import Checkpoints

class TestCheckpoint(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.api=self.w.checkpoints
        self.steers=[]
        self.last={}
        call=self.w.rpc.call
        async def fixture(name,p):
            if name=='turn/steer':
                self.steers.append(p)
                return {'turnId':p['expectedTurnId']}
            if name=='thread/turns/list':
                return dict(data=[self.last])
            return await call(name,p)
        self.w.rpc.call=fixture

    async def power(self,action='check'):
        return await self.w.request(dict(op='power',action=action))

    async def test_idle_reservation_excludes_dispatch(self):
        self.assertTrue((await self.power())['ready'])
        self.assertFalse(self.api.reserved())
        self.assertTrue((await self.power('reserve'))['ready'])
        with self.assertRaises(Error):await self.w.request(self.msg)
        with self.assertRaises(Error):await self.w.send(self.msg,None,self.cwd)
        await self.power('cancel')
        self.assertFalse(self.api.reserved())
        with self.assertRaises(Error):await self.power('execute')

    async def test_safe_point_requires_persisted_final(self):
        await self.w.request(self.msg)
        self.assertEqual((await self.power())['active'],1)
        self.assertFalse((await self.power('reserve'))['ready'])
        self.assertFalse(self.steers)
        for _ in range(2):
            self.assertEqual((await self.power('save'))['waiting'],1)
        self.assertEqual(len(self.steers),1)
        tid,cwd,turn,marker=self.api.pending()[0]
        self.assertEqual(self.steers[0]['expectedTurnId'],turn)
        self.assertIn(marker,self.steers[0]['input'][0]['text'])
        self.last=dict(id=turn,status='completed',items=[dict(type='agentMessage',text=marker+'已完成单元测试，下一步验证界面。')])
        self.assertFalse((await self.power())['ready'])
        self.w.runs[tid]['status']='completed'
        self.assertTrue((await self.power('reserve'))['ready'])
        points=Checkpoints(self.w).saved()
        self.assertEqual((points[0]['remote'],points[0]['cwd'],points[0]['turn']),(tid,cwd,turn))
        self.assertEqual(points[0]['note'],'已完成单元测试，下一步验证界面。')

    async def test_failure_never_exits(self):
        await self.w.request(self.msg)
        await self.power('save')
        tid,_,turn,marker=self.api.pending()[0]
        self.w.runs[tid]['status']='failed'
        for status,text in [('completed','没有暂停'),('interrupted',marker+'不能确认所有写入都已完成')]:
            self.last=dict(id=turn,status=status,items=[dict(type='agentMessage',text=text)])
            with self.assertRaises(Error):await self.power('reserve')
            self.assertFalse(self.api.reserved())
        self.last=dict(id=turn,status='completed',items=[
            dict(type='agentMessage',phase='commentary',text=marker+'即将开始写入，还未完成'),
            dict(type='agentMessage',text='无法安全暂停')])
        with self.assertRaises(Error):await self.power('reserve')
        await self.power('cancel')
        self.assertFalse(self.api.pending())
        self.assertFalse(self.api.saved())

    async def test_multiple_and_approval(self):
        await self.w.request(self.msg)
        self.w.runs['second']=dict(self.w.runs['first'],id='second-id')
        self.w.approvals['pending']=('first','a',{})
        self.assertTrue((await self.power())['approval'])
        with self.assertRaises(Error):await self.power('save')
        self.assertFalse(self.steers)
        self.w.approvals.clear()
        self.assertEqual((await self.power('save'))['waiting'],2)
        self.assertCountEqual([s['expectedTurnId'] for s in self.steers],['turn-1','second-id'])

    async def test_external_task_and_starting_guard(self):
        self.w.starting.add('another')
        self.assertFalse((await self.power('reserve'))['ready'])
        self.w.starting.clear()
        with patch.object(self.api,'scan',return_value=({},False,1)):
            self.assertFalse((await self.power('reserve'))['ready'])
        self.assertFalse(self.api.reserved())

    async def test_live_plan_does_not_send_task_text(self):
        await self.w.request(self.msg)
        def notice(name,**params):
            self.w.notice(dict(method=name,params=dict(threadId='first',turnId='turn-1',**params)))
        notice('turn/plan/updated',plan=[dict(step='secret',status=s) for s in ('completed','inProgress','pending')])
        notice('item/started',item=dict(type='commandExecution',id='cmd',command='secret'))
        row=self.w.monitor(self.msg['nonce'])
        self.assertEqual((row['phase'],row['done'],row['total']),('执行命令',1,3))
        self.assertNotIn('secret',str(row))
        self.w.approvals['pending']=('first','a',{})
        self.assertEqual(self.w.monitor(self.msg['nonce'])['status'],'approval')
        notice('turn/completed',turn=dict(id='turn-1',status='completed'))
        self.assertNotIn('phase',self.w.monitor(self.msg['nonce']))
