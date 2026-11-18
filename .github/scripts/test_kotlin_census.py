import importlib.util
import json
import os
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("kotlin_census", os.path.join(HERE, "kotlin_census.py"))
kotlin_census = importlib.util.module_from_spec(spec)
spec.loader.exec_module(kotlin_census)


def count(source, lens):
    return kotlin_census.count_lenses(source)[lens]


class StripTest(unittest.TestCase):
    def test_line_comment_is_blanked(self):
        self.assertEqual(count("// x!!\nval a = 1", "bang_bang"), 0)

    def test_block_and_kdoc_are_blanked(self):
        self.assertEqual(count("/** see x!! here */\n/* y!! */\nval a = 1", "bang_bang"), 0)

    def test_nested_block_comment_is_blanked(self):
        self.assertEqual(count("/* a /* b */ x!! */ val a = 1", "bang_bang"), 0)

    def test_string_literal_is_blanked(self):
        self.assertEqual(count('val s = "x!!"', "bang_bang"), 0)

    def test_escaped_quote_does_not_end_string(self):
        self.assertEqual(count('val s = "a\\"x!!" ; val t = y!!', "bang_bang"), 1)

    def test_raw_string_is_blanked(self):
        self.assertEqual(count('val s = """\nx!!\n"quoted"\n"""', "bang_bang"), 0)

    def test_char_literal_quote_is_blanked(self):
        self.assertEqual(count("val c = '\"'; val t = y!!", "bang_bang"), 1)

    def test_comment_marker_inside_string_is_not_a_comment(self):
        self.assertEqual(count('val u = "http://x"; val t = y!!', "bang_bang"), 1)

    def test_blanking_keeps_line_structure(self):
        self.assertEqual(kotlin_census.strip("a // b\n/* c\nd */ e").count("\n"), 2)


class LensTest(unittest.TestCase):
    def test_bang_bang_counted_once(self):
        self.assertEqual(count("val a = x!!", "bang_bang"), 1)

    def test_not_equals_is_not_bang_bang(self):
        self.assertEqual(count("if (a != b) {}", "bang_bang"), 0)

    def test_require_and_check_not_null(self):
        self.assertEqual(count("requireNotNull(a)\ncheckNotNull(b)", "require_not_null"), 2)

    def test_safe_and_unsafe_cast(self):
        source = "val a = x as? String\nval b = y as Int"
        self.assertEqual(count(source, "safe_cast"), 1)
        self.assertEqual(count(source, "unsafe_cast"), 1)

    def test_import_alias_is_not_a_cast(self):
        self.assertEqual(count("import a.B as C", "unsafe_cast"), 0)

    def test_mutable_literal_counted_only_when_written(self):
        source = "val a = buildList { add(1) }\nval b = mutableListOf<Int>()"
        self.assertEqual(count(source, "mutable_collection"), 1)
        self.assertEqual(count(source, "builder_collection"), 1)

    def test_mutable_map_and_set(self):
        self.assertEqual(count("mutableMapOf<A, B>()\nmutableSetOf<A>()", "mutable_collection"), 2)
        self.assertEqual(count("buildMap { }\nbuildSet { }", "builder_collection"), 2)

    def test_let_and_for_each(self):
        self.assertEqual(count("a?.let { it }\nb.let { it }", "let"), 2)
        self.assertEqual(count("a.forEach { }\nb.forEachIndexed { _, _ -> }", "for_each"), 1)

    def test_else_null(self):
        self.assertEqual(count("val a = if (c) 1 else null", "else_null"), 1)

    def test_pair_and_triple(self):
        self.assertEqual(count("val a: Pair<A, B>\nval b: Triple<A, B, C>", "pair_triple"), 2)

    def test_catch_all_else_error_and_throw(self):
        source = 'when (x) {\n  1 -> a\n  else -> error("no")\n}\nwhen (y) { else -> throw E() }'
        self.assertEqual(count(source, "else_error"), 2)

    def test_anonymous_object_and_companion(self):
        source = "val a = object : Runnable {}\nclass A { companion object { } }"
        self.assertEqual(count(source, "anonymous_object"), 1)
        self.assertEqual(count(source, "companion_object"), 1)

    def test_inline_fun_with_modifiers(self):
        source = "inline fun a() {}\n@PublishedApi internal inline fun <reified T> b() {}\ninline val c = 1"
        self.assertEqual(count(source, "inline_fun"), 2)

    def test_inline_fun_with_trailing_modifiers(self):
        source = "inline operator fun a() {}\ninline infix fun B.c(x: Int) = 1\ninline suspend fun d() {}"
        self.assertEqual(count(source, "inline_fun"), 3)

    def test_value_class(self):
        source = "@JvmInline value class A(val x: Int)\nclass B"
        self.assertEqual(count(source, "value_class"), 1)

    def test_string_name_parameter_and_field(self):
        source = (
            "class A(val name: String, owner: String, val count: Int)\n"
            "fun f(descriptor: String, internalName: String?, desc: String) {}\n"
        )
        self.assertEqual(count(source, "string_name_field"), 1)
        self.assertEqual(count(source, "string_name_param"), 3)


