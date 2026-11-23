import glob
import importlib.util
import io
import os
import re
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(os.path.dirname(HERE))
spec = importlib.util.spec_from_file_location("select_tests", os.path.join(HERE, "select_tests.py"))
select_tests = importlib.util.module_from_spec(spec)
spec.loader.exec_module(select_tests)

GIT = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false"]

TEST_JOBS = ["test-kt", "test-plugin", "test-rest", "test-gradle-plugin"]
ALL_JOBS = ["lint", "build", "test-kt", "test-plugin", "test-rest", "test-gradle-plugin", "showcase", "test-launchers"]


def pr(*paths):
    return select_tests.select("pull_request", list(paths))


def selected(jobs):
    return sorted(key for key, value in jobs.items() if value)


def everything():
    return {key: key != "test-launchers" for key in ALL_JOBS + ["collect-reports"]}


def everything_with_launchers():
    return {key: True for key in ALL_JOBS + ["collect-reports"]}


DEFERRED_ON_PUSH = ["test-kt", "test-gradle-plugin"]


def push_flags():
    return {key: key not in DEFERRED_ON_PUSH for key in ALL_JOBS + ["collect-reports"]}


class GlobTest(unittest.TestCase):
    def matches(self, glob_pattern, path):
        return re.fullmatch(select_tests.glob_to_regex(glob_pattern), path) is not None

    def test_double_star_crosses_directories(self):
        self.assertTrue(self.matches("kettle-model/**", "kettle-model/src/main/A.kt"))

    def test_prefix_is_not_a_sibling_directory(self):
        self.assertFalse(self.matches("kettle-model/**", "kettle-model-x/a"))

    def test_single_star_stops_at_slash(self):
        self.assertFalse(self.matches("*.md", "docs/a.md"))
        self.assertTrue(self.matches("*.md", "a.md"))

    def test_leading_double_star_segment_is_optional(self):
        self.assertTrue(self.matches("**/*.md", "a.md"))
        self.assertTrue(self.matches("**/*.md", "docs/a.md"))

    def test_dots_are_literal(self):
        self.assertFalse(self.matches("gradle.properties", "gradleXproperties"))


class EventTest(unittest.TestCase):
    def test_every_event_but_pull_request_and_push_selects_everything(self):
        for event in ["schedule", "workflow_dispatch", "merge_group", ""]:
            with self.subTest(event=event):
                self.assertEqual(select_tests.select(event, ["docs/a.md"]), everything_with_launchers())

    def test_push_selects_everything_except_the_groups_deferred_to_the_nightly(self):
        for paths in [["docs/a.md"], ["kettle-gradle-plugin/src/main/G.kt"], ["build.gradle.kts"], []]:
            with self.subTest(paths=paths):
                flags = select_tests.select("push", paths)
                self.assertEqual(flags, push_flags())
                self.assertFalse(flags["test-kt"])
                self.assertFalse(flags["test-gradle-plugin"])
                for job in ["lint", "build", "test-plugin", "test-rest", "showcase", "test-launchers"]:
                    self.assertTrue(flags[job], job)

    def test_push_collects_reports_from_the_two_producers_that_run(self):
        self.assertTrue(select_tests.select("push", [])["collect-reports"])

    def test_push_reason_names_the_deferred_groups(self):
        _, reason = select_tests.explain("push", [])
        self.assertEqual(reason, "event push runs everything except test-kt, test-gradle-plugin, deferred to the nightly")

    def test_schedule_and_dispatch_still_run_the_deferred_groups(self):
        for event in ["schedule", "workflow_dispatch"]:
            with self.subTest(event=event):
                flags = select_tests.select(event, [])
                self.assertTrue(flags["test-kt"])
                self.assertTrue(flags["test-gradle-plugin"])
                self.assertTrue(flags["collect-reports"])

    def test_reason_names_the_event(self):
        _, reason = select_tests.explain("schedule", ["docs/a.md"])
        self.assertEqual(reason, "event schedule runs everything")


