"""Unit tests for check_repo_files; every test builds its own temp directory."""
import hashlib
import os
import tempfile
import unittest

import check_repo_files as crf

APACHE = "Apache License\nVersion 2.0, January 2004\nbody text\n"


def write(root, relative, text=""):
    path = os.path.join(root, relative)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)
    return path


class TempRepo(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = self._tmp.name
        self.addCleanup(self._tmp.cleanup)


class LicenseTest(TempRepo):
    def test_identical_passes(self):
        write(self.root, "LICENSE", APACHE)
        ref = write(self.root, "ref/LICENSE-2.0.txt", APACHE)
        self.assertEqual([], crf.check_license(self.root, ref))

    def test_changed_byte_fails_and_names_both_hashes(self):
        write(self.root, "LICENSE", APACHE.replace("body", "bodz"))
        ref = write(self.root, "ref/LICENSE-2.0.txt", APACHE)
        failures = crf.check_license(self.root, ref)
        self.assertEqual(1, len(failures))
        for text in (APACHE, APACHE.replace("body", "bodz")):
            self.assertIn(hashlib.sha256(text.encode()).hexdigest(), failures[0])

    def test_trailing_whitespace_and_crlf_are_normalised(self):
        write(self.root, "LICENSE", APACHE.replace("\n", "\r\n") + "\n\n")
        ref = write(self.root, "ref/LICENSE-2.0.txt", APACHE)
        self.assertEqual([], crf.check_license(self.root, ref))

    def test_no_reference_is_unverified(self):
        write(self.root, "LICENSE", APACHE)
        failures = crf.check_license(self.root, None)
        self.assertEqual(1, len(failures))
        self.assertIn("unverified", failures[0])

    def test_missing_reference_file_is_unverified(self):
        write(self.root, "LICENSE", APACHE)
        failures = crf.check_license(self.root, os.path.join(self.root, "nope"))
        self.assertIn("unverified", failures[0])

    def test_missing_license_fails(self):
        ref = write(self.root, "ref.txt", APACHE)
        self.assertEqual(1, len(crf.check_license(self.root, ref)))


class HeadersTest(TempRepo):
    def test_copyright_header_fails(self):
        write(self.root, "a/Main.kt", "// Copyright 2026 Someone\npackage a\n")
        self.assertEqual(1, len(crf.check_headers(self.root)))

    def test_spdx_header_fails_in_scala_and_java(self):
        write(self.root, "A.scala", "/* SPDX-License-Identifier: Apache-2.0 */\nobject A\n")
        write(self.root, "B.java", "// SPDX-License-Identifier: Apache-2.0\nclass B {}\n")
        self.assertEqual(2, len(crf.check_headers(self.root)))

    def test_clean_tree_passes(self):
        write(self.root, "a/Main.kt", "package a\n" + "\n" * 8 + "// Copyright is mentioned later, not a header\n")
        self.assertEqual([], crf.check_headers(self.root))

    def test_excluded_directories_are_not_scanned(self):
        for d in ("build", ".planning", ".gate-worktrees", "m/src/test/resources"):
            write(self.root, f"{d}/X.kt", "// Copyright 2026\n")
        self.assertEqual([], crf.check_headers(self.root))


class FilesTest(TempRepo):
    ALL = [
        "LICENSE",
        "NOTICE",
        "CONTRIBUTING.md",
        "SECURITY.md",
        ".github/PULL_REQUEST_TEMPLATE.md",
        ".github/ISSUE_TEMPLATE/config.yml",
        ".github/ISSUE_TEMPLATE/bug.yml",
    ]

    def test_all_missing_are_listed(self):
        failures = crf.check_files(self.root)
        text = "\n".join(failures)
        for name in self.ALL[:-1]:
            self.assertIn(name, text)
        self.assertIn("ISSUE_TEMPLATE/*.yml", text)

    def test_all_present_passes(self):
        for name in self.ALL:
            write(self.root, name, "x")
        self.assertEqual([], crf.check_files(self.root))

    def test_config_alone_is_not_enough(self):
        for name in self.ALL[:-1]:
            write(self.root, name, "x")
        self.assertEqual(1, len(crf.check_files(self.root)))


class ContributingVsCiTest(TempRepo):
    CI = "Run `./gradlew assemble testClasses` and `./gradlew build --continue -x :a:test`.\n"

    def contributing(self, *commands):
        body = "# Contributing\n\n```bash\n" + "\n".join(commands) + "\n```\n"
        write(self.root, "CONTRIBUTING.md", body)

    def test_covered_subset_passes(self):
        write(self.root, "docs/contributing/ci.md", self.CI)
        self.contributing("./gradlew assemble", "./gradlew build --no-daemon --continue")
        self.assertEqual([], crf.check_contributing_vs_ci(self.root))

    def test_uncovered_token_is_named(self):
        write(self.root, "docs/contributing/ci.md", self.CI)
        self.contributing("./gradlew ktlintCheck")
        failures = crf.check_contributing_vs_ci(self.root)
        self.assertEqual(1, len(failures))
        self.assertIn("ktlintCheck", failures[0])

    def test_tokens_must_come_from_one_ci_command(self):
        write(self.root, "docs/contributing/ci.md", self.CI)
        self.contributing("./gradlew assemble build")
        self.assertEqual(1, len(crf.check_contributing_vs_ci(self.root)))

    def test_x_pair_counts_in_ci_command(self):
        write(self.root, "docs/contributing/ci.md", self.CI)
        self.contributing("./gradlew build :a:test")
        self.assertEqual([], crf.check_contributing_vs_ci(self.root))

    def test_non_gradle_lines_and_prose_are_ignored(self):
        write(self.root, "docs/contributing/ci.md", self.CI)
        write(self.root, "CONTRIBUTING.md", "Use ./gradlew nothing here\n```\ngit status\n```\n")
        self.assertEqual([], crf.check_contributing_vs_ci(self.root))

    def test_missing_files_fail(self):
        self.assertEqual(2, len(crf.check_contributing_vs_ci(self.root)))


class TemplatesTest(TempRepo):
    FORM = "name: Bug\ndescription: A bug\nbody:\n  - type: textarea\n    id: a\n"
    CONFIG = (
        "blank_issues_enabled: false\ncontact_links:\n"
        "  - name: N\n    url: https://x.example\n    about: A\n"
    )

    def good(self):
        write(self.root, ".github/ISSUE_TEMPLATE/bug.yml", self.FORM)
        write(self.root, ".github/ISSUE_TEMPLATE/config.yml", self.CONFIG)
        write(self.root, ".github/PULL_REQUEST_TEMPLATE.md", "## What\n\n- [ ] tests\n")

    def test_good_passes(self):
        self.good()
        self.assertEqual([], crf.check_templates(self.root))

    def test_form_missing_description_fails(self):
        self.good()
        write(self.root, ".github/ISSUE_TEMPLATE/bug.yml", "name: Bug\nbody:\n  - type: input\n")
        self.assertTrue(any("description" in f for f in crf.check_templates(self.root)))

    def test_body_element_without_type_fails(self):
        self.good()
        write(self.root, ".github/ISSUE_TEMPLATE/bug.yml", "name: B\ndescription: d\nbody:\n  - id: x\n")
        self.assertTrue(any("type" in f for f in crf.check_templates(self.root)))

    def test_invalid_yaml_fails(self):
        self.good()
        write(self.root, ".github/ISSUE_TEMPLATE/bug.yml", "name: [unclosed\n")
        self.assertEqual(1, len(crf.check_templates(self.root)))

    def test_config_needs_bool_and_complete_links(self):
        self.good()
        write(self.root, ".github/ISSUE_TEMPLATE/config.yml", "blank_issues_enabled: nope\ncontact_links:\n  - name: N\n")
        failures = "\n".join(crf.check_templates(self.root))
        self.assertIn("blank_issues_enabled", failures)
        self.assertIn("url", failures)
        self.assertIn("about", failures)

    def test_pr_template_needs_checkbox(self):
        self.good()
        write(self.root, ".github/PULL_REQUEST_TEMPLATE.md", "## What\n")
        self.assertEqual(1, len(crf.check_templates(self.root)))

    def test_missing_everything_fails(self):
        self.assertTrue(crf.check_templates(self.root))


class TextHygieneTest(TempRepo):
    def run_on(self, text, name="CONTRIBUTING.md"):
        path = write(self.root, name, text)
        return crf.check_text_hygiene(self.root, [path])

    def test_clean_passes(self):
        self.assertEqual([], self.run_on("Plain English text.\n"))

    def test_each_forbidden_kind_is_reported_with_line_and_no_match_text(self):
        cases = [
            "mail a@example.com now",
            "see /Users/someone/x",
            "Phase 168 did it",
            "plan 2 did it",
            "DOCS-04",
            "in .planning/",
            "GSD flow",
            "Co-Authored-By: X",
        ]
        for case in cases:
            failures = self.run_on("ok\n" + case + "\n")
            self.assertEqual(1, len(failures), case)
            self.assertIn("CONTRIBUTING.md:2", failures[0])
            self.assertNotIn("a@example.com", failures[0])

    def test_security_needs_advisory_link_and_no_address(self):
        good = "Report at https://github.com/o/r/security/advisories/new\n"
        self.assertEqual([], self.run_on(good, "SECURITY.md"))
        self.assertEqual(1, len(self.run_on("Report privately.\n", "SECURITY.md")))

    def test_missing_path_is_skipped(self):
        self.assertEqual([], crf.check_text_hygiene(self.root, [os.path.join(self.root, "none.md")]))


class MainTest(TempRepo):
    def test_failure_returns_1(self):
        self.assertEqual(1, crf.main(["files", self.root]))

    def test_success_returns_0(self):
        write(self.root, "a/Main.kt", "package a\n")
        self.assertEqual(0, crf.main(["headers", self.root]))

    def test_license_without_reference_returns_1(self):
        write(self.root, "LICENSE", APACHE)
        self.assertEqual(1, crf.main(["license", self.root]))

    def test_license_with_reference_returns_0(self):
        write(self.root, "LICENSE", APACHE)
        ref = write(self.root, "ref.txt", APACHE)
        self.assertEqual(0, crf.main(["license", self.root, "--reference", ref]))

    def test_unknown_check_returns_2(self):
        self.assertEqual(2, crf.main(["bogus", self.root]))


if __name__ == "__main__":
    unittest.main()
