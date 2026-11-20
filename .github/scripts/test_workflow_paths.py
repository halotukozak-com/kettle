import importlib.util
import os
import re
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(os.path.dirname(HERE))
CI_YML = os.path.join(REPO_ROOT, ".github", "workflows", "ci.yml")
READ_LIST = os.path.join(HERE, "push_paths_read.txt")

spec = importlib.util.spec_from_file_location("select_tests", os.path.join(HERE, "select_tests.py"))
select_tests = importlib.util.module_from_spec(spec)
spec.loader.exec_module(select_tests)


def included(patterns, path):
    """GitHub evaluates `paths` in order: a later matching pattern overrides an earlier one, `!` excludes."""
    result = False
    for pattern in patterns:
        negated = pattern.startswith("!")
        glob = pattern[1:] if negated else pattern
        if re.fullmatch(select_tests.glob_to_regex(glob), path):
            result = not negated
    return result


def trigger_paths(text, event):
    """The flat `paths:` list of one event under `on:`; the lists hold one quoted pattern per line."""
    lines = text.splitlines()
    start = lines.index("on:")
    in_event = False
    in_paths = False
    patterns = []
    for line in lines[start + 1 :]:
        if line and not line.startswith(" "):
            break
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        indent = len(line) - len(line.lstrip())
        if indent == 2:
            in_event = stripped == f"{event}:"
            in_paths = False
        elif in_event and indent == 4:
            in_paths = stripped == "paths:"
        elif in_event and in_paths and indent >= 6:
            match = re.fullmatch(r"- '([^']+)'", stripped)
            if match:
                patterns.append(match.group(1))
    return patterns


def read_entries():
    with open(READ_LIST, encoding="utf-8") as handle:
        return [line.strip() for line in handle if line.strip() and not line.startswith("#")]


def representative(entry):
    """A concrete path the glob covers: `**` becomes `x/y`, `*` becomes `x`."""
    return entry.replace("**", "x/y").replace("*", "x")


def excluded_read_paths(patterns):
    return [(entry, representative(entry)) for entry in read_entries() if not included(patterns, representative(entry))]


class IncludedTest(unittest.TestCase):
    FILTER = ["**", "!**.md", "docs/COMPATIBILITY.md"]

    def test_later_pattern_overrides_earlier(self):
        self.assertTrue(included(self.FILTER, "docs/COMPATIBILITY.md"))
        self.assertTrue(included(self.FILTER, "src/A.kt"))
        self.assertFalse(included(self.FILTER, "README.md"))
        self.assertFalse(included(self.FILTER, "docs/x.md"))

    def test_star_stays_inside_a_segment(self):
        self.assertTrue(included(["examples/*/README.md"], "examples/a/README.md"))
        self.assertFalse(included(["examples/*/README.md"], "examples/a/b/README.md"))
        self.assertTrue(included(["examples/**/README.md"], "examples/a/b/README.md"))
        self.assertTrue(included(["examples/**/README.md"], "examples/README.md"))

    def test_double_star_crosses_directories(self):
        self.assertTrue(included(["docs/**"], "docs/guide/a.md"))
        self.assertTrue(included(["**", "!**.md"], "a.txt"))

    def test_negation_before_inclusion_is_overridden(self):
        self.assertTrue(included(["**", "!docs/**", "docs/a.txt"], "docs/a.txt"))
        self.assertFalse(included(["**", "docs/a.txt", "!docs/**"], "docs/a.txt"))

    def test_nothing_is_included_without_a_positive_pattern(self):
        self.assertFalse(included(["!**.md"], "a.txt"))


class TriggerPathsTest(unittest.TestCase):
    def test_parses_both_events_and_skips_comments(self):
        text = "on:\n  push:\n    branches: [ main ]\n    paths:\n      # note\n      - '**'\n      - '!**.md'\n  pull_request:\n    paths:\n      - 'a'\n  schedule:\n    - cron: 'x'\njobs:\n  j:\n    paths:\n      - 'z'\n"
        self.assertEqual(trigger_paths(text, "push"), ["**", "!**.md"])
        self.assertEqual(trigger_paths(text, "pull_request"), ["a"])


class ReadListGuardTest(unittest.TestCase):
    def test_read_list_has_entries(self):
        self.assertGreater(len(read_entries()), 10)

    def test_a_filter_that_excludes_a_read_path_is_caught(self):
        bad = ["**", "!**.md", "docs/COMPATIBILITY.md", "!examples/**"]
        self.assertIn("examples/feature-showcase/**", [entry for entry, _ in excluded_read_paths(bad)])

    def test_a_filter_that_skips_all_markdown_is_caught(self):
        names = [entry for entry, _ in excluded_read_paths(["**", "!**.md", "docs/COMPATIBILITY.md"])]
        self.assertIn("docs/guide/*.md", names)
        self.assertIn("examples/*/README.md", names)
        self.assertIn("kettle-compiler-plugin/src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md", names)

    def test_push_and_pull_request_filters_are_identical(self):
        with open(CI_YML, encoding="utf-8") as handle:
            text = handle.read()
        push = trigger_paths(text, "push")
        self.assertTrue(push)
        self.assertEqual(push, trigger_paths(text, "pull_request"))

    def test_no_read_path_is_excluded_by_the_workflow_filter(self):
        with open(CI_YML, encoding="utf-8") as handle:
            patterns = trigger_paths(handle.read(), "push")
        self.assertEqual(excluded_read_paths(patterns), [])

    def test_unread_files_stay_excluded(self):
        with open(CI_YML, encoding="utf-8") as handle:
            patterns = trigger_paths(handle.read(), "push")
        for path in ["README.md", "docs/README.md", "docs/contributing/ci.md", "renovate.json", ".gitignore"]:
            self.assertFalse(included(patterns, path), path)


if __name__ == "__main__":
    unittest.main()