class RuleTableTest(unittest.TestCase):
    ROWS = [
        ("kettle-consumer-support/src/main/X.kt", ["test-rest", "test-gradle-plugin", "showcase"]),
        ("kettle-compiler-plugin/src/test/kotlin/T.kt", ["test-plugin", "test-kt"]),
        ("kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/x/expected.check", ["test-plugin", "test-kt"]),
        ("kettle-compiler-plugin/src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md", ["test-plugin", "test-kt"]),
        (
            "kettle-compiler-plugin/src/main/kotlin/P.kt",
            ["test-plugin", "test-kt", "test-gradle-plugin", "showcase"],
        ),
        ("kettle-gradle-plugin/src/test/kotlin/T.kt", ["test-gradle-plugin"]),
        ("kettle-gradle-plugin/src/main/kotlin/G.kt", ["test-gradle-plugin", "showcase"]),
        ("kettle-sbt-plugin/build.sbt", ["test-gradle-plugin", "test-launchers"]),
        ("kettle-mill-plugin/build.mill", ["test-gradle-plugin", "test-launchers"]),
        ("kettle-testkit/src/test/kotlin/T.kt", ["test-rest"]),
        ("kettle-testkit/src/test/resources/consumerFixtures/x/README.md", ["test-rest"]),
        ("kettle-testkit/src/coreFixture/kotlin/F.kt", TEST_JOBS),
        ("kettle-testkit/src/main/kotlin/M.kt", TEST_JOBS),
        ("kettle-coroutines-runtime/src/main/A.kt", ["test-rest"]),
        ("kettle-runtime/src/main/A.scala", ["test-plugin", "test-kt", "test-rest"]),
        ("kettle-runtime-reflect/src/main/A.scala", ["test-plugin", "test-kt", "test-rest"]),
        ("kettle-model/README.md", TEST_JOBS + ["showcase"]),
        ("kettle-model/src/test/kotlin/T.kt", ["test-rest"]),
        ("kettle-mapper/src/test/kotlin/T.kt", ["test-rest"]),
        ("kettle-metadata-frontend/src/test/resources/x/expected.check", ["test-rest"]),
        ("kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/a/Sub.scala", ["test-rest"]),
        ("kettle-consumer/src/test/kotlin/T.kt", ["test-rest"]),
        ("kettle-util/src/test/kotlin/T.kt", ["test-rest"]),
        ("kettle-mapper/src/testFixtures/kotlin/F.kt", TEST_JOBS + ["showcase"]),
        ("kettle-tasty-emitter/src/mutableObjectFixture/kotlin/F.kt", TEST_JOBS + ["showcase"]),
        ("kettle-mapper/src/main/A.kt", TEST_JOBS + ["showcase"]),
        ("kettle-consumer/src/main/A.kt", TEST_JOBS + ["showcase"]),
        ("examples/feature-showcase/x", ["showcase"]),
        ("examples/feature-showcase/README.md", ["showcase"]),
        ("docs/COMPATIBILITY.md", []),
        ("README.md", []),
        (".gitignore", []),
        ("renovate.json", []),
        (".planning/x.md", []),
    ]

    def test_rows(self):
        for path, expected in self.ROWS:
            with self.subTest(path=path):
                jobs = pr(path)
                for job in TEST_JOBS + ["showcase", "test-launchers"]:
                    self.assertEqual(jobs[job], job in expected, f"{job} for {path}")
                self.assertTrue(jobs["lint"])
                self.assertEqual(jobs["build"], bool(expected))

    def test_lint_only_builds_nothing(self):
        jobs = pr(".planning/x.md")
        self.assertFalse(jobs["build"])
        self.assertFalse(jobs["collect-reports"])

    def test_markdown_in_test_resources_is_not_lint_only(self):
        self.assertTrue(pr("kettle-compiler-plugin/src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md")["build"])


class BuildReadFilesTest(unittest.TestCase):
    """Files the build reads (jar packaging, ktlint, scalafmt, detekt) must not be classified as irrelevant."""

    def test_files_read_by_the_build_select_everything(self):
        for path in [
            "LICENSE",
            "LICENSE.txt",
            "NOTICE",
            ".editorconfig",
            ".scalafmt.conf",
            "config/detekt/detekt.yml",
            "config/detekt/ratchet.json",
            "config/ktlint/baseline.xml",
        ]:
            with self.subTest(path=path):
                self.assertEqual(pr(path), everything())


class SafetyRuleTest(unittest.TestCase):
    def test_build_infrastructure_selects_everything(self):
        paths = [
            "buildSrc/src/Foo.kt",
            "gradle/libs.versions.toml",
            "gradle/wrapper/gradle-wrapper.properties",
            "gradle.properties",
            "settings.gradle.kts",
            "build.gradle.kts",
            ".github/workflows/ci.yml",
            ".github/scripts/select_tests.py",
            "kettle-util/src/main/X.kt",
            "kettle-model/build.gradle.kts",
            "kettle-testkit/build.gradle.kts",
            "scripts/any-script.sh",
        ]
        for path in paths:
            with self.subTest(path=path):
                self.assertEqual(pr(path), everything())

    def test_reason_names_the_rule_and_the_path(self):
        _, reason = select_tests.explain("pull_request", ["buildSrc/src/Foo.kt"])
        self.assertEqual(reason, "rule buildSrc/** matches everything for buildSrc/src/Foo.kt")


