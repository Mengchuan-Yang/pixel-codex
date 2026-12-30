"""Read only selected outputs. Restrict paths before reading and reject symlink traversal."""
import os
import re
import stat
import base64
from pathlib import Path
from rpc import Error

EXT = set('pdf epub png jpg jpeg webp gif mp4 mov webm m4a mp3 wav zip apk txt md docx xlsx csv pptx html json py java js css xml svg'.split())


def output(cwd, name, offset=None, document=False):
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
        if document:
            return office_text(fd)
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


def office_text(fd):
    """Preview OOXML text without extracting files or following links."""
    import zipfile
    import xml.etree.ElementTree as xml
    try:
        if os.fstat(fd).st_size>32<<20:
            raise Error('文档过大')
        with os.fdopen(os.dup(fd),'rb') as stream, zipfile.ZipFile(stream) as archive:
            parts=[n for n in archive.namelist() if re.fullmatch(
                r'word/document.xml|ppt/slides/slide\d+.xml|xl/(sharedStrings|worksheets/sheet\d+).xml',n)]
            if len(parts)>100 or sum(archive.getinfo(n).file_size for n in parts)>6<<20:
                raise Error('文档内容过大')
            strings=[]
            lines=[]
            size=0
            for path in sorted(parts,key=lambda n:int((re.findall(r'\d+',n) or [0])[0])):
                raw=archive.read(path)
                if b'<!' in raw or b'\x00' in raw:
                    raise Error('不支持此文档格式')
                tree=xml.fromstring(raw)
                if path=='xl/sharedStrings.xml':
                    strings=[''.join(item.itertext())[:4096] for item in tree]
                    continue
                if not path.startswith('word/'):
                    lines.append(Path(path).stem)
                for node in tree.iter():
                    tag=node.tag.split('}')[-1]
                    if tag=='row':
                        cells=[]
                        for cell in node:
                            val=''.join(cell.itertext())
                            if cell.get('t')=='s' and val.isdecimal() and int(val)<len(strings):
                                val=strings[int(val)]
                            cells.append(val[:2048])
                            if len(cells)>=128:break
                        line='\t'.join(cells)
                    elif tag=='p':
                        line=''.join(t.text or '' for t in node.iter() if t.tag.split('}')[-1]=='t')
                    else:
                        continue
                    lines.append(line)
                    size+=len(line)+1
                    if size>=50000:return '\n'.join(lines)[:50000]+'…'
            if lines:return '\n'.join(lines)
    except (zipfile.BadZipFile,xml.ParseError,RuntimeError,ValueError):
        pass
    raise Error('无法提取文档文字')
