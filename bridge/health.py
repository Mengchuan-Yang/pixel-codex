"""Probe the paired service without loading Codex or retrieving conversations."""
from pathlib import Path
import json
import socket
import ssl
import sys

root = Path.home()/'.local/share/pixel-codex'
ctx = ssl.create_default_context(cafile=str(root/'server.pem'))
with socket.create_connection(('127.0.0.1', 38561), timeout=5) as tcp:
    with ctx.wrap_socket(tcp,server_hostname='127.0.0.1') as s:
        s.sendall((root/'pair.key').read_bytes()+b'{"op":"health"}\n')
        value = json.loads(s.makefile('rb').readline())
        if not value.get('ok'):
            raise SystemExit('Service not ready')
        if value['data']['active']:
            print('Pixel Codex busy')
            if '--idle' in sys.argv:
                raise SystemExit('Wait for tasks to finish before updating')
        else:
            print('Pixel Codex ready')
