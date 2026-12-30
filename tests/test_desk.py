import asyncio
import unittest
import zipfile
from pathlib import Path
import test_workspace as base
from rpc import Error
import explorer


class Desk(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        self.root=Path(self.cwd)

    def fs(self, action,path='',**kw):
        return explorer.operate(self.cwd,dict(action=action,path=path,**kw))

    def test_file_cycle(self):
        self.fs('mkdir','资料')
        row=self.fs('create','资料/报告.md')
        row=self.fs('save','资料/报告.md',text='新文档',stamp=row['stamp'])
        self.assertIn('+正文',self.fs('diff','资料/报告.md',text='正文',stamp=row['stamp'])['diff'])
        self.fs('copy','资料/报告.md',target='副本',stamp=row['stamp'])
        with self.assertRaises(Error):
            self.fs('move','资料/报告.md',target='副本',stamp=row['stamp'])
        self.fs('move','资料/报告.md',target='文档',stamp=row['stamp'])
        self.assertEqual((self.root/'文档').read_text(),'新文档')
        self.assertEqual(len(self.fs('recent')['rows']),2)

    def test_stale(self):
        row=self.fs('create','a')
        (self.root/'a').write_text('外部编辑')
        with self.assertRaises(Error):self.fs('save','a',text='覆盖',stamp=row['stamp'])
        self.assertEqual((self.root/'a').read_text(),'外部编辑')

    def test_paths(self):
        (self.root/'link').symlink_to(self.other)
        for path in ('../文件','link/a','.git/a','/tmp/a','文件//a','.env'):
            with self.assertRaises(Error):self.fs('create',path)
        self.assertFalse(self.fs('list')['rows'])

    async def test_documents(self):
        for ext,name,content in [('docx','word/document.xml','<p><r><t>示例</t></r></p>'),
            ('xlsx','xl/worksheets/sheet1.xml','<row><c>示例</c></row>'),
            ('pptx','ppt/slides/slide1.xml','<p><t>示例</t></p>')]:
            path='样本.'+ext
            with zipfile.ZipFile(self.root/path,'w') as z:z.writestr(name,content)
            self.assertIn('示例',await self.w.request(dict(op='document',cwd=self.cwd,path=path)))

    async def test_patch_journal(self):
        self.w.record_edits(dict(tid='thread',id='turn',cwd=self.cwd),dict(changes=[
            dict(path='src/ok.txt',kind={'type':'add'}),dict(path='../other'),dict(path='/outside')]))
        self.assertFalse(await self.w.request(dict(op='patches',cwd=self.other)))
        rows=await self.w.request(dict(op='patches',cwd=self.cwd))
        self.assertEqual([r['path'] for r in rows],['src/ok.txt'])
