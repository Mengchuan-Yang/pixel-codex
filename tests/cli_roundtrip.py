"""Official local app-server + Codex TUI. No paid model or external model endpoint."""
import os,sys,json,secrets,tempfile,asyncio,threading,re,pty,struct,termios,fcntl
from pathlib import Path
from http.server import BaseHTTPRequestHandler,HTTPServer
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'bridge'))
from workspace import Workspace
from terminal_ui import Terminal
from unittest.mock import patch
import terminal_ui
requests=[]
class Local(BaseHTTPRequestHandler):
    def log_message(self,*args):pass
    def do_POST(self):
        n=int(self.headers.get('content-length',0))
        raw=self.rfile.read(n)
        if self.path!='/v1/responses':
            self.send_error(404);return
        requests.append(raw)
        i=str(len(requests))
        text='answer-px'+i
        if '--checkpoint' in sys.argv:
            body=json.dumps(json.loads(raw),ensure_ascii=False)
            if 'checkpoint-px' in body and '续办断点' not in body:
                import time
                time.sleep(1.2)
            match=re.search(r'【续办断点 [0-9a-f]+】',body)
            if match:text=match.group(0)+'已完成第一步。下一步校验本地文件。'
        item=dict(type='message',id='msg_'+i,role='assistant',status='completed',
            content=[dict(type='output_text',text=text,annotations=[])])
        self.send_response(200)
        self.send_header('Content-Type','text/event-stream')
        self.end_headers()
        def emit(kind,**data):
            data.update(type='response.'+kind)
            self.wfile.write(('event: response.'+kind+'\ndata: '+json.dumps(data)+'\n\n').encode())
        emit('created',response=dict(id='resp_'+i,status='in_progress',output=[]))
        emit('output_item.added',output_index=0,item=dict(item,status='in_progress',content=[]))
        emit('output_text.delta',output_index=0,item_id=item['id'],content_index=0,delta=text)
        emit('output_item.done',output_index=0,item=item)
        emit('completed',response=dict(id='resp_'+i,status='completed',output=[item],usage=dict(input_tokens=100,output_tokens=4,total_tokens=104)))
        self.wfile.flush()

