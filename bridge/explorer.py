"""Project-relative file operations. Keep directory descriptors open through commit."""
from contextlib import contextmanager
from pathlib import Path
import difflib
import os
import secrets
import stat
import threading
from rpc import Error

LOCK=threading.Lock()
LIMIT=512*1024


def parts(path):
    if not isinstance(path,str) or not path or len(path)>4096:
        raise Error('路径无效')
    names=path.split('/')
    if any(not n or n!=n.strip() or n.startswith('.') or '\\' in n or
           len(n.encode())>255 or any(ord(c)<32 for c in n) for n in names):
        raise Error('仅支持项目内普通路径，不能包含隐藏目录或上级目录')
    return names


@contextmanager
def directory(cwd,names):
    flags=os.O_RDONLY|os.O_DIRECTORY|os.O_NOFOLLOW
    fd=os.open(cwd,flags)
    try:
        for name in names:
            child=os.open(name,flags,dir_fd=fd)
            os.close(fd)
            fd=child
        yield fd
    finally:
        os.close(fd)


def token(info):
    return f'{info.st_ino}:{info.st_size}:{info.st_mtime_ns}:{info.st_ctime_ns}'


def describe(fd,name):
    info=os.stat(name,dir_fd=fd,follow_symlinks=False)
    if not stat.S_ISREG(info.st_mode) and not stat.S_ISDIR(info.st_mode):
        raise Error('已跳过链接或特殊文件')
    return dict(name=name,size=info.st_size,folder=stat.S_ISDIR(info.st_mode),
                changed=info.st_mtime,stamp=token(info))


def text_at(fd,name,stamp):
    with os.fdopen(os.open(name,os.O_RDONLY|os.O_NONBLOCK|os.O_NOFOLLOW,dir_fd=fd),'rb') as f:
        st=os.fstat(f.fileno())
        if not stat.S_ISREG(st.st_mode) or token(st)!=stamp:
            raise Error('文件已修改，请重新打开')
        data=f.read(LIMIT+1)
        if len(data)>LIMIT or b'\0' in data:
            raise Error('仅可编辑 512 KiB 以内的 UTF-8 文本')
        try:
            return data.decode(),stat.S_IMODE(st.st_mode)&0o777
        except UnicodeError:
            raise Error('不支持的文本编码')


def move_new(fd,name,dest,target):
    # Android does not provide os.link. The kernel handles the no-clobber check.
    import ctypes
    libc=ctypes.CDLL(None,use_errno=True)
    if libc.renameat2(fd,os.fsencode(name),dest,os.fsencode(target),1):
        code=ctypes.get_errno()
        raise OSError(code,os.strerror(code))


def write_at(fd,name,content,expected=None,mode=0o600):
    data=content.encode()
    if len(data)>LIMIT or b'\0' in data:
        raise Error('文件过大或内容无效')
    tmp='.pixel-'+secrets.token_hex(12)
    with os.fdopen(os.open(tmp,os.O_CREAT|os.O_EXCL|os.O_WRONLY,mode,dir_fd=fd),'wb') as out:
        try:
            out.write(data)
            out.flush()
            os.fchmod(out.fileno(),mode)
            os.fsync(out.fileno())
            if expected is None:
                move_new(fd,tmp,fd,name)
            else:
                if describe(fd,name)['stamp']!=expected:
                    raise Error('文件已修改，已保留外部变更')
                os.replace(tmp,name,src_dir_fd=fd,dst_dir_fd=fd)
        finally:
            try:os.unlink(tmp,dir_fd=fd)
            except FileNotFoundError:pass


def delta(old,new):
    return '\n'.join(difflib.unified_diff(old.splitlines(),new.splitlines(),
        '修改前','修改后',lineterm=''))[:120000]


def operate(cwd,d):
    try:
        with LOCK:
            return execute(cwd,d)
    except FileExistsError:
        raise Error('目标已存在，不会覆盖')
    except (FileNotFoundError,NotADirectoryError):
        raise Error('目录或文件已移动，请刷新')
    except OSError:
        raise Error('操作失败，请检查权限、文件类型与可用空间')


def execute(cwd,d):
    action,path=d['action'],d.get('path','')
    if action=='manager':
        import subprocess
        names=parts(path) if path else []
        with directory(cwd,names):
            result=subprocess.run(['am','start','-n','bin.mt.plus/.OpenFileActivity','-a','android.intent.action.VIEW',
                '-d',Path(cwd).joinpath(*names).as_uri()+'/','-t','resource/folder'],capture_output=True,timeout=8)
            if result.returncode or b'Error' in result.stderr:
                raise Error('请复制路径后在 MT 中打开')
            return {}
    if action=='instructions':
        with directory(cwd,[]) as fd:
            try:
                row=describe(fd,'AGENTS.md')
            except FileNotFoundError:
                return dict(exists=False)
            text,mode=text_at(fd,'AGENTS.md',row['stamp'])
            return dict(exists=True,text=text,**row)
    if action in ('list','recent'):
        rows=[]
        names=parts(path) if path else []
        pending=[names]
        count=0
        while pending and count<12000:
            names=pending.pop()
            with directory(cwd,names) as fd:
                for name in os.listdir(fd):
                    count+=1
                    try:
                        parts(name)
                        row=describe(fd,name)
                    except (OSError,Error,UnicodeError):
                        continue
                    row['path']='/'.join(names+[name])
                    if action=='recent' and row['folder']:
                        if len(names)<8 and name not in ('node_modules','build','venv','__pycache__'):
                            pending.append(names+[name])
                    else:
                        rows.append(row)
                    if count>=12000:break
        rows.sort(key=(lambda r:-r['changed']) if action=='recent' else
                  (lambda r:(not r['folder'],r['name'].casefold())))
        start=max(0,int(d.get('offset',0)))
        return dict(rows=rows[start:start+100],more=len(rows)>start+100,limited=count>=12000)
    *parent,name=parts(path)
    with directory(cwd,parent) as fd:
        if action=='mkdir':
            os.mkdir(name,0o700,dir_fd=fd)
            return {}
        if action=='create':
            write_at(fd,name,d.get('text',''))
            return describe(fd,name)
        row=describe(fd,name)
        if row['folder']:raise Error('请选择普通文件')
        if action=='stat':return row
        if row['stamp']!=d.get('stamp'):
            raise Error('文件已变化，请重新打开')
        if action in ('copy','move'):
            *parents,target=parts(d['target'])
            with directory(cwd,parents) as dest:
                if action=='move':
                    move_new(fd,name,dest,target)
                else:
                    with os.fdopen(os.open(name,os.O_RDONLY|os.O_NOFOLLOW|os.O_NONBLOCK,dir_fd=fd),'rb') as src:
                        if token(os.fstat(src.fileno()))!=row['stamp']:raise Error('源文件变化')
                        tmp='.copy-'+secrets.token_hex(12)
                        with os.fdopen(os.open(tmp,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600,dir_fd=dest),'wb') as out:
                            try:
                                import shutil
                                shutil.copyfileobj(src,out)
                                out.flush()
                                if token(os.fstat(src.fileno()))!=row['stamp']:raise Error('复制期间源文件变化')
                                move_new(dest,tmp,dest,target)
                            finally:
                                try:os.unlink(tmp,dir_fd=dest)
                                except FileNotFoundError:pass
            return {}
        original,mode=text_at(fd,name,row['stamp'])
        if action=='read':return dict(text=original,**row)
        if action=='diff':return dict(diff=delta(original,d['text']))
        if action=='save':
            write_at(fd,name,d['text'],row['stamp'],mode)
            return describe(fd,name)
    raise Error('无效的文件操作')