class UnmappedTest(unittest.TestCase):
    def test_unmapped_paths_select_everything(self):
        for path in ["brand-new-dir/file.txt", "kettle-newmodule/src/A.kt", "Makefile", "docs2/a.md", "kettle-newmodule/README.md"]:
            with self.subTest(path=path):
                jobs, reason = select_tests.explain("pull_request", [path])
                self.assertEqual(jobs, everything())
                self.assertEqual(reason, f"unmapped path {path}")


class UnionTest(unittest.TestCase):
    def test_union_of_mapped_paths(self):
        jobs = pr("docs/a.md", "kettle-coroutines-runtime/src/A.kt")
        self.assertEqual(selected(jobs), ["build", "lint", "test-rest"])

    def test_one_unmapped_path_flips_to_everything(self):
        self.assertEqual(pr("docs/a.md", "kettle-coroutines-runtime/src/A.kt", "Makefile"), everything())

    def test_union_of_two_modules(self):
        jobs = pr("kettle-coroutines-runtime/src/A.kt", "kettle-compiler-plugin/src/test/kotlin/T.kt")
        self.assertEqual(selected(jobs), ["build", "lint", "test-kt", "test-plugin", "test-rest"])

    def test_empty_list_selects_everything(self):
        jobs, reason = select_tests.explain("pull_request", [])
        self.assertEqual(jobs, everything())
        self.assertEqual(reason, "no changed paths")

    def test_reason_counts_rules(self):
        _, reason = select_tests.explain("pull_request", ["docs/a.md", "docs/b.md", "kettle-coroutines-runtime/x"])
        self.assertEqual(reason, "selected by 2 rules")

    def test_paths_are_normalised(self):
        self.assertEqual(
            select_tests.select("pull_request", ["./docs/a.md", "  ", "docs\\b.md"]),
            pr("docs/a.md"),
        )


class LauncherJobTest(unittest.TestCase):
    """The external-launcher tests run on a pull request only when it touches the sbt or Mill plugin."""

    def test_plugin_modules_select_the_launcher_job(self):
        for path in ["kettle-sbt-plugin/src/main/scala/A.scala", "kettle-mill-plugin/src/Kettle.scala"]:
            with self.subTest(path=path):
                self.assertTrue(pr(path)["test-launchers"])
                self.assertTrue(pr(path)["build"])

    def test_launcher_job_is_selected_by_nothing_else(self):
        for path in [
            "kettle-gradle-plugin/src/main/kotlin/G.kt",
            "kettle-gradle-plugin/src/test/kotlin/T.kt",
            "kettle-compiler-plugin/src/main/kotlin/P.kt",
            "kettle-model/src/main/A.kt",
            "examples/feature-showcase/x",
            "docs/a.md",
        ]:
            with self.subTest(path=path):
                self.assertFalse(pr(path)["test-launchers"])

    def test_safety_rules_do_not_pull_in_the_launcher_job(self):
        for path in [".github/workflows/ci.yml", "gradle.properties", "kettle-unknown/x"]:
            with self.subTest(path=path):
                self.assertFalse(pr(path)["test-launchers"])

    def test_launcher_job_joins_a_union(self):
        self.assertEqual(
            selected(pr("kettle-sbt-plugin/build.sbt", "kettle-coroutines-runtime/x")),
            ["build", "lint", "test-gradle-plugin", "test-launchers", "test-rest"],
        )

    def test_launcher_job_does_not_feed_collect_reports(self):
        self.assertFalse(pr("kettle-sbt-plugin/build.sbt")["collect-reports"])

    def test_other_events_run_the_launcher_job(self):
        for event in ["push", "schedule", "workflow_dispatch"]:
            with self.subTest(event=event):
                self.assertTrue(select_tests.select(event, ["docs/a.md"])["test-launchers"])

    def test_pull_requests_that_select_everything_still_leave_the_launcher_job_out(self):
        self.assertFalse(pr("build.gradle.kts")["test-launchers"])


