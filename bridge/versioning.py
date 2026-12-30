"""Explicit Git operations, always anchored at the selected project root."""
import os
import re
import subprocess
import time
from pathlib import Path
from rpc import Error
from explorer import LOCK, parts, directory, describe, delta, text_at, LIMIT, write_at


def git(cwd,*args,optional=False):
    env={k:v for k,v in os.environ.items() if not k.startswith('GIT_')}
    env.update(GIT_TERMINAL_PROMPT='0',GIT_LITERAL_PATHSPECS='1',GIT_OPTIONAL_LOCKS='0')
    try:
        proc=subprocess.run(['git','-C',cwd,'-c','color.ui=false','-c','core.quotepath=false',*args],
            env=env,capture_output=True,timeout=25,stdin=subprocess.DEVNULL)
    except subprocess.TimeoutExpired:
        raise Error('Git 操作超时，请核对实际状态再继续')
    if proc.returncode and not optional:
        raise Error('Git 操作未完成，请检查分支、冲突、提交身份或远程连接')
    if len(proc.stdout)>4<<20:raise Error('内容过大，请在 Termux 核对')
    return proc.stdout.decode('utf8','replace')


def status(cwd):
    rows=[]
    for entry in git(cwd,'status','--porcelain=v1','-z','--no-renames','-uall').split('\0'):
        if not entry:continue
        path=entry[3:]
        try:
            *parents,name=parts(path)
            with directory(cwd,parents) as fd:
                row=describe(fd,name)
            if row['folder']:continue
            stamp=row['stamp']
        except FileNotFoundError:stamp='missing'
        except (Error,OSError):continue
        rows.append(dict(path=path,code=entry[:2],stamp=stamp))
    return rows


def checkpoint(cwd):
    oid=git(cwd,'stash','create','Pixel Codex').strip() or git(cwd,'rev-parse','HEAD').strip()
    git(cwd,'update-ref','refs/pixel/checkpoints/'+str(time.time_ns()),oid)
    return oid


def run(cwd,d):
    if git(cwd,'rev-parse','--show-toplevel').rstrip('\n')!=cwd:
        raise Error('请打开 Git 仓库的根目录')
    with LOCK:
        return execute(cwd,d)


def execute(cwd,d):
    action=d['action']
    head=git(cwd,'rev-parse','--verify','HEAD',optional=True).strip()
    branch=git(cwd,'branch','--show-current').strip()
    if action=='status':
        history=git(cwd,'log','-25','--pretty=format:%H %s').splitlines() if head else []
        saved=git(cwd,'for-each-ref','--sort=-refname','--count=10','--format=%(objectname) %(subject)','refs/pixel/checkpoints/').splitlines()
        return dict(head=head,branch=branch,rows=status(cwd),history=history,saved=saved,
            branches=git(cwd,'branch','--format=%(refname:short)').splitlines()[:100])
    if head!=d.get('head') or branch!=d.get('branch'):raise Error('分支或提交已变化，请刷新')
    if action=='branch':
        name=d['name']
        if not re.fullmatch(r'[a-zA-Z0-9][a-zA-Z0-9_./-]{0,90}',name):raise Error('无效的分支名')
        git(cwd,'switch','-c',name)
        return {}
    if action=='checkpoint':return dict(id=checkpoint(cwd))
    if action in ('push','pull'):
        if not branch or not head:raise Error('需要已提交的分支')
        if action=='push':
            git(cwd,'push','origin','HEAD:refs/heads/'+branch)
        else:
            if git(cwd,'status','--porcelain'):raise Error('请先提交或保存本地改动')
            checkpoint(cwd)
            git(cwd,'pull','--ff-only','origin',branch)
        return {}
    if action=='commit':
        rows=status(cwd)
        chosen=d['rows']
        msg=d['message'].strip()
        if not chosen or not 0<len(msg)<=500 or any(row not in rows for row in chosen):
            raise Error('请选择未发生变化的文件，填写提交说明')
        if any(r['code'][0] not in (' ','?') and r['code'][1]!=' ' for r in chosen):
            raise Error('含部分暂存或冲突文件，请先在 Termux 核对')
        if head:checkpoint(cwd)
        untracked=[r['path'] for r in chosen if r['code']=='??']
        if untracked:git(cwd,'add','-N','--',*untracked)
        git(cwd,'commit','--only','-m',msg,'--',*(r['path'] for r in chosen))
        return {}
    if action=='diff':
        row=d['row']
        if row not in status(cwd):raise Error('工作区已变化，请刷新')
        path=row['path']
        if row['code']=='??' or not head:
            *parents,name=parts(path)
            with directory(cwd,parents) as fd:
                return dict(diff=delta('',text_at(fd,name,row['stamp'])[0]))
        return dict(diff=git(cwd,'diff','--no-ext-diff','--no-textconv','HEAD','--',path)[:120000])
    oid=d.get('oid','')
    if not re.fullmatch('[0-9a-f]{40}|[0-9a-f]{64}',oid):raise Error('无效的提交编号')
    if action=='details':
        return dict(diff=git(cwd,'show','--no-ext-diff','--no-textconv','--first-parent','--format=short',oid)[:120000])
    if action in ('preview','restore'):
        path=d['path']
        *parents,name=parts(path)
        spec=oid+':'+path
        if int(git(cwd,'cat-file','-s',spec))>LIMIT:raise Error('仅支持小型文本文件')
        previous=git(cwd,'cat-file','blob',spec)
        if '\0' in previous or '\ufffd' in previous:raise Error('仅支持 UTF-8 文本')
        with directory(cwd,parents) as fd:
            stamp=describe(fd,name)['stamp']
            current,mode=text_at(fd,name,stamp)
            if action=='preview':return dict(stamp=stamp,diff=delta(current,previous))
            if d.get('stamp')!=stamp:raise Error('文件已变化，请重看差异')
            git(cwd,'ls-files','--error-unmatch','--',path)
            backup=checkpoint(cwd)
            write_at(fd,name,previous,stamp,mode)
            return dict(id=backup)
    raise Error('Git 操作无效')
