import importlib.util
import io
import os
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location(
    "check_suppress_justification", os.path.join(HERE, "check_suppress_justification.py")
)
check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check)

BUDGET = ".github/suppress-budget.txt"
ALLOW_LIST = ".github/suppress-allowlist.txt"
ARROW = "kettle-compiler-plugin/src/test/resources/arrow/Vendored.kt"


class Repo:
    def __init__(self, files, budget="0"):
        self.dir = tempfile.TemporaryDirectory()
        self.root = self.dir.name
        files = dict(files)
        files.setdefault(BUDGET, budget + "\n")
        for path, text in files.items():
            full = os.path.join(self.root, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as handle:
                handle.write(text)
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        subprocess.run(["git", "add", "-A"], cwd=self.root, check=True)

    def run(self):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = check.main(self.root)
        return code, out.getvalue(), err.getvalue()

    def close(self):
        self.dir.cleanup()


class CheckSuppressJustificationTest(unittest.TestCase):
    def repo(self, files, budget="0"):
        repo = Repo(files, budget)
        self.addCleanup(repo.close)
        return repo

    def test_clean_tree_passes(self):
        code, _, _ = self.repo({"A.kt": "class A\n"}).run()
        self.assertEqual(code, 0)

    def test_same_line_comment_justifies(self):
        files = {"A.kt": '@Suppress("unused") // read reflectively\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_line_above_comment_justifies(self):
        files = {"A.kt": '// read reflectively\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_block_comment_above_justifies(self):
        files = {"A.kt": '/* read reflectively */\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_annotation_stack_between_comment_and_suppress(self):
        files = {"A.kt": '// read reflectively\n@Deprecated("x")\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_file_annotation_with_comment_above_justifies(self):
        files = {"A.kt": '// name is shared by two source sets\n@file:Suppress("ktlint:standard:filename")\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_empty_comment_does_not_justify(self):
        files = {"A.kt": '//\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("A.kt:2", err)

    def test_no_comment_fails(self):
        files = {"A.kt": 'class B\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("A.kt:2", err)

    def test_nowarn_is_checked_too(self):
        files = {"A.scala": '@nowarn("msg=x")\nclass A\n'}
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 1)
        self.assertIn("A.scala:1", err)

    def test_mention_inside_a_comment_is_not_a_suppress(self):
        files = {"A.scala": "// the @nowarn below is intentional\nclass A\n"}
        code, _, err = self.repo(files).run()
        self.assertEqual(code, 0, err)

    def test_feature_showcase_is_excluded(self):
        files = {"examples/feature-showcase/kotlin-lib/A.kt": '@file:Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files).run()
        self.assertEqual(code, 0, err)

    def test_other_examples_are_still_counted(self):
        files = {"examples/arrow-showcase/A.kt": '@file:Suppress("unused")\nclass A\n'}
        self.assertEqual(self.repo(files).run()[0], 1)

    def test_arrow_directory_is_excluded(self):
        files = {ARROW: '@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files).run()
        self.assertEqual(code, 0, err)

    def test_allow_list_entry_passes_unjustified_suppress(self):
        files = {
            "A.kt": '@Suppress("unused")\nclass A\n',
            ALLOW_LIST: "A.kt:unused\tfixture input, not edited\n",
        }
        code, _, err = self.repo(files, budget="1").run()
        self.assertEqual(code, 0, err)

    def test_stale_allow_list_entry_fails(self):
        files = {
            "A.kt": "class A\n",
            ALLOW_LIST: "A.kt:unused\tfixture input, not edited\n",
        }
        code, _, err = self.repo(files).run()
        self.assertEqual(code, 1)
        self.assertIn("A.kt:unused", err)

    def test_budget_over_fails(self):
        files = {"A.kt": '// why\n@Suppress("unused")\nclass A\n'}
        code, _, err = self.repo(files, budget="0").run()
        self.assertEqual(code, 1)
        self.assertIn("budget", err)

    def test_budget_under_fails_with_lowering_hint(self):
        code, _, err = self.repo({"A.kt": "class A\n"}, budget="3").run()
        self.assertEqual(code, 1)
        self.assertIn("lower", err)

    def test_multi_rule_suppress_counts_once_per_rule(self):
        files = {"A.kt": '// why\n@Suppress("unused", "UNCHECKED_CAST")\nclass A\n'}
        self.assertEqual(self.repo(files, budget="2").run()[0], 0)
        self.assertEqual(self.repo(files, budget="1").run()[0], 1)

    def test_missing_budget_file_fails(self):
        repo = self.repo({"A.kt": "class A\n"})
        os.remove(os.path.join(repo.root, BUDGET))
        self.assertEqual(repo.run()[0], 1)


if __name__ == "__main__":
    unittest.main()
