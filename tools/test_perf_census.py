import importlib.util
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
spec = importlib.util.spec_from_file_location("perf_census", os.path.join(HERE, "perf_census.py"))
perf_census = importlib.util.module_from_spec(spec)
spec.loader.exec_module(perf_census)


def areas(source):
    return {(c["area"], c["function"]) for c in perf_census.find_candidates(source)}


class CollectionInLoopTest(unittest.TestCase):
    def test_list_plus_in_for_is_reported_with_function(self):
        source = "fun build(xs: List<Int>): List<Int> {\n var acc = listOf<Int>()\n for (x in xs) {\n  acc = acc + x\n }\n return acc\n}\n"
        found = perf_census.find_candidates(source)
        self.assertEqual([(c["area"], c["line"], c["function"]) for c in found], [("collection-in-loop", 4, "build")])

    def test_plus_in_fold_and_recursive_lambda(self):
        source = "fun f() {\n xs.fold(emptyList<Int>()) { acc, x -> acc + x }\n go.callRecursive { n -> list + n }\n}\n"
        self.assertEqual({a for a, _ in areas(source)}, {"collection-in-loop"})

    def test_plus_outside_loop_is_ignored(self):
        self.assertEqual(areas("fun f() {\n val a = list + x\n}\n"), set())


class LinearScanTest(unittest.TestCase):
    def test_scans_inside_loop(self):
        for call in (".toList()", ".distinct()", ".contains(x)", ".indexOf(x)", ".first { it > 1 }", ".find { it > 1 }"):
            source = f"fun f() {{\n for (x in xs) {{\n  val y = ys{call}\n }}\n}}\n"
            self.assertIn(("linear-scan-in-loop", "f"), areas(source), call)

    def test_scans_outside_loop_not_reported(self):
        source = "fun f() {\n val y = ys.toList().distinct().contains(1)\n}\n"
        self.assertEqual(areas(source), set())


class StringInLoopTest(unittest.TestCase):
    def test_string_concat_in_loop(self):
        source = 'fun f() {\n var s = ""\n for (x in xs) {\n  s += x\n  val t = a + b\n }\n}\n'
        found = [c for c in perf_census.find_candidates(source) if c["area"] == "string-in-loop"]
        self.assertEqual(sorted(c["line"] for c in found), [4])

    def test_string_literal_plus_in_loop(self):
        source = 'fun f() {\n for (x in xs) {\n  val t = "a" + x\n }\n}\n'
        self.assertIn(("string-in-loop", "f"), areas(source))


class RecursionCountTest(unittest.TestCase):
    def test_two_separate_numbers(self):
        source = "val f = DeepRecursiveFunction<Int, Int> { n -> callRecursive(n - 1) + callRecursive(n - 2) }\nval g = DeepRecursiveFunction<Int, Int> { 1 }\n"
        self.assertEqual(perf_census.recursion_counts(source), {"deep_recursive_function": 2, "call_recursive": 2})


class StripTest(unittest.TestCase):
    def test_comments_and_strings_ignored(self):
        source = 'fun f() {\n for (x in xs) {\n  // acc = acc + x\n  val s = "ys.distinct() callRecursive"\n }\n}\n// DeepRecursiveFunction callRecursive\n'
        self.assertEqual(areas(source), set())
        self.assertEqual(perf_census.recursion_counts(source), {"deep_recursive_function": 0, "call_recursive": 0})


class OtherAreasTest(unittest.TestCase):
    def test_sort_in_loop(self):
        self.assertIn(("sort-in-loop", "f"), areas("fun f() {\n for (x in xs) {\n  val y = ys.sortedBy { it }\n }\n}\n"))

    def test_io(self):
        for call in ("p.readBytes()", "ZipFile(p)", "JarFile(p)", "c.getResourceAsStream(n)"):
            self.assertIn(("io", "f"), areas(f"fun f() {{\n val a = {call}\n}}\n"), call)

    def test_parallelism(self):
        for text in ("launch { }", "async { }", "Dispatchers.Default", "synchronized(x) { }", "ConcurrentHashMap<String, Int>()", "list.parallelStream()"):
            self.assertIn(("parallelism", "f"), areas(f"fun f() {{\n {text}\n}}\n"), text)

    def test_shared_mutable_field(self):
        source = "class A {\n private val seen = mutableSetOf<String>()\n}\n"
        self.assertIn("parallelism", {a for a, _ in areas(source)})


if __name__ == "__main__":
    unittest.main()
