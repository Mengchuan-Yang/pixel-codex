"""Official local app-server + Codex TUI. No paid model or external model endpoint."""
import os,sys,json,secrets,tempfile,asyncio,threading,base64,re
from pathlib import Path
from http.server import BaseHTTPRequestHandler,HTTPServer
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'bridge'))
from workspace import Workspace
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
        try:
            tid=await send(None,'chat-px1')
            print('chat acknowledged',len(requests),flush=True)
            d=dict(cwd=cwd,remote=tid,cols=58,rows=28,permissionMode='read',readonly=True)
            start=await w.request(dict(**d,op='cliOpen'))
            assert start['thread']==tid
            s=w.console.session
            seq=pos=0
            async def write(data):
                nonlocal seq
                await s.input(dict(text=data,sequence=seq));seq+=1
            buf=b''
            for _ in range(60):
                try:out=await asyncio.wait_for(s.poll({'offset':pos}),2)
                except TimeoutError:break
                pos=out['offset'];chunk=base64.b64decode(out['data']);buf+=chunk
                for query,reply in [(b'\x1b[6n','\x1b[1;1R'),(b'\x1b[c','\x1b[?1;2c'),(b'\x1b]11;','\x1b]11;rgb:0000/0000/0000\x1b\\')]:
                    if query in chunk:await write(reply)
                if out['exited']:break
            clean=re.sub(r'\x1b\[[0-9;:?<>!]*[ -/]*[@-~]','',buf.decode(errors='replace'))
            assert 'chat-px1' in clean,clean[-370:]
            await write('terminal-px2');await asyncio.sleep(.35);await write('\r')
            for _ in range(100):
                await asyncio.sleep(.12)
                result=await w.request(dict(op='read',cwd=cwd,remote=tid))
                if len(result['messages'])==2 and not result['active']:break
            assert [m['q'] for m in result['messages']]==['chat-px1','terminal-px2'],(len(requests),len(result['messages']),re.sub(r'\x1b\[[0-9;:?<>!]*[ -/]*[@-~]','',s.output[pos:].decode(errors='replace'))[-340:])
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
            print('PASS Chat → real CLI → Chat, three turns, same thread and model input history')
        finally:
            w.console.close()
            if r.proc:r.proc.terminate();await r.reader
            w.db.close()
            srv.shutdown()
            srv.server_close()
if __name__ == '__main__':
    asyncio.run(run())
