"""Read only selected outputs. Restrict paths before reading and reject symlink traversal."""
import os
import re
import stat
import base64
from pathlib import Path
from rpc import Error

EXT = set('pdf epub png jpg jpeg webp gif mp4 mov webm m4a mp3 wav zip apk txt md docx xlsx csv pptx html json py java js css xml svg'.split())


def output(cwd, name, offset=None):
    f = Path(name).expanduser()
    if not f.is_absolute():
        f = Path(cwd)/f
    if f.suffix.lower()[1:] not in EXT:
        raise Error('此类型暂不提供预览')
    for base in (Path(cwd),Path('/sdcard/Download'),Path('/storage/emulated/0/Download')):
        if f.is_relative_to(base):
            break
    else:
        raise Error('仅支持当前项目或下载目录的文件')
    parts=f.relative_to(base).parts
    if not parts or any(p.startswith('.') for p in parts):
        raise Error('不允许隐藏文件或上级目录')
    fd=os.open(base,os.O_RDONLY|os.O_DIRECTORY)
    try:
        for i,p in enumerate(parts):
            new=os.open(p,os.O_RDONLY|os.O_NOFOLLOW|os.O_NONBLOCK|
                        (os.O_DIRECTORY if i+1<len(parts) else 0),dir_fd=fd)
            os.close(fd)
            fd=new
        s=os.fstat(fd)
        if not stat.S_ISREG(s.st_mode):
            raise Error('不是普通文件')
        row=dict(name=f.name,path=str(f),size=s.st_size,stamp=str(s.st_mtime_ns))
        if offset is not None:
            if type(offset)!=int or not 0<=offset<=s.st_size:
                raise Error('文件位置无效')
            row['data']=base64.b64encode(os.pread(fd,384*1024,offset)).decode()
        return row
    finally:
        os.close(fd)


def groups(text, attachments):
    if not isinstance(attachments,list) or len(attachments)>16:
        raise Error('每次最多 16 个附件或文件组')
    codes=[]
    for f in attachments:
        if not isinstance(f,dict):
            raise Error('附件信息无效，请重新选择')
        if 'px' in f:
            if not isinstance(f['px'],str) or not re.fullmatch(r'PX-[0-9a-f]{16}',f['px']):
                raise Error('本机编号无效')
            codes.append(f['px'])
        elif not all(isinstance(f.get(k),str) for k in ('name','mime','data')):
            raise Error('附件信息不完整，请重新选择')
    if codes:
        text+='\n本机文件组（按需使用 ~/pixel-agent/photo-link/resolve 逐个解析，仅按本轮要求处理）：'+' '.join(codes)
    return text
