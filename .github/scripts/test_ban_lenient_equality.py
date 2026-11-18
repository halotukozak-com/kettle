import importlib.util
import io
import os
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("ban_lenient_equality", os.path.join(HERE, "ban_lenient_equality.py"))
ban = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ban)

ALLOW_LIST = ".github/lenient-equality-allowlist.txt"
STRICT = "import io.kotest.matchers.equals.shouldEqual\n\nclass ATest\n"


class Repo:
    def __init__(self, files):
        self.dir = tempfile.TemporaryDirectory()
        self.root = self.dir.name
        for path, text in files.items():
            full = os.path.join(self.root, path)
            os.makedirs(os.path.dirname(full) or self.root, exist_ok=True)
            with open(full, "w") as handle:
                handle.write(text)
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        subprocess.run(["git", "add", "-A"], cwd=self.root, check=True)

    def run(self):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = ban.main(self.root)
        return code, err.getvalue()

    def close(self):
        self.dir.cleanup()


class BanLenientEqualityTest(unittest.TestCase):
    def repo(self, files):
        repo = Repo(files)
        self.addCleanup(repo.close)
        return repo

    def test_strict_import_passes(self):
        self.assertEqual(self.repo({"ATest.kt": STRICT}).run()[0], 0)

    def test_should_be_import_fails_and_names_the_file(self):
        code, err = self.repo({"ATest.kt": "import io.kotest.matchers.shouldBe\n"}).run()
        self.assertEqual(code, 1)
        self.assertIn("ATest.kt:1", err)
        self.assertIn("shouldEqual", err)

    def test_should_not_be_import_fails(self):
        code, err = self.repo({"ATest.kt": "import io.kotest.matchers.shouldNotBe\n"}).run()
        self.assertEqual(code, 1)
        self.assertIn("shouldNotEqual", err)

    def test_star_import_of_the_matchers_package_fails(self):
        self.assertEqual(self.repo({"ATest.kt": "import io.kotest.matchers.*\n"}).run()[0], 1)

    def test_aliased_import_fails(self):
        files = {"ATest.kt": "import io.kotest.matchers.shouldBe as isEqualTo\n"}
        self.assertEqual(self.repo(files).run()[0], 1)

    def test_related_matchers_are_not_banned(self):
        text = (
            "import io.kotest.matchers.booleans.shouldBeTrue\n"
            "import io.kotest.matchers.nulls.shouldBeNull\n"
            "import io.kotest.matchers.types.shouldBeInstanceOf\n"
            "import io.kotest.matchers.collections.shouldBeEmpty\n"
            "import io.kotest.matchers.shouldNotBeInstanceOf\n"
        )
        self.assertEqual(self.repo({"ATest.kt": text}).run()[0], 0)

    def test_indented_import_inside_a_raw_string_is_ignored(self):
        text = 'val src = """\n    import io.kotest.matchers.*\n"""\n'
        self.assertEqual(self.repo({"ATest.kt": text}).run()[0], 0)

    def test_commented_import_is_ignored(self):
        self.assertEqual(self.repo({"ATest.kt": "// import io.kotest.matchers.shouldBe\n"}).run()[0], 0)

    def test_non_kotlin_files_are_ignored(self):
        self.assertEqual(self.repo({"notes.md": "import io.kotest.matchers.shouldBe\n"}).run()[0], 0)

    def test_every_offending_file_is_reported(self):
        files = {
            "A.kt": "import io.kotest.matchers.shouldBe\n",
            "dir/B.kt": "import io.kotest.matchers.shouldNotBe\n",
        }
        code, err = self.repo(files).run()
        self.assertEqual(code, 1)
        self.assertIn("A.kt:1", err)
        self.assertIn("dir/B.kt:1", err)

    def test_allow_listed_file_passes(self):
        files = {
            "A.kt": "import io.kotest.matchers.shouldBe\n",
            ALLOW_LIST: "# why\nA.kt\tneeds a Matcher on the right-hand side\n",
        }
        self.assertEqual(self.repo(files).run()[0], 0)

    def test_stale_allow_list_entry_fails(self):
        files = {"A.kt": STRICT, ALLOW_LIST: "A.kt\tno longer needed\n"}
        code, err = self.repo(files).run()
        self.assertEqual(code, 1)
        self.assertIn("matches no", err)

    def test_allow_list_entry_without_a_reason_fails(self):
        files = {"A.kt": "import io.kotest.matchers.shouldBe\n", ALLOW_LIST: "A.kt\n"}
        self.assertEqual(self.repo(files).run()[0], 1)

    def test_missing_allow_list_means_no_exceptions(self):
        self.assertEqual(self.repo({"A.kt": STRICT}).run()[0], 0)


if __name__ == "__main__":
    unittest.main()
