import importlib.util
import os
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("code_metrics", os.path.join(HERE, "code_metrics.py"))
code_metrics = importlib.util.module_from_spec(spec)
spec.loader.exec_module(code_metrics)


def lengths(source):
    return {(f.name, f.start): f.length for f in code_metrics.functions(source)}


class StripTest(unittest.TestCase):
    def test_keeps_length_and_newlines(self):
        source = 'val a = "x { y"\n// fun z() {\n/* fun w() {\n} */\nval b = \'{\'\n'
        stripped = code_metrics.strip(source)
        self.assertEqual(len(stripped), len(source))
        self.assertEqual(stripped.count("\n"), source.count("\n"))
        self.assertNotIn("{", stripped)
        self.assertNotIn("fun", stripped)

    def test_raw_string_with_quotes_and_braces(self):
        source = 'val a = """\nfun x() {\n"quoted"\n"""\nval b = 1\n'
        stripped = code_metrics.strip(source)
        self.assertNotIn("fun", stripped)
        self.assertIn("val b = 1", stripped)

    def test_string_template_braces_are_blanked(self):
        stripped = code_metrics.strip('val a = "${f { 1 }}"\nval b = 2\n')
        self.assertNotIn("{", stripped)
        self.assertIn("val b = 2", stripped)

    def test_escaped_quote_does_not_end_string(self):
        stripped = code_metrics.strip('val a = "a\\"{ b"\nval c = 1\n')
        self.assertNotIn("{", stripped)

    def test_nested_block_comment(self):
        stripped = code_metrics.strip("/* a /* b */ fun x() { */\nval c = 1\n")
        self.assertNotIn("fun", stripped)
        self.assertIn("val c = 1", stripped)


class FunctionsTest(unittest.TestCase):
    def test_block_body(self):
        source = "fun a() {\n    println(1)\n    println(2)\n}\n"
        self.assertEqual(lengths(source), {("a", 1): 4})

    def test_nested_lambdas_do_not_end_function_early(self):
        source = (
            "fun a(xs: List<Int>) {\n"
            "    xs.forEach { x ->\n"
            "        xs.map { y -> x + y }\n"
            "    }\n"
            "}\n"
        )
        self.assertEqual(lengths(source), {("a", 1): 5})

    def test_braces_in_strings_and_comments_are_ignored(self):
        source = (
            "fun a() {\n"
            '    val s = "}"\n'
            "    // }\n"
            "    /* } */\n"
            "    val c = '}'\n"
            "}\n"
        )
        self.assertEqual(lengths(source), {("a", 1): 6})

    def test_fun_in_string_or_comment_is_not_a_declaration(self):
        source = 'val s = "fun fake() {"\n// fun other() {\nfun real() {\n}\n'
        self.assertEqual(lengths(source), {("real", 3): 2})

    def test_expression_body_single_line(self):
        self.assertEqual(lengths("fun a() = 1\nfun b() = 2\n"), {("a", 1): 1, ("b", 2): 1})

    def test_expression_body_continues_on_deeper_indent(self):
        source = "fun a() =\n    foo()\n        .bar()\n        .baz()\n\nfun b() = 2\n"
        self.assertEqual(lengths(source), {("a", 1): 4, ("b", 6): 1})

    def test_expression_body_with_lambda_block(self):
        source = "object O {\n    fun a() = run {\n        1\n    }\n\n    fun b() = 2\n}\n"
        self.assertEqual(lengths(source), {("a", 2): 3, ("b", 6): 1})

    def test_expression_body_stops_at_closing_brace_of_owner(self):
        source = "class C {\n    fun a() = 1\n}\n"
        self.assertEqual(lengths(source), {("a", 2): 1})

    def test_abstract_and_interface_members(self):
        source = "interface I {\n    fun a(): Int\n    fun b(x: Int)\n}\n"
        self.assertEqual(lengths(source), {("a", 2): 1, ("b", 3): 1})

    def test_signature_spanning_lines_counts_signature(self):
        source = "fun a(\n    x: Int,\n    y: Int = 3,\n): Int {\n    return x\n}\n"
        self.assertEqual(lengths(source), {("a", 1): 6})

    def test_default_arguments_with_equals_and_braces(self):
        source = "fun a(f: () -> Unit = { }, x: Int = 1) {\n    f()\n}\n"
        self.assertEqual(lengths(source), {("a", 1): 3})

    def test_generic_receiver_and_return_type(self):
        source = "private fun <T : Any> Map<String, List<T>>.pick(k: String): List<T>? {\n    return this[k]\n}\n"
        self.assertEqual(lengths(source), {("pick", 1): 3})

    def test_function_type_return(self):
        source = "fun a(): (Int) -> Unit {\n    return {}\n}\n"
        self.assertEqual(lengths(source), {("a", 1): 3})

    def test_backticked_name(self):
        source = "fun `does a thing`() {\n}\n"
        self.assertEqual(lengths(source), {("does a thing", 1): 2})

    def test_fun_interface_is_not_a_function(self):
        source = "fun interface Handler {\n    fun handle(x: Int)\n}\n"
        self.assertEqual(lengths(source), {("handle", 2): 1})

    def test_nested_function_reported_separately(self):
        source = "fun outer() {\n    fun inner() {\n        1\n    }\n    inner()\n}\n"
        self.assertEqual(lengths(source), {("outer", 1): 6, ("inner", 2): 3})

    def test_where_clause(self):
        source = "fun <T> a(x: T): T\n    where T : Any {\n    return x\n}\n"
        self.assertEqual(lengths(source), {("a", 1): 4})

    def test_crlf_lines(self):
        source = "fun a() {\r\n    1\r\n}\r\n"
        self.assertEqual(lengths(source), {("a", 1): 3})


