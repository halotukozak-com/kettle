import importlib.util
import io
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("check_residue", HERE / "check-residue.py")
cr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cr)

ALLOW = cr.parse_allowlist(
    "ALLOW .gitignore ^/?\\.planning/?$ ignore\n"
    "ALLOW CHANGELOG.md v[0-9]+\\.[0-9]+(\\.[0-9]+)? versions\n"
    "ALLOW LICENSE* .* license\n"
    "EXCLUDE docs/*.md:HTTP-01 acme\n"
)


def kinds(path, line):
    return [h.kind for h in cr.scan_text(path, [line], ALLOW) if not h.allowed]


class PatternKinds(unittest.TestCase):
    def test_phase(self):
        self.assertEqual(kinds("a/B.kt", "// see Phase 12"), ["phase"])
        self.assertEqual(kinds("a/B.kt", "// Phase 12.1 fix"), ["phase"])

    def test_milestone_old(self):
        self.assertEqual(kinds("a/B.kt", "// since v1.4"), ["milestone-old-v1-v2"])
        self.assertEqual(kinds("a/B.kt", "// since v2.11"), ["milestone-old-v1-v2"])

    def test_milestone_v0(self):
        self.assertEqual(kinds("a/B.kt", "// shipped v0.22"), ["milestone-v0"])

    def test_requirement_id(self):
        self.assertEqual(kinds("a/B.kt", "// LENS-01 gap"), ["requirement-id"])
        self.assertEqual(kinds("a/B.kt", "// BOUNDS-ABC-02"), ["requirement-id"])

    def test_rule_id(self):
        self.assertEqual(kinds("a/B.kt", "// per Rule A3 here"), ["rule-id"])

    def test_planning_path(self):
        self.assertEqual(kinds("a/B.kt", "// see .planning/x"), ["planning-path"])
        self.assertEqual(kinds("a/B.kt", "// see ROADMAP.md"), ["planning-path"])
        self.assertEqual(kinds("a/B.kt", "// see SUMMARY.md"), ["planning-path"])

    def test_gsd_word(self):
        self.assertEqual(kinds("a/B.kt", "// GSD run"), ["gsd-word"])

    def test_negatives(self):
        for line in [
            "version 2.1.0",
            "the roadmap is long",
            "a summary of things",
            "val v3 = 1",
            "phase two",
            "SHA-256 and UTF-8",
        ]:
            self.assertEqual(kinds("a/B.kt", line), [], line)


class AllowedPlaces(unittest.TestCase):
    def test_gitignore_line_allowed(self):
        self.assertEqual(kinds(".gitignore", ".planning"), [])
        self.assertEqual(kinds(".gitignore", "/.planning/"), [])

    def test_gitignore_comment_not_allowed(self):
        self.assertEqual(kinds(".gitignore", "# .planning is ignored"), ["planning-path"])

    def test_changelog_versions_allowed(self):
        self.assertEqual(kinds("CHANGELOG.md", "## v0.22 - released"), [])
        self.assertEqual(kinds("CHANGELOG.md", "## v2.1.0"), [])

    def test_changelog_other_kinds_not_allowed(self):
        self.assertEqual(kinds("CHANGELOG.md", "- fixed in Phase 12"), ["phase"])

    def test_license_allowed(self):
        self.assertEqual(kinds("LICENSE", "GSD v1.2 Phase 3"), [])
        self.assertEqual(kinds("LICENSE.txt", "GSD"), [])

    def test_url_allowed(self):
        self.assertEqual(kinds("a/B.kt", "// https://github.com/x/y/issues/v1.2 note"), [])
        self.assertEqual(kinds("a/B.kt", "// https://x.io/v1.2 and Phase 3"), ["phase"])

    def test_allowed_flag_reported(self):
        hits = cr.scan_text("CHANGELOG.md", ["## v0.22"], ALLOW)
        self.assertEqual([h.allowed for h in hits], [True])

    def test_exclude(self):
        self.assertEqual(cr.scan_text("docs/a.md", ["use HTTP-01 challenge"], ALLOW), [])
        self.assertEqual(kinds("docs/a.md", "LENS-01"), ["requirement-id"])

    def test_exclude_is_span_scoped(self):
        allow = cr.parse_allowlist("EXCLUDE *:SIP-[0-9]+ external\n")
        hits = cr.scan_text("a.kt", ["SIP-54 and EXT-02"], allow)
        self.assertEqual([h.kind for h in hits], ["requirement-id"])

    def test_repo_allowlist_parses_and_excludes_sip(self):
        allow = cr.parse_allowlist((HERE / "residue-allowlist.txt").read_text())
        self.assertEqual(cr.scan_text("a.kt", ["SIP-54"], allow), [])

    def test_allowlist_rejects_bad_line(self):
        with self.assertRaises(ValueError):
            cr.parse_allowlist("ALLOW only-two-fields\n")


