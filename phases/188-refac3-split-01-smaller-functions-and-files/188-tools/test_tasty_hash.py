import importlib.util
import os
import unittest

spec = importlib.util.spec_from_file_location("th", os.path.join(os.path.dirname(__file__), "tasty-hash.py"))
th = importlib.util.module_from_spec(spec)
spec.loader.exec_module(th)

SRC = "class A {\n" + th.SIG + "\n        return x\n    }\n}\n"


class T(unittest.TestCase):
    def test_apply_revert_roundtrip(self):
        self.assertEqual(th.revert(th.apply(SRC)), SRC)

    def test_double_apply_fails(self):
        with self.assertRaises(SystemExit):
            th.apply(th.apply(SRC))

    def test_compare_equal(self):
        self.assertEqual(th.compare(["a\t1\n", "b\t2\n"], ["b\t2\n", "a\t1\n", "a\t1\n"]), [])

    def test_compare_detects_diff_missing_extra(self):
        self.assertEqual(len(th.compare(["a\t1\n"], ["a\t2\n"])), 2)
        self.assertEqual(len(th.compare(["a\t1\n", "b\t1\n"], ["a\t1\n"])), 1)
        self.assertEqual(len(th.compare(["a\t1\n"], ["a\t1\n", "c\t1\n"])), 1)


if __name__ == "__main__":
    unittest.main()
