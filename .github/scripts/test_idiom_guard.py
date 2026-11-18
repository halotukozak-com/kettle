import importlib.util
import os
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
GUARD = os.path.join(HERE, "idiom_guard.py")


def load_guard():
    spec = importlib.util.spec_from_file_location("idiom_guard", GUARD)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class GuardCase(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = self.tmp.name
        self.write("settings.gradle.kts", 'include(\n    "kettle-a",\n)\n')

    def write(self, relative, content):
        path = os.path.join(self.root, relative)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as handle:
            handle.write(content)

    def kotlin(self, body, name="Foo.kt"):
        self.write(f"kettle-a/src/main/kotlin/{name}", body)

    def run_guard(self, allowlist=""):
        allow = os.path.join(self.root, "allowlist.txt")
        with open(allow, "w", encoding="utf-8") as handle:
            handle.write(allowlist)
        return subprocess.run(
            [sys.executable, "-I", GUARD, "--root", self.root, "--allowlist", allow],
            capture_output=True,
            text=True,
        )


class GuardTest(GuardCase):
    def test_clean_tree_passes(self):
        self.kotlin("val a = 1\n")
        self.assertEqual(self.run_guard().returncode, 0)

    def test_new_bang_bang_fails(self):
        self.kotlin("val a = b!!\n")
        result = self.run_guard()
        self.assertEqual(result.returncode, 1)
        self.assertIn("bang_bang", result.stderr)
        self.assertIn("Foo.kt", result.stderr)

    def test_allowlisted_bang_bang_passes(self):
        self.kotlin("val a = b!!\n")
        self.assertEqual(self.run_guard("kettle-a:Foo.kt:bang_bang:1\n").returncode, 0)

    def test_comment_and_string_mentions_do_not_count(self):
        self.kotlin('// x!!\nval s = "y!!"\n/* z!! */\n')
        self.assertEqual(self.run_guard().returncode, 0)

    def test_count_above_allowlist_fails(self):
        self.kotlin("val a = b!!\nval c = d!!\n")
        self.assertEqual(self.run_guard("kettle-a:Foo.kt:bang_bang:1\n").returncode, 1)

    def test_count_below_allowlist_passes(self):
        self.kotlin("val a = 1\n")
        self.assertEqual(self.run_guard("kettle-a:Foo.kt:bang_bang:3\n").returncode, 0)

    def test_else_error_fails(self):
        self.kotlin("fun f(x: Int) = when (x) {\n    1 -> 2\n    else -> error(\"no\")\n}\n")
        result = self.run_guard()
        self.assertEqual(result.returncode, 1)
        self.assertIn("else_error", result.stderr)

    def test_else_throw_fails(self):
        self.kotlin("fun f(x: Int) = when (x) {\n    1 -> 2\n    else -> throw X()\n}\n")
        self.assertEqual(self.run_guard().returncode, 1)

    def test_raw_internal_name_parameter_fails(self):
        self.kotlin("fun f(internalName: String) = 1\n")
        result = self.run_guard()
        self.assertEqual(result.returncode, 1)
        self.assertIn("string_internal_name_param", result.stderr)

    def test_raw_descriptor_parameter_fails(self):
        self.kotlin("fun f(owner: Int, descriptor: String) = 1\n")
        self.assertEqual(self.run_guard().returncode, 1)

    def test_typed_internal_name_parameter_passes(self):
        self.kotlin("fun f(internalName: InternalName, descriptor: String?) = 1\n")
        self.assertEqual(self.run_guard().returncode, 0)

    def test_unknown_lens_in_allowlist_is_a_usage_error(self):
        self.kotlin("val a = 1\n")
        result = self.run_guard("kettle-a:Foo.kt:no_such_lens:1\n")
        self.assertEqual(result.returncode, 2)
        self.assertIn("no_such_lens", result.stderr)

    def test_malformed_allowlist_line_is_a_usage_error(self):
        self.kotlin("val a = 1\n")
        self.assertEqual(self.run_guard("not a valid line\n").returncode, 2)

    def test_allowlist_comments_and_blank_lines_are_ignored(self):
        self.kotlin("val a = b!!\n")
        self.assertEqual(self.run_guard("# note\n\nkettle-a:Foo.kt:bang_bang:1\n").returncode, 0)

    def test_file_in_nested_directory_is_keyed_by_path_below_module(self):
        self.kotlin("val a = b!!\n", name="pkg/Foo.kt")
        self.assertEqual(self.run_guard("kettle-a:pkg/Foo.kt:bang_bang:1\n").returncode, 0)

    def test_generate_prints_current_counts(self):
        self.kotlin("val a = b!!\n")
        result = subprocess.run(
            [sys.executable, "-I", GUARD, "--root", self.root, "--generate"],
            capture_output=True,
            text=True,
        )
        self.assertEqual(result.returncode, 0)
        self.assertIn("kettle-a:Foo.kt:bang_bang:1", result.stdout)

    def test_lens_names_are_exposed(self):
        self.assertEqual(
            set(load_guard().GUARD_LENSES),
            {"bang_bang", "else_error", "string_internal_name_param"},
        )


if __name__ == "__main__":
    unittest.main()
