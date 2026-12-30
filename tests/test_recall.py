import unittest
import os
from unittest.mock import patch
import test_workspace as base
import recall
from rpc import Error


class Recall(unittest.TestCase):
    def setUp(self):
        base.TestWorkspace.setUp(self)
        env=patch.dict(os.environ,CODEX_HOME=self.other)
        env.start()
        self.addCleanup(env.stop)
        root=recall.memory_root()
        self.notes=root/'extensions/ad_hoc/notes'
        self.notes.mkdir(parents=True)
        (self.notes.parent/'instructions.md').write_text('test')
        self.file=root/'memory_summary.md'
        self.file.write_text('## User preferences\n- 偏好甲\n- 偏好乙\n## Topics\n### 测试\n#### 2026-12-30\n- rollout_summaries/x.md — 报告；thread_id=0\n  - 详细内容\n')

    def test_group_edit_forget(self):
        items=recall.request(dict(action='list'))
        self.assertEqual(len(items),3)
        self.assertEqual(items[-1]['group'],'测试')
        self.assertIn('详细内容',recall.request(dict(action='read',id=items[2]['id']))['body'])
        old=self.file.read_bytes()
        for row,action,text in zip(items,['edit','forget'],['新值','']):
            payload=dict(action=action,id=row['id'],text=text,confirmed=True)
            recall.request(payload)
            with self.assertRaises(Error):recall.request(payload)
        self.assertEqual(len(list(self.notes.iterdir())),2)
        self.assertEqual(self.file.read_bytes(),old)
        self.assertEqual(recall.request(dict(action='list'))[0]['pending'],'edit')

    def test_no_unconfirmed_or_stale_change(self):
        row=recall.request(dict(action='list'))[0]
        payload=dict(action='forget',id=row['id'])
        with self.assertRaises(Error):recall.request(payload)
        self.file.write_text('新的记忆')
        with self.assertRaises(Error):recall.request(dict(payload,confirmed=True))
        self.assertFalse(list(self.notes.iterdir()))
