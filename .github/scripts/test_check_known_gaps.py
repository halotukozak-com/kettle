import importlib.util
import io
import os
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("check_known_gaps", os.path.join(HERE, "check_known_gaps.py"))
check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check)

URL = "https://github.com/scala/scala3/issues/1"
UPSTREAM = f"// KNOWN-GAP-UPSTREAM: thing is missing; flips when scala/scala3#1 is fixed; {URL}"


class CheckKnownGapsTest(unittest.TestCase):
    def run_check(self, files, stage=True):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        for path, text in files.items():
            full = os.path.join(directory.name, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as handle:
                handle.write(text)
        subprocess.run(["git", "init", "-q"], cwd=directory.name, check=True)
        if stage:
            subprocess.run(["git", "add", "-A"], cwd=directory.name, check=True)
        err = io.StringIO()
        with redirect_stdout(io.StringIO()), redirect_stderr(err):
            code = check.main(directory.name)
        return code, err.getvalue()

    def test_clean_tree_passes(self):
        self.assertEqual(self.run_check({"A.kt": "class A\n"})[0], 0)

    def test_upstream_marker_with_url_passes(self):
        self.assertEqual(self.run_check({"A.kt": f"{UPSTREAM}\n"})[0], 0)

    def test_upstream_marker_without_url_fails(self):
        files = {"A.kt": "// KNOWN-GAP-UPSTREAM: thing; flips when it lands\n"}
        code, err = self.run_check(files)
        self.assertEqual(code, 1)
        self.assertIn("upstream issue URL", err)

    def test_upstream_marker_without_flips_when_fails(self):
        files = {"A.kt": "// KNOWN-GAP-UPSTREAM: thing https://github.com/scala/scala3/issues/1\n"}
        self.assertEqual(self.run_check(files)[0], 1)

    def test_upstream_fixture_key_is_validated(self):
        good = {"f/setup.properties": f"knownGapUpstreamReason=a; flips when b; {URL}\n"}
        self.assertEqual(self.run_check(good)[0], 0)
        bad = {"f/setup.properties": "knownGapUpstreamReason=a; flips when b\n"}
        self.assertEqual(self.run_check(bad)[0], 1)

    def test_untracked_files_are_ignored(self):
        files = {"B.kt": "// KNOWN-GAP-UPSTREAM: bad\n"}
        self.assertEqual(self.run_check(files, stage=False)[0], 0)


if __name__ == "__main__":
    unittest.main()
