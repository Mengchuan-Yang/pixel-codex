from pathlib import Path
import os
import sys
import tempfile
from unittest.mock import patch
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'bridge'))
from suggestions import topics


class MemoryTopics(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        home = Path(tmp.name).resolve()
        patcher = patch.dict(os.environ, HOME=str(home))
        patcher.start()
        self.addCleanup(patcher.stop)
        self.repo = str(home/'sample')
        self.index = home/'.codex/memories_v2/memory_summary.md'
        self.index.parent.mkdir(parents=True)

    def test_exact_project_only(self):
        self.index.write_text("""## General Tips
- 未验证
### sample / 文件导出
#### 2026-12-20
- 未验证，备份中包含私人文字
### sample2 / 不应显示
- 归档
### Older Memory Topics
#### sample / 兼容问题
- 界面
#### sample / 密码 123456
- 略
""")
        self.assertEqual(topics(self.repo),[
            dict(title='文件导出', cues=['files','recovery','verify']),
            dict(title='兼容问题', cues=['app'])])
        self.assertEqual(topics(str(Path.home()/'other/sample')), [])
        self.assertNotIn('私人文字',str(topics(self.repo)))

    def test_missing_and_renamed_project(self):
        self.assertEqual(topics(self.repo),[])
        self.index.write_text("### ~/sample / 格式转换\n- 图片\n")
        self.assertEqual(topics(self.repo),[dict(title='格式转换',cues=['media'])])
        self.index.write_text("### sample / 最新记录\n- 已确认")
        self.assertEqual(topics(self.repo),[dict(title='最新记录',cues=[])])
