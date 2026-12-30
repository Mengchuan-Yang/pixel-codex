"""Read only selected outputs. Restrict paths before reading and reject symlink traversal."""
import os
import re
import stat
import shlex
import select
import time
import subprocess
import tempfile
import threading
import base64
from pathlib import Path
from rpc import Error

EXT = set('pdf epub png jpg jpeg webp gif mp4 mov webm m4a mp3 wav zip apk txt md docx xlsx csv pptx html json py java js css xml svg htm log yaml yml ts tsx jsx kt kts sh sql rs go cpp c h rb toml ini jsonl tex opus ogg flac aac m4v avif bmp heic heif'.split())


# Shared storage may be inaccessible to the Termux UID. Only a user-selected
# shared file can take this path. No elevated process ever executes app code.
SHARED=Path('/storage/emulated/0')
_download_lock=threading.Lock()
_snapshot=None


def download_path(path):
    # Normalize standard Termux and Android aliases without resolving arbitrary links.
    for prefix,folder in ((Path.home()/'storage/downloads','Download'),
                          (Path.home()/'storage/shared',''),(SHARED,''),
                          (Path('/sdcard'),''),(Path('/storage/self/primary'),''),
                          (Path('/mnt/sdcard'),'')):
        if path.is_relative_to(prefix):
            files=SHARED/folder/path.relative_to(prefix)
            parts=files.relative_to(SHARED).parts
            if (not parts or parts[0].lower()=='android' or
                    any(s.startswith('.') or re.search(r'[\x00-\x1f\x7f]',s) for s in parts)):
                raise Error('无效的共享文件路径')
            return files


def _shared_open(path):
    # Quote data once, recheck the actual open descriptor, and never follow
    # aliases out of the canonical shared storage tree. Android toybox only.
    if download_path(path)!=path or path.suffix.lower()[1:] not in EXT:
        raise Error('不支持此下载路径')
    return 'f='+shlex.quote(str(path))+'\n'+r'''
set -e
[ -f "$f" ] && [ "$(/system/bin/realpath "$f")" = "$f" ] || exit 1
exec 3<"$f"
fd=/proc/$$/fd/3
[ "$(/system/bin/readlink "$fd")" = "$f" ] && [ -f "$fd" ] || exit 1
stamp=$(/system/bin/stat -Lc '%s|%i|%y' "$fd")
'''


def _shared_read(path,destination=None):
    script=_shared_open(path)
    if destination is None:
        script+='printf "%s" "$stamp"\n'
    else:
        script+=r'''
[ "$(/system/bin/stat -Lc '%s' "$fd")" -le 536870912 ] || exit 1
/system/bin/head -c 536870913 <&3
[ "$(/system/bin/stat -Lc '%s|%i|%y' "$fd")" = "$stamp" ] || exit 1
printf "%s" "$stamp" >&2
'''
    try:
        result=subprocess.run(['su','-c',script],stdin=subprocess.DEVNULL,
            stdout=destination if destination is not None else subprocess.PIPE,
            stderr=subprocess.PIPE,timeout=38,check=True)
        stamp=(result.stderr if destination is not None else result.stdout).decode().splitlines()[-1]
        size=int(stamp.split('|',1)[0])
        if destination is not None and os.fstat(destination.fileno()).st_size!=size:
            raise ValueError()
        return size,stamp
    except (OSError,ValueError,IndexError,subprocess.SubprocessError):
        raise Error('下载文件不可读、已变化或超出预览限制') from None


class SharedVideo:
    """A fixed, read-only descriptor and a numeric request pipe for one video."""
    def __init__(self,path):
        # Reopen the validated descriptor (never the pathname) for each seek.
        # toybox dd uses lseek on a regular file, including offsets beyond 4 GiB.
        script=_shared_open(path)+r'''
printf "%s\n" "$stamp"
while IFS=' ' read -r pos length; do
    case "$pos" in ''|*[!0-9]*) exit 1;; esac
    case "$length" in ''|*[!0-9]*) exit 1;; esac
    [ "$length" -gt 0 ] && [ "$length" -le 1048576 ] || exit 1
    /system/bin/dd if="$fd" iflag=skip_bytes,count_bytes bs=131072 skip="$pos" count="$length" status=none
    [ "$(/system/bin/stat -Lc '%s|%i|%y' "$fd")" = "$stamp" ] || exit 1
    printf '\n'
done
'''
        self.proc=subprocess.Popen(['su','-c',script],stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,bufsize=0)
        try:
            line=self._receive(None)
            self.stamp=line.decode('ascii')
            self.size=int(self.stamp.split('|',1)[0])
        except BaseException:
            self.close()
            raise

    def _receive(self,length):
        deadline=time.monotonic()+12
        data=bytearray()
        while length is None or len(data)<length:
            remaining=deadline-time.monotonic()
            if remaining<=0 or not select.select([self.proc.stdout],[],[],remaining)[0]:
                raise TimeoutError('视频读取超时')
            chunk=self.proc.stdout.read(256 if length is None else length-len(data))
            if not chunk:
                raise OSError('视频已变化或读取中断')
            data.extend(chunk)
            if length is None:
                if len(data)>256:
                    raise OSError('文件信息无效')
                if data.endswith(b'\n'):
                    break
        if data[-1:]!=b'\n':
            raise OSError('视频数据不完整')
        del data[-1:]
        return data

    def read_at(self,pos,length):
        if (type(pos)!=int or type(length)!=int or pos<0 or
                not 0<length<=1048576 or pos+length>self.size):
            raise Error('文件位置无效')
        request=f'{pos} {length}\n'.encode('ascii')
        if self.proc.stdin.write(request)!=len(request):
            raise OSError('视频连接已中断')
        return self._receive(length+1)

    def close(self):
        self.proc.stdin.close()
        self.proc.stdout.close()
        try:
            self.proc.wait(timeout=1)
        except subprocess.TimeoutExpired:
            self.proc.kill()
            self.proc.wait()


