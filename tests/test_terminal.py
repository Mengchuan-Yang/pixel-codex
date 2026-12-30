import asyncio
from unittest import IsolatedAsyncioTestCase
from unittest.mock import AsyncMock, patch

import test_workspace as base
from terminal_ui import Terminal


class TermuxTests(IsolatedAsyncioTestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.addCleanup(self.w.console.close)
        self.w.rpc.socket = str(self.w.root / 'server.sock')
        self.open = dict(op='termuxOpen', cwd=self.cwd, remote='first', permissionMode='read', readonly=True)
        self.active = False
        call = self.w.rpc.call

        async def respond(method, args):
            reply = await call(method, args)
            if method == 'thread/read' and self.active:
                reply['thread']['status']['type'] = 'active'
            if method == 'thread/resume':
                reply.update(approvalPolicy='on-request', approvalsReviewer='user', sandbox={'type': 'readOnly'})
            return reply
        self.w.rpc.call = respond
        self.launch = AsyncMock()
        mock = patch.object(Terminal, 'launch', self.launch)
        mock.start()
        self.addCleanup(mock.stop)

    async def test_one_terminal_and_no_parallel_writers(self):
        first, second = await asyncio.gather(self.w.request(self.open), self.w.request(self.open))
        self.assertFalse(first['reused'])
        self.assertTrue(second['reused'])
        self.launch.assert_awaited_once()
        self.active = True
        self.assertTrue((await self.w.request({'op': 'health'}))['active'])
        with self.assertRaises(base.Error):
            await self.w.request(dict(self.msg, remote='first'))
        self.assertFalse(any(m == 'turn/start' for m, _ in self.w.rpc.calls))
        self.assertTrue(self.w.console.owns('first'))
        self.active = False
        await self.w.console.release('first')
        self.assertFalse(self.w.console.owns('first'))

    async def test_reject_wrong_cwd_thread_and_unavailable_mode(self):
        for options in (dict(cwd=self.other), dict(remote='second'), dict(remote='--help'),
                        dict(permissionMode='full', full=True, readonly=False)):
            with self.assertRaises(base.Error):
                await self.w.request(dict(self.open, **options))
        self.w.starting.add('first')
        with self.assertRaises(base.Error):
            await self.w.request(self.open)
        self.launch.assert_not_awaited()

    async def test_failed_launch_can_retry(self):
        self.launch.side_effect = OSError()
        with self.assertRaises(OSError):
            await self.w.request(self.open)
        self.assertFalse(self.w.console.owns('first'))
        self.launch.side_effect = None
        self.assertFalse((await self.w.request(self.open))['reused'])
        self.w.lost()
        self.assertFalse(self.w.console.owns('first'))

    async def test_turn_starts_after_status_read(self):
        await self.w.request(self.open)
        old = self.w.rpc.call

        async def turns(method, args):
            if method == 'thread/turns/list':
                return dict(data=[dict(id='cli-turn', status='inProgress', items=[])], nextCursor=None)
            return await old(method, args)

        self.w.rpc.call = turns
        latest = await self.w.request(dict(self.open, op='read'))
        self.assertTrue(latest['active'])
        older = await self.w.request(dict(self.open, op='read', cursor='before'))
        self.assertFalse(older['active'])
