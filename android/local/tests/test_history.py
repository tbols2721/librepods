# SPDX-License-Identifier: GPL-3.0-or-later
import copy
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location('history', Path(__file__).resolve().parent.parent / 'release/history.py')
h = importlib.util.module_from_spec(spec)
spec.loader.exec_module(h)

class HistoryTests(unittest.TestCase):
    def test_exact_generated_views(self):
        doc = h.load()
        h.check(h.ROOT, doc)
        for item in doc['current']:
            self.assertIn(item, h.outputs(doc)[h.JAVA])
        self.assertEqual(doc['released'][0]['build'], 1009)

    def test_release_build_and_source(self):
        doc = h.load()
        sha = 'a' * 40
        text = h.release_notes(doc, '1023', sha)
        self.assertIn('Version 1.0.1023 (build 1023)', text)
        self.assertIn(h.bullets(doc['current']), text)
        self.assertIn(doc['limit'], text)
        self.assertIn('https://github.com/tbols2721/librepods/tree/' + sha, text)
        for code in ('1009', '0', '01023', '1023.0', '2000000001', '-1', '1023\n'):
            with self.subTest(code=code), self.assertRaises(ValueError):
                h.release_notes(doc, code, sha)
        for bad_sha in ('A' * 40, 'a' * 39, 'a' * 40 + '\n', '../' + 'a' * 37):
            with self.subTest(sha=bad_sha), self.assertRaises(ValueError):
                h.release_notes(doc, '1023', bad_sha)

    def test_plain_text_in_all_fields(self):
        for text in ('Read [here](https://example.test)', 'Read ![image](file)', 'Read **bold**',
                     'Open HTTPS://EXAMPLE.TEST', 'Visit www.example.test', 'Visit example.test',
                     'Hello @name', 'Read text\u202e', 'Read text\x7f', 'Read text\x1b',
                     'Read text\nnext', '1. list', '# title', 'Read text ', 'a' * 501):
            for place in ('current', 'released', 'limit'):
                with self.subTest(text=text, field=place), self.assertRaises(ValueError):
                    d = copy.deepcopy(h.load())
                    if place == 'current':
                        d['current'][0] = text
                    elif place == 'released':
                        d['released'][0]['changes'][0] = text
                    else:
                        d['limit'] = text
                    h.validate(d)
        h.line("Use Android's public API. This is local only (no account).")

    def test_type_duplicates_order_and_shape(self):
        for mutate in (
            lambda d: d.update(extra=True),
            lambda d: d.update(current=[]),
            lambda d: d['released'][0].update(build=True),
            lambda d: d['released'][0].update(build=1009.0),
            lambda d: d['released'].append(copy.deepcopy(d['released'][0])),
            lambda d: d['released'][0].update(build=1000),
            lambda d: d['released'][0].update(build=2_000_000_001),
            lambda d: d.update(released=[])):
            with self.subTest(mutation=mutate), self.assertRaises(ValueError):
                doc = h.load()
                mutate(doc)
                h.validate(doc)
        with self.assertRaises(ValueError):
            json.loads('{"current":1,"current":2}', object_pairs_hook=h.unique)

    def test_generated_drift(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            doc = h.load()
            for path in h.outputs(doc):
                (root / path).parent.mkdir(parents=True, exist_ok=True)
            h.check(root, doc, True)
            h.check(root, doc)
            (root / h.JAVA).write_text('stale')
            with self.assertRaises(ValueError):
                h.check(root, doc)

class PublisherTests(unittest.TestCase):
    """Execute only the exact publisher's run block with synthetic gh and files."""
    def probe(self, fault=None):
        import hashlib
        import os
        import subprocess
        workflow = (h.ROOT.parent.parent / '.github/workflows/ci-android.yml').read_text()
        branch = workflow.split('      - name: Publish exact checked APK and checksum without overwriting a release\n', 1)[1]
        block = branch.split('        run: |\n', 1)[1]
        lines = block.splitlines()
        self.assertTrue(all(not line or line.startswith('          ') for line in lines))
        script = '\n'.join(line[10:] for line in lines)
        sha = 'a' * 40
        code = '1023'
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            signed = root / 'signed'
            checked = root / 'buds-checked-notes'
            binary = root / 'bin'
            for p in (signed, checked, binary):
                p.mkdir()
            notes = h.release_notes(h.load(), code, sha)
            notes_hash = hashlib.sha256(notes.encode()).hexdigest()
            notes_path = checked / 'release-notes.txt'
            notes_path.write_text(notes)
            if fault == 'hash':
                notes_path.write_text(notes + 'Changed body\n')
            if fault == 'symlink':
                (root / 'other-notes.txt').write_text(notes)
                notes_path.unlink()
                notes_path.symlink_to(root / 'other-notes.txt')
            if fault == 'version':
                notes = notes.replace('Version 1.0.1023 (build 1023)', 'Version 1.0.1024 (build 1024)')
                notes_path.write_text(notes)
                notes_hash = hashlib.sha256(notes.encode()).hexdigest()
            marker = {'source': sha, 'package': 'io.github.tbols2721.budslocal', 'versionCode': 1023}
            (checked / 'source.json').write_text(json.dumps(marker | ({'source': 'b' * 40} if fault == 'source' else {})))
            apk = b'inert synthetic artifact'
            (signed / 'BudsLocal.apk').write_bytes(apk)
            apk_hash = hashlib.sha256(apk).hexdigest()
            (signed / 'BudsLocal.apk.sha256').write_text(apk_hash + '  BudsLocal.apk\n')
            (signed / 'release-metadata.json').write_text(json.dumps(marker | {'apkSha256': apk_hash}))
            fake = binary / 'gh'
            fake.write_text("""#!/usr/bin/env python3
import hashlib,json,os,pathlib,sys
root=pathlib.Path(os.environ['FIXTURE'])
args=sys.argv[1:]
fault=os.environ['FAULT']
release_path='repos/tbols2721/librepods/releases/12345'
with (root/'calls').open('a') as f: f.write(json.dumps(args)+'\\n')
if args[:2]==['api','--paginate']:
 print('android-v1.0.1030' if fault=='newer' else 'android-v1.0.1009')
elif args[:3]==['api','--method','POST']:
 assert 'ref=refs/tags/android-v1.0.1023' in args
 assert 'sha='+'a'*40 in args
 (root/'tag').write_text('a'*40)
elif args[:3]==['api','--method','PATCH']:
 assert args[3]==release_path and 'draft=false' in args
 assert (root/'draft').read_text()=='true'
 (root/'draft').write_text('false')
elif args==['api',release_path]:
 assets=[]
 for name in ('BudsLocal.apk','BudsLocal.apk.sha256','release-metadata.json'):
  data=(root/'signed'/name).read_bytes()
  assets.append({'name':name,'size':len(data),'digest':'sha256:'+hashlib.sha256(data).hexdigest(),'state':'uploaded'})
 if fault=='digest' or (fault=='post-digest' and (root/'draft').read_text()=='false'):assets[0]['digest']='sha256:'+'0'*64
 if fault=='name':assets[0]['name']='other.apk'
 if fault=='size':assets[0]['size']+=1
 if fault=='state':assets[0]['state']='starter'
 if fault=='duplicate':assets.append(assets[0].copy())
 print(json.dumps({'id':54321 if fault=='id' else 12345,'tag_name':'android-v1.0.1023','draft':(root/'draft').read_text()=='true','prerelease':False,'body':(root/'body').read_text(),'assets':assets}))
elif args[0]=='api':
 print((root/'tag').read_text())
elif args[:2]==['release','view']:
 if not (root/'body').exists(): sys.exit(1)
 if '--json' not in args: sys.exit(0)
 assert args[args.index('--json')+1]=='apiUrl'
 print('https://api.github.com/'+release_path)
elif args[:2]==['release','create']:
 assert '--draft' in args and '--verify-tag' in args and '--notes' not in args
 path=pathlib.Path(args[args.index('--notes-file')+1])
 body=path.read_text()
 if fault=='body':body='mismatched'
 if fault=='trailing':body+='\\n'
 if fault=='missing-lf':body=body.removesuffix('\\n')
 (root/'body').write_text(body)
 (root/'draft').write_text('true')
else: sys.exit(8)
""")
            fake.chmod(0o700)
            env = {'PATH': str(binary) + ':/usr/bin:/bin', 'GITHUB_REPOSITORY': 'tbols2721/librepods',
                   'GH_TOKEN': 'inert-fixture-only', 'GITHUB_SHA': sha, 'VERSION_CODE': code,
                   'NOTES_SHA256': notes_hash, 'RUNNER_TEMP': str(root), 'FIXTURE': str(root), 'FAULT': fault or ''}
            result = subprocess.run(['/bin/bash', '-c', script], cwd=signed, env=env,
                                    capture_output=True, text=True, timeout=10)
            calls = [json.loads(x) for x in (root/'calls').read_text().splitlines()] if (root/'calls').exists() else []
            created = any(c[:2] == ['release','create'] for c in calls)
            published = any(c[:3] == ['api','--method','PATCH'] for c in calls)
            if fault is None:
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertTrue(created and published)
                self.assertEqual((root/'body').read_text(), notes)
            elif fault == 'post-digest':
                self.assertNotEqual(result.returncode, 0)
                self.assertTrue(created and published)  # readback failure is reported, never rewritten
            else:
                self.assertNotEqual(result.returncode, 0)
                self.assertFalse(published)
                self.assertEqual(created, fault in ('body','trailing','missing-lf','digest','name','size','state','duplicate','id'))
                self.assertEqual((root/'tag').exists(), created)

    def test_checked_exact_publish(self):
        self.probe()

    def test_rejects_mismatched_identity_and_unpublished_body(self):
        for fault in ('hash','symlink','version','source','newer','body','trailing','missing-lf','digest','name','size','state','duplicate','id','post-digest'):
            with self.subTest(fault=fault):
                self.probe(fault)

if __name__ == '__main__':
    unittest.main()
