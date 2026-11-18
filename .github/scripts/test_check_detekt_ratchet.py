import importlib.util
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("check_detekt_ratchet", os.path.join(HERE, "check_detekt_ratchet.py"))
check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check)

RATCHET = "config/detekt/ratchet.json"


def baseline(*ids):
    entries = "".join(f"<ID>{identifier}</ID>" for identifier in ids)
    return f"<SmellBaseline><ManuallySuppressedIssues/><CurrentIssues>{entries}</CurrentIssues></SmellBaseline>"


class Repo:
    def __init__(self, baselines, ratchet):
        self.dir = tempfile.TemporaryDirectory()
        self.root = self.dir.name
        files = {f"{key}": text for key, text in baselines.items()}
        files[RATCHET] = ratchet if isinstance(ratchet, str) else json.dumps(ratchet)
        for path, text in files.items():
            full = os.path.join(self.root, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as handle:
                handle.write(text)

    def run(self):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = check.main(self.root)
        return code, out.getvalue() + err.getvalue()


class RatchetGuard(unittest.TestCase):
    def test_equal_counts_pass(self):
        repo = Repo(
            {"mod/detekt-baseline-main.xml": baseline("RuleA:F.kt:one", "RuleA:F.kt:two", "RuleB:G.kt:x")},
            {"mod/main": {"RuleA": 2, "RuleB": 1}},
        )
        self.assertEqual(repo.run()[0], 0)

    def test_added_entry_fails_and_names_module_and_rule(self):
        repo = Repo(
            {"mod/detekt-baseline-main.xml": baseline("RuleA:F.kt:one", "RuleA:F.kt:two")},
            {"mod/main": {"RuleA": 1}},
        )
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("mod/main", output)
        self.assertIn("RuleA", output)

    def test_rule_absent_from_the_ratchet_fails(self):
        repo = Repo({"mod/detekt-baseline-main.xml": baseline("RuleB:G.kt:x")}, {"mod/main": {"RuleA": 1}})
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("RuleB", output)

    def test_baseline_file_missing_from_the_ratchet_fails(self):
        repo = Repo({"mod/detekt-baseline-test.xml": baseline("RuleA:F.kt:one")}, {})
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("mod/test", output)

    def test_shrunk_count_fails_with_the_new_value(self):
        repo = Repo(
            {"mod/detekt-baseline-main.xml": baseline("RuleA:F.kt:one")},
            {"mod/main": {"RuleA": 3}},
        )
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("lower", output)
        self.assertIn("RuleA to 1", output)

    def test_fully_cleared_rule_must_leave_the_ratchet(self):
        repo = Repo({"mod/detekt-baseline-main.xml": baseline()}, {"mod/main": {"RuleA": 2}})
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("RuleA to 0", output)

    def test_ratchet_entry_without_a_baseline_fails(self):
        repo = Repo({}, {"mod/main": {"RuleA": 1}})
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("mod/main", output)

    def test_malformed_xml_fails(self):
        repo = Repo({"mod/detekt-baseline-main.xml": "<SmellBaseline><oops"}, {"mod/main": {}})
        code, output = repo.run()
        self.assertEqual(code, 1)
        self.assertIn("detekt-baseline-main.xml", output)

    def test_malformed_ratchet_fails(self):
        repo = Repo({"mod/detekt-baseline-main.xml": baseline()}, "{not json")
        self.assertEqual(repo.run()[0], 1)

    def test_empty_baseline_with_empty_ratchet_entry_passes(self):
        repo = Repo({"mod/detekt-baseline-main.xml": baseline()}, {"mod/main": {}})
        self.assertEqual(repo.run()[0], 0)

    def test_rule_id_is_the_part_before_the_first_colon(self):
        repo = Repo(
            {"mod/detekt-baseline-main.xml": baseline("RuleA:F.kt:a:b:c")},
            {"mod/main": {"RuleA": 1}},
        )
        self.assertEqual(repo.run()[0], 0)


if __name__ == "__main__":
    unittest.main()