async def run():
    srv=HTTPServer(('127.0.0.1',0),Local)
    threading.Thread(target=srv.serve_forever,daemon=True).start()
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent,ignore_cleanup_errors=True) as tmp:
        root=Path(tmp)
        os.environ.update(CODEX_HOME=tmp,TERM='xterm-256color')
        cwd=str(root/'project');Path(cwd).mkdir()
        (root/'config.toml').write_text(f'''model_provider="pxfixture"
model="gpt-5.4"
approval_policy="never"
sandbox_mode="read-only"
[model_providers.pxfixture]
name="Local test only"
base_url="http://127.0.0.1:{srv.server_port}/v1"
wire_api="responses"
requires_openai_auth=false
[projects."{cwd}"]
trust_level="trusted"
''')
        w=Workspace(root)
        r=w.rpc
        await r.connect()
        async def send(tid,question):
            args=dict(op='send',cwd=cwd,remote=tid,nonce=secrets.token_hex(16),text=question,readonly=True,permissionMode='read')
            ack=await w.request(args)
            for _ in range(200):
                await asyncio.sleep(.05)
                run=w.runs[ack['remote']]
                if run['status']!='inProgress':
                    assert run['status']=='completed',(run['status'],run.get('error'))
                    return ack['remote']
            raise TimeoutError('Chat submit')
        fd=slave=proc=None
        try:
            if '--checkpoint' in sys.argv:
                pending=asyncio.create_task(send(None,'checkpoint-px'))
                for _ in range(120):
                    if any(b'checkpoint-px' in req for req in requests):break
                    await asyncio.sleep(.05)
                assert (await w.checkpoints.power('check'))['active']==1
                state=await w.checkpoints.power('save')
                assert state['waiting']==1 and not state['ready']
                tid=await pending
                assert (await w.checkpoints.power('reserve'))['ready']
                assert w.checkpoints.saved()[0]['remote']==tid
                assert w.checkpoints.saved()[0]['note'].startswith('已完成第一步')
                await w.checkpoints.power('cancel')
                assert await send(tid,'continue-px')==tid and not w.checkpoints.saved()
                print('PASS real app-server steer, persisted checkpoint and resume using local model fixture')
                return
            tid=await send(None,'chat-px1')
            print('chat acknowledged',len(requests),flush=True)
            d=dict(op='termuxOpen',cwd=cwd,remote=tid,permissionMode='read',readonly=True)
            if '--device' in sys.argv:
                assert (await w.request(d))['thread']==tid
                s=w.console.session
                await asyncio.wait_for(s.connected.wait(),8)
                print('Termux started',flush=True)
                await asyncio.sleep(5)
                assert s.alive and (await w.request(d))['reused']
                assert not (await w.request(dict(op='read',cwd=cwd,remote=tid)))['active']
                print('PASS Termux session connected, reused and idle')
                return
            # Stand in for TermuxService only. The helper, socket, Codex TUI,
            # permissions and model requests follow the production path.
            fd,slave=pty.openpty()
            fcntl.ioctl(slave,termios.TIOCSWINSZ,struct.pack('HHHH',28,58,0,0))
            os.set_blocking(fd,False)
            async def start(term,path):
                nonlocal proc
                proc=await asyncio.create_subprocess_exec(sys.executable,'-I','-S','-c',
                    'import fcntl,os,sys,termios;fcntl.ioctl(0,termios.TIOCSCTTY,0);os.execv(sys.executable,[sys.executable,"-I","-S",*sys.argv[1:]])',
                    terminal_ui.__file__,path,stdin=slave,stdout=slave,stderr=slave,start_new_session=True)
            proc=None
            with patch.object(Terminal,'launch',start):
                assert (await w.request(d))['thread']==tid
                s=w.console.session
                await asyncio.wait_for(s.connected.wait(),5)
                assert (await w.request(d))['reused'] and s is w.console.session
            buf=b''
            for _ in range(240):
                await asyncio.sleep(.05)
                try:chunk=os.read(fd,65536)
                except BlockingIOError:
                    if b'chat-px1' in buf:break
                    continue
                buf+=chunk
                for query,reply in [(b'\x1b[6n',b'\x1b[1;1R'),(b'\x1b[c',b'\x1b[?1;2c'),(b'\x1b]11;',b'\x1b]11;rgb:0000/0000/0000\x1b\\')]:
                    if query in chunk:os.write(fd,reply)
            clean=re.sub(r'\x1b\[[0-9;:?<>!]*[ -/]*[@-~]','',buf.decode(errors='replace'))
            assert 'chat-px1' in clean,clean[-370:]
            os.write(fd,b'terminal-px2');await asyncio.sleep(.35);os.write(fd,b'\r')
            for _ in range(100):
                await asyncio.sleep(.12)
                try:os.read(fd,65536)
                except BlockingIOError:pass
                result=await w.request(dict(op='read',cwd=cwd,remote=tid))
                if len(result['messages'])==2 and not result['active'] and result['messages'][-1]['a']:
                    break
            assert [m['q'] for m in result['messages']]==['chat-px1','terminal-px2']
            assert not result['active']
            print('terminal history returned',len(requests),flush=True)
            assert await send(tid,'chat-px3')==tid
            result=await w.request(dict(op='read',cwd=cwd,remote=tid))
            assert [m['q'] for m in result['messages']]==['chat-px1','terminal-px2','chat-px3']
            conversation=[q for q in requests if b'chat-px1' in q]
            assert len(conversation)==3
            assert all(q in conversation[-1] for q in [m['a'].encode() for m in result['messages'][:2]])
            for i,req in enumerate(conversation):
                for needle in [b'chat-px1',b'terminal-px2',b'chat-px3'][:i+1]:
                    assert needle in req,(i,needle)
            assert await asyncio.wait_for(proc.wait(),5)==0
            print('PASS Chat → real CLI → Chat, three turns, same thread and model input history')
        finally:
            w.console.close()
            if proc and proc.returncode is None:
                await asyncio.wait_for(proc.wait(),5)
            if fd is not None:
                os.close(fd)
                os.close(slave)
            if r.proc:r.proc.terminate();await r.reader
            w.db.close()
            srv.shutdown()
            srv.server_close()
if __name__ == '__main__':
    asyncio.run(run())
