"""Optional, user-initiated import of visible profile fields. No ChatGPT private files."""
import asyncio
import base64
import hashlib
import io
import json
import os
import re
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
from rpc import Error

CHAT = 'com.openai.chatgpt'
CLIENTS = ('local.pixelagent.codex','local.pixelagent.codexqa200')


def identity(result):
    account=result.get('account') or {}
    mail=(account.get('email') or '').strip().casefold()
    if account.get('type')!='chatgpt' or not mail:
        return None
    key=hashlib.sha256((str(result.get('userId') or '')+'\0'+mail).encode()).hexdigest()
    return key,mail


def read(root, result):
    who=identity(result)
    if not who:
        return None
    key,mail=who
    data=dict(key=key,mail=mail[:1]+'•••@'+mail.rpartition('@')[2])
    try:
        cached=json.loads((root/('profile-'+key+'.json')).read_text())
        if cached['key']==key:
            data.update({k:cached[k] for k in ('name','username','avatar','updated')})
    except (OSError,ValueError,KeyError,TypeError):
        pass
    return data


def shell(command):
    return subprocess.check_output(['su','-c',command],stderr=subprocess.DEVNULL,timeout=10)


def focus():
    raw=shell('dumpsys window | grep mCurrentFocus').decode()
    return next((p for p in (CHAT,*CLIENTS) if ' '+p+'/' in raw),None)


def screen():
    raw=shell('umask 077; f=$(mktemp /data/local/tmp/pcprofile.XXXXXX) || exit 1; '
              'trap "unlink $f" EXIT; uiautomator dump "$f" >/dev/null 2>&1 && cat "$f"')
    nodes=[n.attrib for n in ET.fromstring(raw).iter('node') if n.get('package')==CHAT]
    if not nodes or focus()!=CHAT:
        raise Error('请让 ChatGPT 保持在前台')
    return nodes


def find(nodes,*labels):
    matches=[a for a in nodes if (a['text'] or a['content-desc']) in labels]
    if len(matches)!=1:
        raise Error('ChatGPT 页面已变化，已停止读取')
    return matches[0]


def bounds(n):
    l,t,r,b=map(int,re.findall(r'\d+',n['bounds']))
    if l>=r or t>=b:
        raise Error('资料控件不可见')
    return l,t,r,b


def tap(n):
    l,t,r,b=bounds(n)
    shell('dumpsys window | grep mCurrentFocus | grep -Fq " com.openai.chatgpt/" && '
          f'input tap {(l+r)//2} {(t+b)//2} && sleep .7')


def fields(nodes):
    labels=[find(nodes,'Name','姓名','名称','名字'),find(nodes,'Username','用户名','使用者名稱')]
    values=[]
    for label in labels:
        x,y,_,_=bounds(label)
        matches=[]
        for n in nodes:
            if not n['class'].endswith('EditText') or n.get('password')=='true':
                continue
            l,t,r,b=bounds(n)
            if l<=x<=r and t-12<=y<b:
                matches.append(n['text'].strip())
        if len(matches)!=1 or not 0<len(matches[0])<=100:
            raise Error('未识别到完整的个人资料')
        values.append(matches[0])
    return values


def capture(mail):
    from PIL import Image
    shell('am start -W -a android.intent.action.VIEW -d https://chatgpt.com/settings '
          '-p com.openai.chatgpt >/dev/null && sleep .8')
    ns=screen()
    find(ns,'Settings','设置','設定')
    tap(find(ns,'Account','账户','账号','帳戶'))
    ns=screen()
    find(ns,'Email','电子邮件','邮箱','電子郵件')
    if not any(a['text'].strip().casefold()==mail for a in ns):
        raise Error('ChatGPT 和 Codex 的邮箱未匹配，保留原资料')
    tap(find(ns,'Edit profile','编辑个人资料','编辑资料','編輯個人檔案'))
    ns=screen()
    name,username=fields(ns)
    box=bounds(find(ns,'Profile picture','个人头像','头像','個人檔案相片'))
    x,y,r,b=box
    size=r-x
    if size<80 or abs(size-(b-y))>3:
        raise Error('头像区域不完整')
    shot=Image.open(io.BytesIO(shell('dumpsys window | grep mCurrentFocus | grep -Fq " com.openai.chatgpt/" && screencap -p')))
    if r>shot.width or b>shot.height or abs((x+r)-shot.width)>10 or focus()!=CHAT:
        raise Error('画面发生变化，未保存')
    # The circular viewport is inset toward the top left to exclude the camera overlay.
    face=shot.crop((x+round(size*.04),y+round(size*.04),x+round(size*.78),y+round(size*.78)))
    if max(hi-lo for lo,hi in face.convert('RGB').getextrema())<12:
        raise Error('头像未加载')
    out=io.BytesIO()
    face.convert('RGB').save(out,'JPEG',quality=94)
    return dict(name=name,username=username.lstrip('@'),avatar=base64.b64encode(out.getvalue()).decode(),
                updated=int(time.time()))


async def sync(root,rpc,expected):
    async def who():
        return identity(await rpc.call('account/read',{'refreshToken':False}))
    account=await who()
    if not account or expected!=account[0]:
        raise Error('请先核对 Codex 登录账户')
    try:
        client=await asyncio.to_thread(focus)
        if client not in CLIENTS:
            raise Error('请在 Pixel Codex 前台确认同步')
        try:
            result=await asyncio.to_thread(capture,account[1])
            if account!=await who():
                raise Error('账户已切换，未保存')
            result['key']=account[0]
            with tempfile.NamedTemporaryFile(dir=root,mode='w',delete=False) as f:
                json.dump(result,f)
            os.replace(f.name,root/('profile-'+account[0]+'.json'))
            return dict(updated=result['updated'])
        finally:
            if await asyncio.to_thread(focus)==CHAT:
                await asyncio.to_thread(shell,'am start -n '+client+'/.MainActivity >/dev/null')
    except (ImportError,OSError,subprocess.SubprocessError,ET.ParseError,ValueError,KeyError):
        raise Error('未能完成同步，请检查 ChatGPT 登录及本机服务')