class PrefetchInputsTest(unittest.TestCase):
    """What the launcher job downloads is an input of that job, so changing it must run the job on a pull request."""

    PREFETCH_PATHS = [
        ".github/actions/sbt-prefetch/action.yml",
        ".github/tool-pins/sbt.tsv",
        ".github/actions/scala-cli-prefetch/action.yml",
        ".github/tool-pins/scala-cli.tsv",
        ".github/scripts/prefetch_pins.py",
        ".github/scripts/test_prefetch_pins.py",
        ".github/scripts/run_without_network.sh",
        ".github/scripts/test_run_without_network.py",
    ]

    def test_prefetch_paths_select_the_launcher_job_and_everything_else_workflow_changes_select(self):
        for path in self.PREFETCH_PATHS:
            with self.subTest(path=path):
                self.assertEqual(pr(path), everything_with_launchers())

    def test_other_workflow_files_still_leave_the_launcher_job_out(self):
        self.assertEqual(pr(".github/workflows/lint-only-thing.yml"), everything())

    def test_a_prefetch_path_next_to_a_workflow_change_keeps_the_launcher_job(self):
        self.assertEqual(pr(".github/workflows/ci.yml", ".github/tool-pins/sbt.tsv"), everything_with_launchers())
        self.assertEqual(pr(".github/tool-pins/sbt.tsv", ".github/workflows/ci.yml"), everything_with_launchers())

    def test_reason_for_a_prefetch_path_names_the_rule(self):
        _, reason = select_tests.explain("pull_request", [".github/tool-pins/sbt.tsv"])
        self.assertEqual(reason, "selected by 1 rules")


class DerivedFlagsTest(unittest.TestCase):
    def test_build_follows_test_and_showcase_jobs(self):
        self.assertTrue(pr("examples/x")["build"])
        self.assertTrue(pr("kettle-coroutines-runtime/x")["build"])
        self.assertFalse(pr("docs/a.md")["build"])

    def test_lint_is_always_selected(self):
        self.assertTrue(pr("docs/a.md")["lint"])

    def test_collect_reports_needs_all_four_report_producers(self):
        self.assertFalse(pr("kettle-compiler-plugin/src/test/kotlin/T.kt")["collect-reports"])
        self.assertFalse(pr("kettle-testkit/src/test/kotlin/T.kt")["collect-reports"])
        self.assertTrue(pr("kettle-testkit/src/main/kotlin/M.kt")["collect-reports"])

    def test_key_order(self):
        self.assertEqual(list(pr("docs/a.md")), ALL_JOBS + ["collect-reports"])


def git(repo, *args):
    result = subprocess.run(GIT + ["-C", repo, *args], capture_output=True, text=True, check=True)
    return result.stdout.strip()


def commit_file(repo, name, content):
    full = os.path.join(repo, name)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as handle:
        handle.write(content)
    git(repo, "add", name)
    git(repo, "commit", "-m", f"add {name}")
    return git(repo, "rev-parse", "HEAD")


