from pathlib import Path
from unittest.mock import AsyncMock
import base64
import json
import test_workspace as base
from files import output
from journal import Journal
from usage import usage, account


class Workbench(base.unittest.IsolatedAsyncioTestCase):
    setUp=base.TestWorkspace.setUp

    async def test_restart_is_unknown_and_no_replay(self):
        await self.w.request(self.msg)
        token=self.msg['nonce']
        self.assertEqual(self.w.monitor(token)['status'],'inProgress')
        Journal(self.w.db)
        self.assertEqual(self.w.monitor(token)['status'],'unknown')
        self.assertEqual(len(await self.w.request(dict(op='tasks',cwd=self.other))),0)

    async def test_monitor_tracks_approval_and_completion(self):
        await self.w.request(self.msg)
        token=self.msg['nonce']
        self.w.notice(dict(id=3,method='item/commandExecution/requestApproval',
                           params=dict(threadId='first',turnId='turn-1',command='pwd')))
        self.assertEqual(self.w.monitor(token)['status'],'approval')
        self.w.notice(dict(method='turn/completed',params=dict(threadId='first',turn=dict(id='turn-1',status='completed'))))
        self.assertEqual(self.w.monitor(token)['status'],'completed')

    async def test_steer_checks_turn_and_replay(self):
        await self.w.request(self.msg)
        self.w.rpc.call=AsyncMock(return_value={'turnId':'turn-1'})
        msg=dict(op='steer',remote='first',turn='turn-1',text='extra',cwd=self.cwd,nonce='b'*32)
        with self.assertRaises(base.Error):
            await self.w.request(dict(msg,turn='bad'))
        await self.w.request(msg)
        self.assertEqual(self.w.rpc.call.call_args.args[1]['expectedTurnId'],'turn-1')
        with self.assertRaises(base.Error):
            await self.w.request(msg)
        self.assertEqual(self.w.rpc.call.await_count,1)

    async def test_queued_guard(self):
        self.w.rpc.call=AsyncMock(side_effect=[
            dict(thread=dict(id='first',cwd=self.cwd,status={'type':'idle'})),
            dict(data=[dict(id='other',status='completed')])])
        with self.assertRaises(base.Error):
            await self.w.request(dict(self.msg,remote='first',after='previous'))
        self.assertEqual(self.w.rpc.call.await_count,2)

    def test_output_and_escape(self):
        root=Path(self.cwd)
        (root/'a.pdf').write_bytes(b'123')
        self.assertEqual(output(self.cwd,'a.pdf',1)['data'],base64.b64encode(b'23').decode())
        (root/'link.pdf').symlink_to(root/'a.pdf')
        for name in ('../a.pdf','.private/info.md','link.pdf','/etc/passwd','a.key'):
            with self.assertRaises((base.Error,OSError)):
                output(self.cwd,name,0)

    def test_download_abbreviations_and_precedence(self):
        from unittest.mock import patch
        import files,tempfile
        with tempfile.TemporaryDirectory() as tmp,patch.object(files,'SHARED',Path(tmp)):
            folder=Path(tmp)/'Download'
            folder.mkdir()
            file=folder/'a.mp4'
            file.write_bytes(b'012345')
            for prefix in ['Download/','Downloads/','/Download/','/sdcard/Download/']:
                self.assertEqual(output(self.cwd,prefix+'a.mp4')['path'],str(file))
            with self.assertRaises(FileNotFoundError):
                output(self.cwd,'./Download/a.mp4')
            with self.assertRaises(base.Error):
                output(self.cwd,'Download/../a.mp4')
            project=Path(self.cwd)/'Download'
            project.mkdir()
            (project/'a.mp4').write_bytes(b'project')
            self.assertEqual(output(self.cwd,'Download/a.mp4')['path'],str(project/'a.mp4'))
            self.assertEqual(output(self.cwd,'/sdcard/Download/a.mp4')['size'],6)
            with self.assertRaises(base.Error):
                output(self.cwd,'/sdcard/Download/a.txt',video=True)

    async def test_video_ranges(self):
        import asyncio,server,struct
        from unittest.mock import patch
        class Out:
            data=b''
            def write(self,chunk):
                self.data+=chunk
            async def drain(self):
                pass
        f=Path(self.cwd)/'中文.mp4'
        f.write_bytes(b'abcdef')
        req=dict(output(self.cwd,f.name),cwd=self.cwd)
        reader=asyncio.StreamReader()
        for pos,n in [(4,2),(0,3),(5,4)]:
            reader.feed_data(struct.pack('>QI',pos,n))
        reader.feed_eof()
        out=Out()
        with patch.object(server,'project',return_value=self.cwd):
            await server.send_video(reader,out,req)
            self.assertEqual(out.data,struct.pack('>Q',6)+b'efabc')
            with self.assertRaises(base.Error):
                await server.send_video(reader,out,dict(req,stamp='changed'))

    @base.unittest.skipUnless(Path('/system/bin/toybox').is_file(),'Android toybox required')
    def test_direct_video_without_staging(self):
        import files,tempfile,subprocess
        from unittest.mock import patch
        # Exercise the same read-only Android script on a test-owned file, without root.
        launch=subprocess.Popen
        def shell(args,**kw):
            self.assertEqual(args[:2],['su','-c'])
            return launch(['/system/bin/sh','-c',args[2]],**kw)
        with tempfile.TemporaryDirectory() as temp:
            shared=Path(temp).resolve()
            name=shared/"test ' 中文.mp4"
            end=5*(1<<30)
            with name.open('wb') as f:
                f.write(b'header')
                f.seek(end)
                f.write(b'\0\nend\n')
            with patch.object(files,'SHARED',shared),patch('files.local_output',side_effect=PermissionError), \
                 patch('files.subprocess.Popen',side_effect=shell), \
                 patch('files.tempfile.TemporaryFile',side_effect=AssertionError('no video copy')):
                handle,size,stamp=files.output(self.cwd,str(name),video=True)
                try:
                    self.assertEqual(size,end+6)
                    self.assertEqual(files.read_video(handle,end,6),b'\0\nend\n')
                    self.assertEqual(files.read_video(handle,0,6),b'header')
                    self.assertEqual(files.read_video(handle,end-1,3),b'\0\0\n')
                    for pos,length in ((-1,1),(end,7),(1,0),(2,1048577)):
                        with self.assertRaises(base.Error):
                            files.read_video(handle,pos,length)
                    name.write_bytes(b'changed')
                    with self.assertRaises(OSError):
                        files.read_video(handle,0,6)
                finally:
                    handle.close()
                self.assertIsNotNone(handle.proc.poll())

    def test_download_scope(self):
        from files import download_path, SHARED
        for path in ('/sdcard/Download','/mnt/sdcard/Download','/storage/self/primary/Download',
                     str(Path.home()/'storage/downloads'),str(Path.home()/'storage/shared/Download')):
            self.assertEqual(download_path(Path(path)/"图 ' 1.jpg"),SHARED/"Download/图 ' 1.jpg")
        for path in ('/sdcard/Android/data/com.demo/a.jpg','/sdcard/.secret/a.mp4',
                     '/sdcard/../outside/out.png','/sdcard/ab\nc.txt','/data/data/demo/a.mp4'):
            with self.assertRaises(base.Error):
                output(self.cwd,path)
        for name in ['a.html','中文 名.md','a.avif','a.flac','a.m4v','b.kt']:
            (Path(self.cwd)/name).write_bytes(b'abc')
            self.assertEqual(output(self.cwd,name,0)['data'],'YWJj')

    def test_download_chunk_snapshot(self):
        from unittest.mock import patch
        import files
        data=b'a'*(384*1024)+b'end'
        def read(path,handle=None):
            if handle:
                handle.write(data)
                handle.flush()
            return len(data),'stable'
        with patch('files.local_output',side_effect=PermissionError),patch('files._shared_read',side_effect=read) as root:
            name='/sdcard/Download/test.mp4'
            self.assertEqual(output(self.cwd,name)['stamp'],'stable')
            self.assertEqual(base64.b64decode(output(self.cwd,name,0)['data']),data[:-3])
            self.assertEqual(base64.b64decode(output(self.cwd,name,len(data)-3)['data']),b'end')
            self.assertIsNone(files._snapshot)
            self.assertEqual(root.call_count,2)
            with self.assertRaises(base.Error):
                output(self.cwd,name,-1)
            with self.assertRaises(PermissionError):
                output(self.cwd,'local.mp4')
            self.assertEqual(root.call_count,2)

    def test_multi(self):
        image=dict(name='a',data='YQ==',mime='image/png')
        px='PX-'+'1'*16
        items=self.w.inputs(dict(text='hi',attachments=[image,dict(px=px),image]),self.cwd)
        self.assertIn(px,items[0]['text'])
        self.assertEqual(len(items),3)
        with self.assertRaises(base.Error):
            self.w.inputs(dict(text='hi',attachments=[dict(px='invalid')]),self.cwd)

    async def test_fulltext_filtered(self):
        self.w.rpc.call=AsyncMock(side_effect=[
            dict(thread=dict(id='first',cwd=self.cwd)),dict(data=[
                dict(id='abc',status='completed',startedAt=100,
                     items=[dict(type='agentMessage',text='报告.PDF'),dict(type='commandExecution',command='secret')])],nextCursor='more')])
        result=await self.w.request(dict(op='find',remote='first',cwd=self.cwd,q='报告',kind='doc',cursor='old'))
        self.assertEqual(result['hits'][0]['turn'],'abc')
        self.assertNotIn('secret',str(result))
        self.assertEqual(result['cursor'],'more')

    async def test_account_subset(self):
        self.w.rpc.call=AsyncMock(side_effect=[dict(accountId='secret',rateLimits=dict(primary=dict(usedPercent=10))),
                                             dict(summary=dict(lifetimeTokens=42))])
        result=await account(self.w.rpc)
        self.assertNotIn('secret',str(result))
        self.assertEqual(result['lifetime'],42)
        self.assertEqual(result['limits'][0]['windows'][0]['usedPercent'],10)

    def test_context(self):
        d=Path.home()/'.codex/sessions';d.mkdir(parents=True)
        f=d/'a-first.jsonl'
        f.write_text(json.dumps(dict(type='event_msg',payload=dict(type='token_count',info=dict(
            model_context_window=300,last_token_usage=dict(total_tokens=100)))))+'\n')
        self.assertEqual(usage(f,'first')['context'],100)
        self.assertEqual(usage(f,'wrong'),{})
        with f.open('a') as dst:
            dst.write('{"type":"compacted","payload":{}}\n')
        self.assertNotIn('context',usage(f,'first'))
