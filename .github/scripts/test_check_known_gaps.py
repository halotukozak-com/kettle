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

GOOD = "// KNOWN-GAP: thing is missing; flips when thing lands"
URL = "https://github.com/scala/scala3/issues/1"
UPSTREAM = f"// KNOWN-GAP-UPSTREAM: thing is missing; flips when scala/scala3#1 is fixed; {URL}"
BUDGET = ".github/known-gaps-budget.txt"
UPSTREAM_BUDGET = ".github/known-gaps-upstream-budget.txt"


class Repo:
    def __init__(self, files, budget="0", upstream_budget="0"):
        self.dir = tempfile.TemporaryDirectory()
        self.root = self.dir.name
        files = dict(files)
        files.setdefault(BUDGET, budget + "\n")
        files.setdefault(UPSTREAM_BUDGET, upstream_budget + "\n")
        for path, text in files.items():
            full = os.path.join(self.root, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as handle:
                handle.write(text)
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        subprocess.run(["git", "add", "-A"], cwd=self.root, check=True)

    def run(self, allow_list=None):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = check.main(self.root, allow_list if allow_list is not None else {})
        return code, out.getvalue(), err.getvalue()

    def close(self):
        self.dir.cleanup()


class CheckKnownGapsTest(unittest.TestCase):
    def repo(self, files, budget="0", upstream_budget="0"):
        repo = Repo(files, budget, upstream_budget)
        self.addCleanup(repo.close)
        return repo

    def test_clean_tree_passes(self):
        code, _, _ = self.repo({"A.kt": "class A\n"}).run()
        self.assertEqual(code, 0)

    def test_disabled_without_marker_fails(self):
        code, _, err = self.repo({"A.kt": '@Disabled("x")\nclass A\n'}).run()
        self.assertEqual(code, 1)
        self.assertIn("A.kt:1", err)

    def test_ignore_without_marker_fails(self):
        code, _, _ = self.repo({"A.kt": "class A {\n    @Ignore\n    fun f() {}\n}\n"}).run()
        self.assertEqual(code, 1)

    def test_marker_above_disabled_passes(self):
        files = {"A.kt": f'{GOOD}\n@Disabled("x")\nclass A\n'}
        code, _, _ = self.repo(files, budget="1").run()
        self.assertEqual(code, 0)

    def test_marker_above_stacked_annotations_passes(self):
        files = {"A.kt": f"class A {{\n    {GOOD}\n    @Test\n    @Disabled\n    fun f() {{}}\n}}\n"}
        code, _, _ = self.repo(files, budget="1").run()
        self.assertEqual(code, 0)

    def test_marker_not_directly_above_fails(self):
        files = {"A.kt": f"{GOOD}\nval x = 1\n@Disabled\nclass A\n"}
        code, _, _ = self.repo(files, budget="1").run()
        self.assertEqual(code, 1)

    def test_malformed_marker_fails(self):
        code, _, err = self.repo({"A.kt": "// KNOWN-GAP: no condition here\n"}, budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("flips when", err)

    def test_fixture_key_counts_and_is_validated(self):
        good = {"f/setup.properties": "knownGapReason=a; flips when b\n"}
        self.assertEqual(self.repo(good, budget="1").run()[0], 0)
        bad = {"f/setup.properties": "knownGapReason=a\n"}
        self.assertEqual(self.repo(bad, budget="1").run()[0], 1)

    def test_zero_budget_with_a_marker_fails(self):
        code, _, err = self.repo({"A.kt": f"{GOOD}\n"}, budget="0").run()
        self.assertEqual(code, 1)
        self.assertIn("budget of 0", err)

    def test_zero_budget_with_a_fixture_key_fails(self):
        files = {"f/setup.properties": "knownGapReason=a; flips when b\n"}
        self.assertEqual(self.repo(files, budget="0").run()[0], 1)

    def test_zero_budget_without_markers_passes(self):
        files = {"A.kt": "class A\n", "f/setup.properties": "expect=success\n"}
        self.assertEqual(self.repo(files, budget="0").run()[0], 0)

    def test_zero_own_work_budget_allows_upstream_markers(self):
        files = {"A.kt": f"{UPSTREAM}\n", "f/setup.properties": f"knownGapUpstreamReason=a; flips when b; {URL}\n"}
        self.assertEqual(self.repo(files, budget="0", upstream_budget="2").run()[0], 0)

    def test_count_above_budget_fails(self):
        files = {"A.kt": f"{GOOD}\n{GOOD}\n"}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("budget", err)

    def test_count_below_budget_fails_until_budget_is_lowered(self):
        code, _, err = self.repo({"A.kt": f"{GOOD}\n"}, budget="3").run()
        self.assertEqual(code, 1)
        self.assertIn("lower", err)

    def test_marker_above_disabled_counts_once(self):
        files = {"A.kt": f"{GOOD}\n@Disabled\nclass A\n"}
        self.assertEqual(self.repo(files, budget="1").run()[0], 0)

    def test_allow_listed_file_is_exempt(self):
        files = {"s/Spike.kt": "@Disabled\nclass S\n"}
        code, _, _ = self.repo(files).run({"s/Spike.kt": "backlog 999.4"})
        self.assertEqual(code, 0)

    def test_stale_allow_list_entry_fails(self):
        code, _, err = self.repo({"A.kt": "class A\n"}).run({"gone/Spike.kt": "backlog 999.4"})
        self.assertEqual(code, 1)
        self.assertIn("gone/Spike.kt", err)

    def test_allow_list_entry_without_disabled_fails(self):
        code, _, err = self.repo({"s/Spike.kt": "class S\n"}).run({"s/Spike.kt": "backlog 999.4"})
        self.assertEqual(code, 1)
        self.assertIn("s/Spike.kt", err)

    def test_untracked_files_are_ignored(self):
        repo = self.repo({"A.kt": "class A\n"})
        with open(os.path.join(repo.root, "B.kt"), "w") as handle:
            handle.write("@Disabled\nclass B\n")
        self.assertEqual(repo.run()[0], 0)

    def test_missing_budget_file_fails(self):
        repo = self.repo({"A.kt": "class A\n"})
        subprocess.run(["git", "rm", "-q", "-f", BUDGET], cwd=repo.root, check=True)
        self.assertEqual(repo.run()[0], 1)

    def test_upstream_marker_with_url_counts_against_its_own_budget(self):
        files = {"A.kt": f"{UPSTREAM}\n@Disabled\nclass A\n"}
        self.assertEqual(self.repo(files, budget="0", upstream_budget="1").run()[0], 0)

    def test_upstream_marker_is_not_counted_as_own_work(self):
        code, _, err = self.repo({"A.kt": f"{UPSTREAM}\n"}, budget="1", upstream_budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("lower", err)

    def test_upstream_marker_without_url_fails(self):
        files = {"A.kt": "// KNOWN-GAP-UPSTREAM: thing; flips when it lands\n"}
        code, _, err = self.repo(files, upstream_budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("upstream issue URL", err)

    def test_upstream_marker_without_flips_when_fails(self):
        files = {"A.kt": "// KNOWN-GAP-UPSTREAM: thing https://github.com/scala/scala3/issues/1\n"}
        self.assertEqual(self.repo(files, upstream_budget="1").run()[0], 1)

    def test_upstream_count_above_budget_fails(self):
        files = {"A.kt": f"{UPSTREAM}\n{UPSTREAM}\n"}
        code, _, err = self.repo(files, upstream_budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("upstream", err)

    def test_upstream_count_below_budget_fails_until_budget_is_lowered(self):
        code, _, err = self.repo({"A.kt": f"{UPSTREAM}\n"}, upstream_budget="2").run()
        self.assertEqual(code, 1)
        self.assertIn("lower", err)

    def test_upstream_fixture_key_counts_and_is_validated(self):
        url = "https://github.com/scala/scala3/issues/1"
        good = {"f/setup.properties": f"knownGapUpstreamReason=a; flips when b; {url}\n"}
        self.assertEqual(self.repo(good, upstream_budget="1").run()[0], 0)
        bad = {"f/setup.properties": "knownGapUpstreamReason=a; flips when b\n"}
        self.assertEqual(self.repo(bad, upstream_budget="1").run()[0], 1)

    def test_missing_upstream_budget_file_fails(self):
        repo = self.repo({"A.kt": "class A\n"})
        subprocess.run(["git", "rm", "-q", "-f", UPSTREAM_BUDGET], cwd=repo.root, check=True)
        self.assertEqual(repo.run()[0], 1)


if __name__ == "__main__":
    unittest.main()
