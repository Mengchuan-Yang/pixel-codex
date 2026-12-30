"""Loopback only, one authenticated operation per TLS connection."""
import asyncio
import contextlib
import fcntl
import hmac
import json
import os
from pathlib import Path
import signal
import ssl
from rpc import Error
from workspace import Workspace

ROOT = Path.home() / '.local/share/pixel-codex'
PORT = 38561


async def handle(reader, writer, key, workspace):
    try:
        # Authenticate before allocating a body for an attachment.
        auth = await asyncio.wait_for(reader.readexactly(65), 4)
        if not hmac.compare_digest(auth, key):
            return
        raw = await asyncio.wait_for(reader.readline(), 12)
        try:
            query = json.loads(raw)
            value = await workspace.request(query)
            result = dict(ok=True, data=value)
        except Error as exc:
            result = dict(ok=False, error=str(exc))
        except TimeoutError:
            result = dict(ok=False, uncertain=True, error='请求超时，请核对历史记录')
        except (BrokenPipeError, ConnectionError):
            result = dict(ok=False, uncertain=True, error='Codex 连接中断，请核对历史记录')
        except (ValueError, KeyError, TypeError, OSError) as exc:
            result = dict(ok=False, error='请求失败 · ' + type(exc).__name__)
        writer.write(json.dumps(result, ensure_ascii=False).encode() + b'\n')
        await asyncio.wait_for(writer.drain(), 10)
    except (TimeoutError, ConnectionError, ValueError, asyncio.IncompleteReadError, ssl.SSLError):
        pass
    finally:
        writer.close()
        with contextlib.suppress(Exception):
            await asyncio.wait_for(writer.wait_closed(), 2)


async def main():
    os.umask(0o077)
    lock = (ROOT / 'service.pid').open('a+')
    try:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        return
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    ctx.load_cert_chain(ROOT / 'server.pem', ROOT / 'server.key')
    key = (ROOT / 'pair.key').read_bytes()
    if len(key) != 65 or not key.endswith(b'\n'):
        raise ValueError('invalid pairing')
    workspace = Workspace(ROOT)
    server = await asyncio.start_server(lambda r, w: handle(r, w, key, workspace),
        '127.0.0.1', PORT, ssl=ctx, ssl_handshake_timeout=5, limit=14 << 20)
    lock.seek(0)
    lock.truncate()
    lock.write(str(os.getpid())+'\n')
    lock.flush()
    stop = asyncio.Event()
    loop = asyncio.get_running_loop()
    for sig in (signal.SIGTERM, signal.SIGINT):
        loop.add_signal_handler(sig, stop.set)
    timer=asyncio.create_task(workspace.schedules.loop())
    async with server:
        await stop.wait()
    timer.cancel()
    if workspace.rpc.proc:
        workspace.rpc.proc.stdin.close()
        try:
            await asyncio.wait_for(workspace.rpc.proc.wait(), 4)
        except TimeoutError:
            workspace.rpc.proc.terminate()


if __name__ == '__main__':
    asyncio.run(main())
