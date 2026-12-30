"""Local release channel. Only the offline build command can register a bundle."""
import contextlib
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import time
from rpc import Error

VERSION='3.3.0'
STORE=Path.home()/'.local/share/pixel-codex/versions'


def version(v):
    if not isinstance(v,str) or not re.fullmatch(r'\d{1,3}\.\d{1,3}\.\d{1,3}',v):
        raise Error('版本号无效')
    return tuple(map(int,v.split('.')))


def checksum(folder):
    result={}
    for path in sorted(folder.rglob('*')):
        if path.is_symlink():raise Error('安装包不能包含链接')
        if path.is_file():
            with path.open('rb') as stream:
                result[str(path.relative_to(folder))]=hashlib.file_digest(stream,'sha256').hexdigest()
    return result


def stage(source,v,notes):
    """Only run from the local build environment after APK signature verification."""
    version(v)
    STORE.mkdir(mode=0o700,parents=True,exist_ok=True)
    dest=STORE/v
    with tempfile.TemporaryDirectory(dir=STORE) as tmp:
        bundle=Path(tmp)/'bundle'
        (bundle/'bridge').mkdir(parents=True)
        (bundle/'app/build').mkdir(parents=True)
        for f in ['install','app/build/PixelCodex.apk','bridge/control','bridge/pixel-codex.sh']:
            shutil.copy2(source/f,bundle/f)
        for f in (source/'bridge').glob('*.py'):
            shutil.copy2(f,bundle/'bridge'/f.name)
        data=dict(version=v,notes=notes,files=checksum(bundle))
        (Path(tmp)/'record').write_text(json.dumps(data,ensure_ascii=False))
        if dest.exists():
            if checksum(dest/'bundle')==data['files']:return
            raise Error('此版本已登记，请递增版本号')
        os.rename(tmp,dest)


def verified(v):
    version(v)
    folder=STORE/v
    if folder.resolve()!=folder or not (folder/'record').is_file():
        raise Error('未登记此安装包')
    data=json.loads((folder/'record').read_text())
    if data['version']!=v or checksum(folder/'bundle')!=data['files']:
        raise Error('安装包校验失败')
    return folder/'bundle'


def catalog():
    items=[]
    for file in STORE.glob('*/record'):
        try:
            v=file.parent.name
            version(v)
            items.append(dict(version=v,notes=json.loads(file.read_text())['notes'],
                action='repair' if v==VERSION else 'upgrade' if version(v)>version(VERSION) else 'rollback'))
        except (Error,ValueError,KeyError,OSError):pass
    state=STORE/'result'
    return dict(version=VERSION,items=sorted(items,key=lambda r:version(r['version']),reverse=True),
                result=state.read_text()[:180] if state.is_file() else '')


@contextlib.contextmanager
def exclusive():
    with (STORE/'maintenance.lock').open('a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        yield


def launch(v):
    verified(v)
    with exclusive():
        subprocess.Popen([sys.executable,str(Path(__file__).resolve()),'apply',v],
            stdin=subprocess.DEVNULL,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,start_new_session=True)
    return dict(queued=True)


def apply(v):
    time.sleep(1)
    with exclusive():
        result=STORE/'result'
        target=verified(v)
        current=verified(VERSION)
        base=Path.home()/'.local/lib/pixel-codex'
        probe=[sys.executable,str(base/'health.py'),'--idle']
        if subprocess.run([base/'control','status']).returncode==0 and subprocess.run(probe).returncode:
            result.write_text('任务未结束，更新已取消')
            return
        result.write_text('正在校验并安装 '+v)
        try:
            subprocess.run([target/'install'],cwd=target,timeout=100,check=True)
            result.write_text('已安装并校验 '+v)
        except (OSError,subprocess.SubprocessError):
            result.write_text('安装失败，尝试恢复 '+VERSION)
            fallback=subprocess.run([current/'install'],cwd=current,timeout=100)
            result.write_text('已恢复原版本' if not fallback.returncode else '恢复失败，请在 Termux 检查服务')


if __name__=='__main__':
    os.umask(0o077)
    if sys.argv[1]=='stage':
        stage(Path(sys.argv[2]).resolve(),sys.argv[3],sys.argv[4])
    elif sys.argv[1]=='apply':
        apply(sys.argv[2])
