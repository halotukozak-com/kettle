import importlib.util
import json
import os
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("skipped_tests", os.path.join(HERE, "skipped_tests.py"))
skipped_tests = importlib.util.module_from_spec(spec)
spec.loader.exec_module(skipped_tests)


def suite(name, *cases):
    return f'<?xml version="1.0" encoding="UTF-8"?><testsuite name="{name}">{"".join(cases)}</testsuite>'


def passed(cls, name):
    return f'<testcase name="{name}" classname="{cls}" time="0.1"/>'


def skipped(cls, name, message=None):
    attr = "" if message is None else f' message="{message}"'
    return f'<testcase name="{name}" classname="{cls}" time="0"><skipped{attr}/></testcase>'


class SkippedTestsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, task, name, xml, module="mod"):
        directory = os.path.join(self.root, module, "build", "test-results", task)
        os.makedirs(directory, exist_ok=True)
        with open(os.path.join(directory, name), "w", encoding="utf-8") as f:
            f.write(xml)

    def test_no_skips(self):
        self.write("test", "TEST-A.xml", suite("A", passed("A", "ok")))
        result = skipped_tests.collect(self.root)
        self.assertEqual((result["total"], result["unexplained"], result["by_design"]), (0, 0, 0))
        self.assertEqual(result["tests"], [])
        self.assertEqual(result["malformed"], [])

    def test_skip_with_message_is_unexplained(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "needs launchers")))
        result = skipped_tests.collect(self.root)
        self.assertEqual((result["total"], result["unexplained"], result["by_design"]), (1, 1, 0))
        test = result["tests"][0]
        self.assertEqual((test["class"], test["name"], test["reason"], test["kind"]), ("A", "t", "needs launchers", "unexplained"))

    def test_skip_with_prefix_is_by_design(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "not applicable on Kotlin 1.9: K1")))
        result = skipped_tests.collect(self.root)
        self.assertEqual((result["total"], result["unexplained"], result["by_design"]), (1, 0, 1))
        self.assertEqual(result["tests"][0]["kind"], "by-design")

    def test_assumption_wrapper_prefix_is_stripped_before_classifying(self):
        message = "org.opentest4j.TestAbortedException: Assumption failed: not applicable on Kotlin line 19: K1"
        self.write("testKt19", "TEST-A.xml", suite("A", skipped("A", "t", message)))
        result = skipped_tests.collect(self.root)
        self.assertEqual((result["unexplained"], result["by_design"]), (0, 1))

    def test_skip_without_message_is_unexplained_with_empty_reason(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t")))
        result = skipped_tests.collect(self.root)
        self.assertEqual(result["tests"][0]["reason"], "")
        self.assertEqual(result["unexplained"], 1)

    def test_same_test_on_two_legs_counted_once(self):
        xml = suite("A", skipped("A", "t", "x"))
        self.write("testKt19", "TEST-A.xml", xml)
        self.write("testKt20", "TEST-A.xml", xml)
        result = skipped_tests.collect(self.root)
        self.assertEqual(result["total"], 1)
        self.assertEqual(result["tests"][0]["legs"], ["testKt19", "testKt20"])

    def test_explicit_leg_overrides_task_directory(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "x")))
        result = skipped_tests.collect(self.root, leg="scala-3.9.0")
        self.assertEqual(result["tests"][0]["legs"], ["scala-3.9.0"])

    def test_malformed_file_reported_not_crashed(self):
        self.write("test", "TEST-bad.xml", "<testsuite><testcase")
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "x")))
        result = skipped_tests.collect(self.root)
        self.assertEqual(result["total"], 1)
        self.assertEqual(len(result["malformed"]), 1)
        self.assertIn("TEST-bad.xml", result["malformed"][0])

    def test_empty_directory(self):
        result = skipped_tests.collect(self.root)
        self.assertEqual((result["total"], result["unexplained"], result["by_design"]), (0, 0, 0))

    def test_ignores_xml_outside_test_results(self):
        os.makedirs(os.path.join(self.root, "mod", "build", "other"))
        with open(os.path.join(self.root, "mod", "build", "other", "x.xml"), "w") as f:
            f.write(suite("A", skipped("A", "t", "x")))
        self.assertEqual(skipped_tests.collect(self.root)["total"], 0)

    def test_main_writes_json_and_summary_and_exits_zero(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "x")))
        out = os.path.join(self.root, "out.json")
        md = os.path.join(self.root, "out.md")
        self.assertEqual(skipped_tests.main([self.root, "--json", out, "--summary", md]), 0)
        with open(out) as f:
            self.assertEqual(json.load(f)["unexplained"], 1)
        with open(md) as f:
            self.assertIn("unexplained", f.read())

    def test_fail_on_unexplained(self):
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "x")))
        self.assertEqual(skipped_tests.main([self.root, "--fail-on-unexplained"]), 1)
        self.write("test", "TEST-A.xml", suite("A", skipped("A", "t", "not applicable on X: y")))
        self.assertEqual(skipped_tests.main([self.root, "--fail-on-unexplained"]), 0)


if __name__ == "__main__":
    unittest.main()