class LetChainTest(unittest.TestCase):
    def test_single_let_is_not_counted(self):
        self.assertEqual(count("val a = x?.let { it + 1 }", "let_chain"), 0)

    def test_chain_of_two_is_not_counted(self):
        self.assertEqual(count("val a = x.let { it + 1 }.let { it * 2 }", "let_chain"), 0)

    def test_chain_of_three_counts_once(self):
        self.assertEqual(count("val a = x.let { a(it) }\n    .let { b(it) }\n    ?.let { c(it) }", "let_chain"), 1)

    def test_chain_of_four_counts_once(self):
        source = "val a = x.let { a(it) }.let { b(it) }.let { c(it) }.let { d(it) }"
        self.assertEqual(count(source, "let_chain"), 1)

    def test_nested_let_counts_inner_site(self):
        self.assertEqual(count("val a = x.let { y -> y.z?.let { w -> y + w } }", "let_chain"), 1)

    def test_two_sequential_independent_lets_are_not_counted(self):
        self.assertEqual(count("val a = x.let { it }\nval b = y.let { it }", "let_chain"), 0)

    def test_let_inside_comment_or_string_is_ignored(self):
        self.assertEqual(count('// x.let { y.let { z } }\nval s = "a.let { b.let { c } }"', "let_chain"), 0)


class CensusTest(unittest.TestCase):
    def make_repo(self):
        root = tempfile.mkdtemp()

        def write(rel, text):
            path = os.path.join(root, rel)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w") as handle:
                handle.write(text)

        write("settings.gradle.kts", 'include(\n    "mod-a",\n    "mod-b",\n    "mod-nokotlin",\n)\n')
        write("mod-a/src/main/kotlin/p/A.kt", "val a = x!!\nval b = y!!\n")
        write("mod-a/src/test/kotlin/p/ATest.kt", "val a = x!!\n")
        write("mod-b/src/main/kotlin/p/B.kt", "val a = 1\n")
        write("mod-b/src/main/kotlin/p/C.kt", "val a = z!!\n")
        write("mod-nokotlin/src/main/java/J.java", "class J {}")
        return root

    def test_main_only_per_module(self):
        result = kotlin_census.census(self.make_repo())
        self.assertEqual(sorted(result["modules"]), ["mod-a", "mod-b"])
        self.assertEqual(result["modules"]["mod-a"]["lenses"]["bang_bang"], 2)
        self.assertEqual(result["modules"]["mod-b"]["lenses"]["bang_bang"], 1)
        self.assertEqual(result["modules"]["mod-b"]["files"], 2)
        self.assertEqual(result["total"]["files"], 3)
        self.assertEqual(result["total"]["lenses"]["bang_bang"], 3)

    def test_stable_keys(self):
        result = kotlin_census.census(self.make_repo())
        self.assertEqual(list(result["modules"]["mod-a"]["lenses"]), list(kotlin_census.LENSES))
        self.assertEqual(list(result["modules"]["mod-b"]["lenses"]), list(kotlin_census.LENSES))

    def test_json_cli(self):
        root = self.make_repo()
        out = subprocess.run(
            [sys.executable, "-I", os.path.join(HERE, "kotlin_census.py"), "--root", root, "--json"],
            capture_output=True, text=True, check=True,
        ).stdout
        self.assertEqual(json.loads(out)["total"]["files"], 3)

    def test_markdown_cli(self):
        root = self.make_repo()
        out = subprocess.run(
            [sys.executable, "-I", os.path.join(HERE, "kotlin_census.py"), "--root", root],
            capture_output=True, text=True, check=True,
        ).stdout
        self.assertIn("| mod-a |", out)
        self.assertIn("| total |", out)


if __name__ == "__main__":
    unittest.main()