class PathTest(unittest.TestCase):
    def test_non_test_paths(self):
        self.assertTrue(code_metrics.is_non_test("kettle-model/src/main/kotlin/A.kt"))
        self.assertTrue(code_metrics.is_non_test("kettle-testkit/src/main/kotlin/A.kt"))
        self.assertTrue(code_metrics.is_non_test("buildSrc/src/main/kotlin/A.kt"))
        self.assertTrue(code_metrics.is_non_test("buildSrc/build.gradle.kts"))

    def test_test_paths(self):
        self.assertFalse(code_metrics.is_non_test("kettle-model/src/test/kotlin/ATest.kt"))
        self.assertFalse(code_metrics.is_non_test("kettle-model/src/testFixtures/kotlin/A.kt"))
        self.assertFalse(code_metrics.is_non_test("kettle-testkit/src/coreFixture/kotlin/A.kt"))
        self.assertFalse(code_metrics.is_non_test("kettle-gradle-plugin/src/integrationTest/kotlin/A.kt"))

    def test_module(self):
        self.assertEqual(code_metrics.module_of("kettle-model/src/main/A.kt"), "kettle-model")
        self.assertEqual(code_metrics.module_of("build.gradle.kts"), "(root)")


class ReportTest(unittest.TestCase):
    def test_collect_over_repository(self):
        with tempfile.TemporaryDirectory() as root:

            def write(path, text):
                full = os.path.join(root, path)
                os.makedirs(os.path.dirname(full), exist_ok=True)
                with open(full, "w") as handle:
                    handle.write(text)

            write("m/src/main/kotlin/A.kt", "fun a() {\n" + "    1\n" * 3 + "}\n")
            write("m/src/main/scala/B.scala", "object B\n")
            write("m/src/test/kotlin/ATest.kt", "fun t() {\n}\n")
            write("m/README.md", "x\n")
            subprocess.run(["git", "init", "-q"], cwd=root, check=True)
            subprocess.run(["git", "add", "-A"], cwd=root, check=True)

            files, funs = code_metrics.collect(root)
            self.assertEqual(
                {(f.path, f.lines) for f in files},
                {("m/src/main/kotlin/A.kt", 5), ("m/src/main/scala/B.scala", 1)},
            )
            self.assertEqual([(f.path, f.name, f.length) for f in funs], [("m/src/main/kotlin/A.kt", "a", 5)])

    def test_report_applies_thresholds(self):
        file_rows = [code_metrics.FileMetric("m/A.kt", "m", 501), code_metrics.FileMetric("m/B.kt", "m", 500)]
        fun_rows = [
            code_metrics.FunMetric("m/A.kt", "m", "big", 1, 41),
            code_metrics.FunMetric("m/A.kt", "m", "ok", 50, 40),
        ]
        report = code_metrics.render(file_rows, fun_rows, file_threshold=500, fun_threshold=40)
        self.assertIn("m/A.kt", report)
        self.assertNotIn("m/B.kt", report)
        self.assertIn("big", report)
        self.assertNotIn("| ok |", report)


if __name__ == "__main__":
    unittest.main()
