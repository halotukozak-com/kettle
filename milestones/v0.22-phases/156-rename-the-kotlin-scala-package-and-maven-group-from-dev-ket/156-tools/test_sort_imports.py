import importlib.util
import sys
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("si", Path(__file__).with_name("sort-imports.py"))
si = importlib.util.module_from_spec(spec)
spec.loader.exec_module(si)


class SortTest(unittest.TestCase):
    def test_sorts_after_rename(self):
        src = ("package p\n\nimport io.x.A\nimport halotukozak.kettle.B\nimport kotlin.io.C\n"
               "import dev.zacsweers.D\nimport java.util.E\nimport org.z.F\n\nclass X\n")
        want = ("package p\n\nimport dev.zacsweers.D\nimport halotukozak.kettle.B\nimport io.x.A\n"
                "import org.z.F\nimport java.util.E\nimport kotlin.io.C\n\nclass X\n")
        self.assertEqual(si.sort_text(src), want)

    def test_untouched_without_halotukozak(self):
        src = "package p\n\nimport org.b.B\nimport io.a.A\n\nclass X\n"
        self.assertEqual(si.sort_text(src), src)


unittest.main()
