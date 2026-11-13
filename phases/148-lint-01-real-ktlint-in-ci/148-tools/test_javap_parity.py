import importlib.util
import os
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
SPEC = importlib.util.spec_from_file_location("javap_parity", os.path.join(HERE, "javap-parity.py"))
parity = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(parity)

BASE = """public final class Foo {
  public final int run(int);
    Code:
       0: iload_1
       1: ifeq          10
       4: aload_0
       5: astore_2
       6: aload_2
       7: pop
       8: iconst_1
       9: ireturn
      10: iconst_0
      11: ireturn

  public final java.lang.String name();
    Code:
       0: ldc           #7                  // String hello
       2: areturn
}"""

NOISY = """public final class Foo {
  public final int run(int);
    Code:
       0: iload_1
       1: nop
       2: ifeq          14
       5: aload_0
       6: astore        5
       8: aload         5
      10: pop
      11: iconst_1
      12: nop
      13: ireturn
      14: iconst_0
      15: ireturn

  public final java.lang.String name();
    Code:
       0: ldc           #19                 // String hello
       2: areturn
}"""

SWITCH = """public final class Sw {
  public final int pick(int);
    Code:
       0: iload_1
       1: tableswitch   { // 0 to 1
                     0: 20
                     1: 22
               default: 24
          }
      20: iconst_1
      21: ireturn
      22: iconst_2
      23: ireturn
      24: iconst_0
      25: ireturn
    Exception table:
       from    to  target type
           0    20    24   Class java/lang/Exception
}"""

SWITCH_NOISY = SWITCH.replace("1: tableswitch", "1: nop\n       2: tableswitch")


def body(text):
    return parity.normalise(text)


class NormaliseTest(unittest.TestCase):
    def test_nop_offsets_slots_and_pool_indices_are_noise(self):
        self.assertEqual(body(BASE), body(NOISY))

    def test_changed_constant_is_a_difference(self):
        self.assertNotEqual(body(BASE), body(BASE.replace("String hello", "String bye")))

    def test_changed_method_name_is_a_difference(self):
        self.assertNotEqual(body(BASE), body(BASE.replace("name()", "title()")))

    def test_changed_method_order_is_a_difference(self):
        first, second = BASE.split("\n\n")
        swapped = second.rstrip("}").rstrip() + "\n\n" + first.replace("public final class Foo {\n", "") + "\n}"
        swapped = "public final class Foo {\n" + swapped
        self.assertNotEqual(body(BASE), body(swapped))

    def test_changed_invoke_target_is_a_difference(self):
        a = BASE.replace("5: astore_2", "5: invokevirtual #3                  // Method a.b:()V")
        b = BASE.replace("5: astore_2", "5: invokevirtual #3                  // Method a.c:()V")
        self.assertNotEqual(body(a), body(b))

    def test_changed_opcode_is_a_difference(self):
        self.assertNotEqual(body(BASE), body(BASE.replace("ifeq          10", "ifne          10")))

    def test_changed_branch_structure_is_a_difference(self):
        self.assertNotEqual(body(BASE), body(BASE.replace("ifeq          10", "ifeq          8")))

    def test_switch_and_exception_table_offsets_are_normalised(self):
        self.assertEqual(body(SWITCH), body(SWITCH_NOISY))


class CompareTest(unittest.TestCase):
    def test_identical_text_is_identical(self):
        self.assertEqual(parity.compare_class("Foo", BASE, BASE).status, "IDENTICAL")

    def test_noise_only_is_reported_as_noise(self):
        self.assertEqual(parity.compare_class("Foo", BASE, NOISY).status, "NOISE")

    def test_extra_spilled_local_is_structural_and_names_class_and_method(self):
        spilled = BASE.replace("       4: aload_0\n", "       4: aload_0\n       4: astore_3\n       4: aload_3\n")
        result = parity.compare_class("Foo", BASE, spilled)
        self.assertEqual(result.status, "DIFF")
        self.assertEqual(len(result.diffs), 1)
        line = result.diffs[0]
        self.assertTrue(line.startswith("STRUCTURAL-DIFF Foo "), line)
        self.assertIn("run(int)", line)


class TotalsTest(unittest.TestCase):
    def test_undo_rename_maps_slash_and_dot_forms(self):
        self.assertEqual(
            "Ldev/kettle/util/X; dev.kettle.util.X",
            parity.undo_rename("Lhalotukozak/kettle/util/X; halotukozak.kettle.util.X"),
        )

    def test_undo_rename_blanks_mangle_hashes(self):
        self.assertEqual("plus<hash>(java.lang.String)", parity.undo_rename("plus-Bxw6faI(java.lang.String)"))
        self.assertEqual("plus<hash>:(I)V", parity.undo_rename("plus-FCwFbaY:(I)V"))

    def test_totals_line(self):
        self.assertEqual(
            parity.totals_line(total=10, noise=3, differences=1),
            "classes compared=10 normalised-noise=3 differences=1",
        )

    def test_exit_code_is_zero_only_without_differences(self):
        self.assertEqual(parity.exit_code(0), 0)
        self.assertEqual(parity.exit_code(1), 1)


if __name__ == "__main__":
    unittest.main()
