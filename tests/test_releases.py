import unittest
import tempfile
from pathlib import Path
from unittest.mock import patch
import test_workspace
import releases
from rpc import Error


class Releases(unittest.TestCase):
    def test_registry(self):
        with tempfile.TemporaryDirectory() as temp,patch.object(releases,'STORE',Path(temp)/'store'):
            source=Path(temp)/'build'
            (source/'app/build').mkdir(parents=True)
            (source/'bridge').mkdir()
            for f in ['app/build/PixelCodex.apk','install','bridge/control','bridge/pixel-codex.sh','bridge/server.py']:
                (source/f).write_text(f)
            for v in ('2.0.6',releases.VERSION,f'{releases.version(releases.VERSION)[0]+1}.0.0'):
                releases.stage(source,v,'验收')
                self.assertTrue(releases.verified(v).is_dir())
            self.assertEqual([r['action'] for r in releases.catalog()['items']],['upgrade','repair','rollback'])
            for v in ('../../bad','0.1.2','1.1'):
                with self.assertRaises(Error):releases.verified(v)
            (releases.verified('2.0.6')/'install').write_text('changed')
            with self.assertRaises(Error):releases.launch('2.0.6')
