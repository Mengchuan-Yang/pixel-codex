import unittest
from pathlib import Path
import test_workspace as base
import versioning
from rpc import Error


class GitDesk(unittest.TestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.root=Path(self.cwd)
        self.git('init','-b','main')
        self.git('config','user.email','qa@example.invalid')
        self.git('config','user.name','QA')
        (self.root/'文档 a').write_text('初版')
        (self.root/'b').write_text('b')
        self.git('add','.')
        self.git('commit','-m','initial')
        self.head=self.git('rev-parse','HEAD').strip()

    def git(self,*args):
        return versioning.git(self.cwd,*args)

    def op(self,action,**kw):
        return versioning.run(self.cwd,dict(action=action,head=self.head,branch='main',**kw))

    def test_select_restore(self):
        f=self.root/'文档 a'
        f.write_text('改动')
        (self.root/'b').write_text('其他')
        self.git('add','b')
        rows=self.op('status')['rows']
        row=next(r for r in rows if r['path']==f.name)
        self.assertIn('+改动',self.op('diff',row=row)['diff'])
        self.op('commit',rows=[row],message='选择性提交')
        self.assertEqual(self.git('show','HEAD:b'),'b')
        self.assertEqual(self.git('diff','--cached','--name-only').strip(),'b')
        oid=self.head
        self.head=self.git('rev-parse','HEAD').strip()
        result=self.op('preview',path=f.name,oid=oid)
        self.op('restore',path=f.name,oid=oid,stamp=result['stamp'])
        self.assertEqual(f.read_text(),'初版')
        self.assertTrue(self.op('status')['saved'])

    def test_local_remote(self):
        self.git('init','--bare',self.other)
        self.git('remote','add','origin',self.other)
        self.op('push')
        self.op('pull')
        self.op('branch',name='dev/test')
        with self.assertRaises(Error):self.op('push')

    def test_untracked_and_race(self):
        f=self.root/'-x'
        f.write_text('甲')
        rows=self.op('status')['rows']
        f.write_text('很长的其他内容')
        with self.assertRaises(Error):self.op('commit',rows=rows,message='stale')
        self.op('commit',rows=self.op('status')['rows'],message='新增')
        self.assertIn('-x',self.git('ls-files'))