def read_video(handle,pos,length):
    if isinstance(handle,SharedVideo):
        return handle.read_at(pos,length)
    return os.pread(handle.fileno(),length,pos)


def _release_download(handle):
    global _snapshot
    with _download_lock:
        if _snapshot and _snapshot[1] is handle:
            handle.close()
            _snapshot=None


def shared_output(path,offset,document):
    global _snapshot
    if offset is None and not document:
        size,stamp=_shared_read(path)
        return dict(name=path.name,path=str(path),size=size,stamp=stamp)
    if not document and (type(offset)!=int or offset<0):
        raise Error('文件位置无效')
    # Reuse only an ongoing sequence of chunk reads, never a new preview.
    with _download_lock:
        if not offset or not _snapshot or _snapshot[0]!=path:
            if _snapshot:
                _snapshot[1].close()
                _snapshot=None
            handle=tempfile.TemporaryFile()
            try:
                size,stamp=_shared_read(path,handle)
            except Exception:
                handle.close()
                raise
            _snapshot=path,handle,size,stamp
            timer=threading.Timer(180,_release_download,args=(handle,))
            timer.daemon=True
            timer.start()
        _,handle,size,stamp=_snapshot
        try:
            if document:
                handle.seek(0)
                return office_text(handle.fileno())
            if offset>size:
                raise Error('文件位置无效')
            data=os.pread(handle.fileno(),384*1024,offset)
            return dict(name=path.name,path=str(path),size=size,stamp=stamp,data=base64.b64encode(data).decode())
        finally:
            if document or offset+384*1024>=size:
                handle.close()
                _snapshot=None


def output(cwd, name, offset=None, document=False, *, video=False):
    # Prefer a real project-relative file. "./Download/" explicitly means project.
    if name.startswith(('Download/', 'Downloads/')):
        try:
            return _output(cwd,name,offset,document,video)
        except FileNotFoundError:
            name=str(SHARED/'Download'/name.split('/',1)[1].lstrip('/'))
    elif name.startswith(('/Download/', '/Downloads/')):
        name=str(SHARED/'Download'/name.split('/',2)[2].lstrip('/'))
    return _output(cwd,name,offset,document,video)


def _output(cwd,name,offset,document,video):
    f = Path(name).expanduser()
    if not f.is_absolute():
        f = Path(cwd)/f
    if video and f.suffix.lower() not in {'.mp4','.mov','.m4v','.webm'}:
        raise Error('不支持此视频格式')
    if f.suffix.lower()[1:] not in EXT:
        raise Error('此类型暂不提供预览')
    # Termux's personal Downloads folder can be used without elevated access.
    home_downloads=Path.home()/'Downloads'
    if f.is_relative_to(home_downloads) and not home_downloads.is_symlink():
        cwd=home_downloads
    shared=download_path(f)
    base=SHARED if shared else Path(cwd)
    if shared:
        f=shared
    if not f.is_relative_to(base):
        raise Error('仅支持当前项目或下载目录的文件')
    parts=f.relative_to(base).parts
    if not parts or any(p.startswith('.') for p in parts):
        raise Error('不允许隐藏文件或上级目录')
    try:
        return local_output(base,parts,f,offset,document,video)
    except PermissionError:
        if not shared:
            raise
        if video:
            handle=SharedVideo(shared)
            return handle,handle.size,handle.stamp
        return shared_output(shared,offset,document)


def local_output(base,parts,f,offset,document,video=False):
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
        if video:
            return os.fdopen(os.dup(fd),'rb'),s.st_size,str(s.st_mtime_ns)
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
