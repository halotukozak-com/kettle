import json
import os
import tempfile
import unittest

import triage


def fixture(problems_by_file):
    return {"items": [{"filePath": p, "problems": [
        {"severity": s, "description": d, "lineText": "", "line": 1, "column": 1} for s, d in ps]}
        for p, ps in problems_by_file.items()]}


class TriageTest(unittest.TestCase):
    def run_rows(self, data):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as handle:
            json.dump(data, handle)
        try:
            return list(triage.rows([handle.name]))
        finally:
            os.unlink(handle.name)

    def test_every_row_is_routed_with_reason(self):
        data = fixture({
            "kettle-mapper/src/main/kotlin/A.kt": [("WARNING", "Unused import directive"),
                                                 ("WEAK WARNING", "Duplicated code fragment (6 lines long)"),
                                                 ("WEAK WARNING", "Property name 'INT' should start with a lowercase letter")],
            "kettle-tasty-emitter/src/main/kotlin/x/emitter/asm/AsmCode.kt": [("WARNING", 'Property "V1_1" is never used')],
            "kettle-tasty-emitter/src/main/kotlin/x/pickle/P.kt": [("ERROR", "Unresolved reference 'TastyFormat'.")],
        })
        rows = self.run_rows(data)
        self.assertEqual(len(rows), 5)
        by_desc = {r[8]: r for r in rows}
        self.assertEqual(by_desc["Unused import directive"][6], "186")
        self.assertEqual(by_desc["Duplicated code fragment (6 lines long)"][5], "duplicate")
        self.assertEqual(by_desc["Property name 'INT' should start with a lowercase letter"][6], "dropped")
        self.assertEqual(by_desc['Property "V1_1" is never used'][6], "dropped")
        self.assertEqual(by_desc["Unresolved reference 'TastyFormat'."][6], "dropped")
        for row in rows:
            self.assertIn(row[6], {"186", "187", "188", "dropped"})
            self.assertTrue(row[7])

    def test_category_strips_quoted_names(self):
        self.assertEqual(triage.category('Property "A" is never used'), "Property X is never used")
        self.assertEqual(triage.category("Unresolved reference 'x'."), "Unresolved reference X.")

    def test_module_is_first_path_segment(self):
        self.assertEqual(triage.module_of("kettle-util/src/main/kotlin/A.kt"), "kettle-util")


if __name__ == "__main__":
    unittest.main()