class CliTest(unittest.TestCase):
    def run_main(self, *argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = select_tests.main(list(argv))
        return code, out.getvalue(), err.getvalue()

    def temp_dir(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        return directory.name

    def paths_file(self, text):
        path = os.path.join(self.temp_dir(), "paths.txt")
        with open(path, "w") as handle:
            handle.write(text)
        return path

    def test_paths_file_prints_key_value_lines(self):
        code, out, _ = self.run_main("--event", "pull_request", "--paths-file", self.paths_file("docs/a.md\n\n"))
        self.assertEqual(code, 0)
        lines = out.splitlines()
        self.assertEqual(lines[0], "lint=true")
        self.assertIn("build=false", lines)
        self.assertIn("showcase=false", lines)
        self.assertIn("collect-reports=false", lines)
        self.assertTrue(lines[-1].startswith("reason="))

    def test_push_event_defers_two_groups(self):
        code, out, _ = self.run_main("--event", "push", "--paths-file", os.devnull)
        self.assertEqual(code, 0)
        self.assertIn("test-rest=true", out.splitlines())
        self.assertIn("test-kt=false", out.splitlines())
        self.assertIn("test-gradle-plugin=false", out.splitlines())
        self.assertIn("reason=event push runs everything except test-kt, test-gradle-plugin, deferred to the nightly", out.splitlines())

    def test_missing_paths_file_fails(self):
        code, _, err = self.run_main("--event", "pull_request", "--paths-file", os.path.join(self.temp_dir(), "none"))
        self.assertNotEqual(code, 0)
        self.assertTrue(err)

    def test_git_range_lists_changed_files(self):
        repo = self.temp_dir()
        subprocess.run(["git", "init", "-q", repo], check=True)
        first = commit_file(repo, "README.md", "one")
        second = commit_file(repo, "kettle-coroutines-runtime/src/A.kt", "two")
        previous = os.getcwd()
        os.chdir(repo)
        self.addCleanup(os.chdir, previous)
        code, out, _ = self.run_main("--event", "pull_request", "--git-range", f"{first}...{second}")
        self.assertEqual(code, 0)
        self.assertIn("test-rest=true", out.splitlines())
        self.assertIn("test-plugin=false", out.splitlines())

    def test_bad_git_range_fails(self):
        repo = self.temp_dir()
        subprocess.run(["git", "init", "-q", repo], check=True)
        commit_file(repo, "README.md", "one")
        previous = os.getcwd()
        os.chdir(repo)
        self.addCleanup(os.chdir, previous)
        code, out, err = self.run_main("--event", "pull_request", "--git-range", "nope...alsonope")
        self.assertNotEqual(code, 0)
        self.assertEqual(out, "")
        self.assertTrue(err)


PRODUCTION_EDGE = re.compile(
    r'^\s*(?:implementation|api|compileOnly|runtimeOnly|testFixturesApi)\(\s*project\("(:kettle-[a-z-]+)"\)\s*\)',
    re.MULTILINE,
)
PLUGIN_MAIN_DEPS = re.compile(r"fun DependencyHandler\.kettlePluginMainDeps.*?\n\}", re.DOTALL)
QUOTED_MODULE = re.compile(r'":(kettle-[a-z-]+)"')

# Reason a table row may omit a job the production closure suggests; none today.
EXEMPT: dict[tuple[str, str], str] = {}


def production_edges(module_dir):
    with open(os.path.join(module_dir, "build.gradle.kts")) as handle:
        text = handle.read()
    edges = {name.removeprefix(":") for name in PRODUCTION_EDGE.findall(text)}
    plugin_deps = PLUGIN_MAIN_DEPS.search(text)
    if plugin_deps:
        edges.update(QUOTED_MODULE.findall(plugin_deps.group(0)))
    if "kettleConsumerTool()" in text:
        edges.add("kettle-consumer")
    return edges


def reverse_closure(module, edges):
    def reaches(start, seen):
        for dependency in edges[start]:
            if dependency not in seen:
                seen.add(dependency)
                reaches(dependency, seen)
        return seen

    return {other for other in edges if other == module or module in reaches(other, set())}


def required_jobs(module, edges):
    dependents = reverse_closure(module, edges)
    jobs = set()
    if "kettle-compiler-plugin" in dependents:
        jobs.add("test-plugin")
    if "kettle-gradle-plugin" in dependents:
        jobs.add("test-gradle-plugin")
    if dependents - {"kettle-compiler-plugin", "kettle-gradle-plugin"}:
        jobs.add("test-rest")
    return jobs


@unittest.skipUnless(
    glob.glob(os.path.join(REPO_ROOT, "kettle-*", "build.gradle.kts")),
    "no kettle-*/build.gradle.kts in this checkout",
)
class ClosureDriftTest(unittest.TestCase):
    """Recomputes which test jobs a production change in each module reaches and checks the rule table covers them.

    Only edges written as project(":kettle-x") in implementation, api, compileOnly, runtimeOnly and testFixturesApi
    count, plus the compiler-plugin's shared main dependency list and kettleConsumerTool(). Test-only edges and the
    fixture-jar edges written as project(mapOf(...)) are invisible here; the explicit rule rows cover those.
    """

    @classmethod
    def setUpClass(cls):
        cls.edges = {}
        for build_file in sorted(glob.glob(os.path.join(REPO_ROOT, "kettle-*", "build.gradle.kts"))):
            module_dir = os.path.dirname(build_file)
            try:
                cls.edges[os.path.basename(module_dir)] = production_edges(module_dir)
            except OSError:
                continue

    def test_edges_were_parsed(self):
        self.assertTrue(any(self.edges.values()))

    def test_rules_cover_the_production_closure(self):
        for module in sorted(self.edges):
            with self.subTest(module=module):
                jobs = pr(f"{module}/src/main/X.kt")
                for job in sorted(required_jobs(module, self.edges)):
                    if (module, job) not in EXEMPT:
                        self.assertTrue(jobs[job], f"{module} reaches {job} but the rule table omits it")

    def test_reverse_closure_follows_chains(self):
        edges = {"a": set(), "b": {"a"}, "c": {"b"}, "d": set()}
        self.assertEqual(reverse_closure("a", edges), {"a", "b", "c"})
        self.assertEqual(reverse_closure("d", edges), {"d"})


if __name__ == "__main__":
    unittest.main()