class Classification(unittest.TestCase):
    def test_contexts(self):
        self.assertEqual(cr.context_of("src/A.kt"), "in-code")
        self.assertEqual(cr.context_of("docs/a.md"), "in-doc")
        self.assertEqual(cr.context_of(".github/workflows/ci.yml"), "in-ci")
        self.assertEqual(cr.context_of("scripts/x.sh"), "in-build")
        self.assertEqual(cr.context_of("build.sbt"), "in-build")

    def test_actions(self):
        def act(path, line):
            return cr.scan_text(path, [line], ALLOW)[0].action

        self.assertEqual(act("src/ATest.kt", "fun `handles Phase 12 case`() {"), "rename-test")
        self.assertEqual(act("src/A.kt", "// (Phase 12)"), "delete")
        self.assertEqual(act("src/A.kt", "// handles the odd case per Phase 12 rules"), "reword")
        self.assertEqual(act("CHANGELOG.md", "## v0.22"), "keep-allowed")

    def test_docs_wait_marker(self):
        h = cr.scan_text("docs/a.md", ["Phase 12"], ALLOW)[0]
        self.assertEqual(h.wait, "waits-166-167")
        h = cr.scan_text("src/a.md", ["Phase 12"], ALLOW)[0]
        self.assertEqual(h.wait, "")


class Cli(unittest.TestCase):
    def make_repo(self, files):
        d = tempfile.TemporaryDirectory()
        self.addCleanup(d.cleanup)
        root = Path(d.name)
        subprocess.run(["git", "init", "-q"], cwd=root, check=True)
        for name, text in files.items():
            p = root / name
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text)
        subprocess.run(["git", "add", "-A"], cwd=root, check=True)
        return root

    def run_cli(self, root, *argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = cr.main(list(argv) + ["--root", str(root)])
        return code, out.getvalue(), err.getvalue()

    def test_check_fails_on_hit(self):
        root = self.make_repo({"a/B.kt": "// Phase 3\n"})
        code, _, err = self.run_cli(root, "--check")
        self.assertEqual(code, 1)
        self.assertIn("a/B.kt:1", err)

    def test_check_passes_when_clean_or_allowed(self):
        root = self.make_repo({
            "a/B.kt": "val x = 1\n",
            ".gitignore": ".planning\n",
            "CHANGELOG.md": "## v0.22\n",
        })
        self.assertEqual(self.run_cli(root, "--check")[0], 0)

    def test_check_uses_repo_allowlist(self):
        root = self.make_repo({
            "a/B.kt": "// GSD\n",
            "scripts/residue-allowlist.txt": "ALLOW a/*.kt GSD why\n",
        })
        self.assertEqual(self.run_cli(root, "--check")[0], 0)

    def test_census_tsv(self):
        root = self.make_repo({
            "src/A.kt": "// handles Phase 3 now\n",
            "docs/x.md": "see v0.22\n",
            ".gitignore": ".planning\n",
        })
        code, out, _ = self.run_cli(root, "--census")
        self.assertEqual(code, 0)
        rows = [r.split("\t") for r in out.splitlines()]
        self.assertEqual(rows[0][0], "path")
        self.assertEqual(rows[0][-1], "action")
        body = {r[0]: r for r in rows[1:]}
        self.assertEqual(body["src/A.kt"][1:4], ["1", "phase", "in-code"])
        self.assertEqual(body["docs/x.md"][-1], "reword")
        self.assertIn("waits-166-167", body["docs/x.md"])
        self.assertEqual(body[".gitignore"][-1], "keep-allowed")
        self.assertTrue(all(r[-1] for r in rows[1:]))

    def test_planning_dir_and_tool_files_not_read(self):
        root = self.make_repo({
            ".planning/p.md": "Phase 1\n",
            "scripts/check-residue.py": "Phase 1\n",
            "scripts/test_check_residue.py": "Phase 1\n",
        })
        self.assertEqual(self.run_cli(root, "--check")[0], 0)

    def test_binary_files_skipped(self):
        root = self.make_repo({})
        (root / "x.bin").write_bytes(b"\x00\x01Phase 1")
        subprocess.run(["git", "add", "-A"], cwd=root, check=True)
        self.assertEqual(self.run_cli(root, "--check")[0], 0)

    def test_requires_mode(self):
        root = self.make_repo({"a.txt": "x\n"})
        with self.assertRaises(SystemExit), redirect_stderr(io.StringIO()):
            self.run_cli(root)


if __name__ == "__main__":
    unittest.main()
