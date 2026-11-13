import importlib.util
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("ci_timing", os.path.join(HERE, "ci_timing.py"))
ci_timing = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ci_timing)

SINCE = "2026-11-13T00:00:00Z"

PUSH_WALL = {"median": 25.0, "p90": 37.0}
PUSH_MINUTES = {"median": 23.0, "p90": 32.3}
PUSH_QUEUE = {"median": 2.0, "p90": 4.3}
PUSH_EXCLUDED = {"cancelled": 1, "not_finished": 0, "other_branch": 1}
PUSH_JOBS = {
    "build": {"n": 4, "duration": (5.5, 8.8), "queue": (1.5, 2.7), "runner": "self-hosted:ubuntu-1"},
    "test-plugin": {
        "n": 4,
        "duration": (17.5, 23.5),
        "queue": (3.0, 4.7),
        "runner": "self-hosted:ubuntu-2,ubuntu-3",
    },
}
PR_WALL = {"median": 25.0, "p90": 33.0}
PR_MINUTES = {"median": 14.0, "p90": 14.8}
PR_QUEUE = {"median": 4.5, "p90": 7.5}
PR_EXCLUDED = {"cancelled": 0, "not_finished": 1, "other_branch": 0}
PR_JOBS = {
    "build": {"n": 3, "duration": (9.0, 10.6), "queue": (2.0, 2.8), "runner": "self-hosted:ubuntu-1"},
    "lint": {
        "n": 3,
        "duration": (4.0, 4.8),
        "queue": (7.0, 7.8),
        "runner": "ubuntu-latest:GitHub Actions 1,GitHub Actions 2,GitHub Actions 3",
    },
}


def load_fixture(name):
    with open(os.path.join(HERE, "fixtures", name)) as f:
        return json.load(f)


def fixture_dump():
    return {"runs": load_fixture("ci_timing_runs.json"), "jobs": load_fixture("ci_timing_jobs.json")}


def fixture_summary():
    dump = fixture_dump()
    runs = ci_timing.filter_since(dump["runs"], SINCE)
    return ci_timing.summarize(runs, dump["jobs"])


class PercentileTest(unittest.TestCase):
    def test_empty_is_none(self):
        self.assertIsNone(ci_timing.percentile([], 50))

    def test_single_value(self):
        self.assertEqual(ci_timing.percentile([7], 90), 7)

    def test_median_interpolates(self):
        self.assertAlmostEqual(ci_timing.percentile([1, 2, 3, 4], 50), 2.5)

    def test_unsorted_input(self):
        self.assertAlmostEqual(ci_timing.percentile([4, 1, 3, 2], 50), 2.5)

    def test_p90_of_one_to_ten(self):
        self.assertAlmostEqual(ci_timing.percentile(list(range(1, 11)), 90), 9.1)


class TimestampTest(unittest.TestCase):
    def test_parse_is_aware(self):
        parsed = ci_timing.parse_timestamp("2026-11-13T17:09:11Z")
        self.assertIsNotNone(parsed.tzinfo)
        self.assertEqual((parsed.hour, parsed.minute, parsed.second), (17, 9, 11))

    def test_minutes_between(self):
        a = ci_timing.parse_timestamp("2026-11-13T10:00:00Z")
        b = ci_timing.parse_timestamp("2026-11-13T10:01:30Z")
        self.assertAlmostEqual(ci_timing.minutes_between(a, b), 1.5)

    def test_minutes_between_none(self):
        a = ci_timing.parse_timestamp("2026-11-13T10:00:00Z")
        self.assertIsNone(ci_timing.minutes_between(a, None))
        self.assertIsNone(ci_timing.minutes_between(None, a))


class RunRowTest(unittest.TestCase):
    def runs_by_id(self):
        return {run["databaseId"]: run for run in load_fixture("ci_timing_runs.json")}

    def test_completed_success_counts_wall(self):
        row = ci_timing.run_row(self.runs_by_id()[102])
        self.assertAlmostEqual(row["wall"], 30.0)
        self.assertIsNone(row["excluded"])

    def test_completed_failure_counts_wall(self):
        row = ci_timing.run_row(self.runs_by_id()[103])
        self.assertAlmostEqual(row["wall"], 10.0)
        self.assertIsNone(row["excluded"])

    def test_cancelled_is_excluded(self):
        row = ci_timing.run_row(self.runs_by_id()[105])
        self.assertIsNone(row["wall"])
        self.assertEqual(row["excluded"], "cancelled")

    def test_in_progress_is_excluded(self):
        row = ci_timing.run_row(self.runs_by_id()[204])
        self.assertIsNone(row["wall"])
        self.assertEqual(row["excluded"], "not_finished")


class JobRowTest(unittest.TestCase):
    def jobs_by_id(self):
        jobs = {}
        for run_jobs in load_fixture("ci_timing_jobs.json").values():
            for job in run_jobs:
                jobs[job["id"]] = job
        return jobs

    def test_duration_queue_and_runner(self):
        row = ci_timing.job_row(self.jobs_by_id()[1012])
        self.assertEqual(row["name"], "test-plugin")
        self.assertAlmostEqual(row["duration"], 15.0)
        self.assertAlmostEqual(row["queue"], 2.0)
        self.assertEqual(row["runner"], "self-hosted:ubuntu-2")
        self.assertTrue(row["ran"])

    def test_hosted_runner_string(self):
        row = ci_timing.job_row(self.jobs_by_id()[2011])
        self.assertEqual(row["runner"], "ubuntu-latest:GitHub Actions 1")

    def test_job_without_runner_did_not_run(self):
        row = ci_timing.job_row(self.jobs_by_id()[1033])
        self.assertFalse(row["ran"])
        self.assertIsNone(row["duration"])
        self.assertIsNone(row["queue"])

    def test_job_without_start_did_not_run(self):
        job = {
            "id": 1,
            "name": "x",
            "created_at": "2026-11-13T10:00:00Z",
            "started_at": None,
            "completed_at": "2026-11-13T10:05:00Z",
            "labels": ["self-hosted"],
            "runner_name": "ubuntu-1",
        }
        row = ci_timing.job_row(job)
        self.assertFalse(row["ran"])
        self.assertIsNone(row["duration"])
        self.assertIsNone(row["queue"])


class SummarizeTest(unittest.TestCase):
    def assert_stats(self, stats, expected):
        self.assertAlmostEqual(stats["median"], expected["median"])
        self.assertAlmostEqual(stats["p90"], expected["p90"])

    def assert_group(self, group, expected):
        wall, minutes, queue, excluded, jobs, runs, job_count, not_run, reruns = expected
        self.assert_stats(group["wall"], wall)
        self.assert_stats(group["minutes"], minutes)
        self.assert_stats(group["queue"], queue)
        self.assertEqual(group["excluded"], excluded)
        self.assertEqual(group["runs"], runs)
        self.assertEqual(group["jobs"], job_count)
        self.assertEqual(group["jobs_not_run"], not_run)
        self.assertEqual(group["reruns"], reruns)
        self.assertEqual(sorted(group["by_job"]), sorted(jobs))
        for name, want in jobs.items():
            row = group["by_job"][name]
            self.assertEqual(row["n"], want["n"])
            self.assertAlmostEqual(row["duration"]["median"], want["duration"][0])
            self.assertAlmostEqual(row["duration"]["p90"], want["duration"][1])
            self.assertAlmostEqual(row["queue"]["median"], want["queue"][0])
            self.assertAlmostEqual(row["queue"]["p90"], want["queue"][1])
            self.assertEqual(row["runner"], want["runner"])

    def test_push_group(self):
        expected = (PUSH_WALL, PUSH_MINUTES, PUSH_QUEUE, PUSH_EXCLUDED, PUSH_JOBS, 4, 8, 1, 0)
        self.assert_group(fixture_summary()["push"], expected)

    def test_pull_request_group(self):
        expected = (PR_WALL, PR_MINUTES, PR_QUEUE, PR_EXCLUDED, PR_JOBS, 3, 6, 0, 1)
        self.assert_group(fixture_summary()["pull_request"], expected)

    def test_since_drops_old_runs(self):
        runs = load_fixture("ci_timing_runs.json")
        kept = ci_timing.filter_since(runs, SINCE)
        self.assertEqual(len(runs) - len(kept), 1)
        self.assertNotIn(100, [run["databaseId"] for run in kept])

    def test_empty_group_has_no_statistics(self):
        summary = ci_timing.summarize([], {})
        self.assertEqual(summary["push"]["runs"], 0)
        self.assertIsNone(summary["push"]["wall"]["median"])

    def test_branch_selects_push_runs(self):
        dump = fixture_dump()
        runs = ci_timing.filter_since(dump["runs"], SINCE)
        summary = ci_timing.summarize(runs, dump["jobs"], branch="work")
        self.assertEqual(summary["push"]["runs"], 1)


class RenderTest(unittest.TestCase):
    HEADER = "| job | n | median min | p90 min | queue median | queue p90 | runner |"

    def test_one_table_per_event(self):
        text = ci_timing.render_markdown(fixture_summary())
        self.assertEqual(text.count(self.HEADER), 2)
        self.assertLess(text.index("push"), text.index("pull_request"))

    def test_rows_use_one_decimal(self):
        text = ci_timing.render_markdown(fixture_summary())
        self.assertIn("| build | 4 | 5.5 | 8.8 | 1.5 | 2.7 | self-hosted:ubuntu-1 |", text)
        self.assertIn("| test-plugin | 4 | 17.5 | 23.5 | 3.0 | 4.7 | self-hosted:ubuntu-2,ubuntu-3 |", text)

    def test_rows_sorted_by_name(self):
        text = ci_timing.render_markdown(fixture_summary())
        pr_part = text[text.index("pull_request") :]
        self.assertLess(pr_part.index("| build |"), pr_part.index("| lint |"))

    def test_states_sample_and_exclusions(self):
        text = ci_timing.render_markdown(fixture_summary())
        self.assertIn("4 runs", text)
        self.assertIn("1 cancelled", text)
        self.assertIn("1 other_branch", text)
        self.assertIn("1 reruns", text)
        self.assertIn("p90 is close to the maximum", text)

    def test_run_level_numbers_present(self):
        text = ci_timing.render_markdown(fixture_summary())
        self.assertIn("| run wall-clock | 25.0 | 37.0 |", text)
        self.assertIn("| runner-minutes per run | 23.0 | 32.3 |", text)

    def test_states_that_deltas_are_not_computed(self):
        text = ci_timing.render_markdown(fixture_summary())
        self.assertIn("not computed by this script", text)

    def test_json_rendering_round_trips(self):
        data = json.loads(ci_timing.render_json(fixture_summary()))
        self.assertEqual(data["push"]["runs"], 4)


class FetchTest(unittest.TestCase):
    def test_fetch_runs_argv_and_parse(self):
        calls = []

        def runner(argv):
            calls.append(argv)
            return json.dumps(load_fixture("ci_timing_runs.json"))

        runs = ci_timing.fetch_runs(runner, workflow="ci.yml", limit=7)
        self.assertEqual(len(runs), 11)
        argv = calls[0]
        self.assertEqual(argv[:3], ["gh", "run", "list"])
        self.assertTrue(argv[argv.index("--json") + 1].startswith("databaseId,"))
        self.assertEqual(argv[argv.index("--limit") + 1], "7")
        self.assertEqual(argv[argv.index("--workflow") + 1], "ci.yml")

    def test_fetch_jobs_argv_and_parse(self):
        calls = []
        lines = "\n".join(json.dumps(j) for j in load_fixture("ci_timing_jobs.json")["101"])

        def runner(argv):
            calls.append(argv)
            return lines

        jobs = ci_timing.fetch_jobs(runner, "101")
        self.assertEqual([j["name"] for j in jobs], ["build", "test-plugin"])
        self.assertTrue(any("actions/runs/101/jobs" in part for part in calls[0]))
        self.assertIn("--paginate", calls[0])

    def test_fetch_jobs_rejects_non_integer_id(self):
        def runner(argv):
            self.fail("runner must not be called")

        for bad in ("abc", "1; rm", "", "12/../x"):
            with self.assertRaises(ValueError):
                ci_timing.fetch_jobs(runner, bad)

    def test_fetch_run_rejects_non_integer_id(self):
        def runner(argv):
            self.fail("runner must not be called")

        with self.assertRaises(ValueError):
            ci_timing.fetch_run(runner, "x y")


class CliTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.dump = os.path.join(self.tmp.name, "dump.json")
        with open(self.dump, "w") as f:
            json.dump(fixture_dump(), f)

    def run_main(self, argv, **kwargs):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = ci_timing.main(argv, **kwargs)
        return code, out.getvalue(), err.getvalue()

    def test_markdown_from_dump(self):
        code, out, _ = self.run_main(["--input", self.dump, "--since", SINCE, "--format", "markdown"])
        self.assertEqual(code, 0)
        self.assertIn("| build | 4 | 5.5 | 8.8 | 1.5 | 2.7 | self-hosted:ubuntu-1 |", out)

    def test_since_changes_sample(self):
        _, with_old, _ = self.run_main(["--input", self.dump, "--format", "markdown"])
        _, without_old, _ = self.run_main(["--input", self.dump, "--since", SINCE, "--format", "markdown"])
        self.assertIn("5 runs", with_old)
        self.assertIn("4 runs", without_old)

    def test_event_filter(self):
        code, out, _ = self.run_main(
            ["--input", self.dump, "--since", SINCE, "--event", "pull_request", "--format", "markdown"]
        )
        self.assertEqual(code, 0)
        self.assertIn("pull_request", out)
        self.assertNotIn("### push", out)

    def test_json_format(self):
        code, out, _ = self.run_main(["--input", self.dump, "--since", SINCE, "--format", "json"])
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(out)["pull_request"]["runs"], 3)

    def test_missing_input_is_usage_error(self):
        code, _, _ = self.run_main(["--input", os.path.join(self.tmp.name, "nope.json")])
        self.assertEqual(code, 2)

    def test_directory_input_is_usage_error(self):
        code, _, _ = self.run_main(["--input", self.tmp.name])
        self.assertEqual(code, 2)

    def test_run_ids_are_fetched_and_dumped(self):
        calls = []
        by_id = {str(r["databaseId"]): r for r in load_fixture("ci_timing_runs.json")}
        jobs = load_fixture("ci_timing_jobs.json")

        def runner(argv):
            calls.append(argv)
            if argv[1] == "run" and argv[2] == "view":
                return json.dumps(by_id[argv[3]])
            run_id = next(part.split("/")[3] for part in argv if "actions/runs/" in part)
            return "\n".join(json.dumps(j) for j in jobs[run_id])

        out_dump = os.path.join(self.tmp.name, "out.json")
        code, out, _ = self.run_main(
            ["--run-id", "101", "--run-id", "201", "--dump", out_dump, "--format", "markdown"], runner=runner
        )
        self.assertEqual(code, 0)
        self.assertTrue(any(argv[:3] == ["gh", "run", "view"] for argv in calls))
        self.assertFalse(any(argv[:3] == ["gh", "run", "list"] for argv in calls))
        with open(out_dump) as f:
            written = json.load(f)
        self.assertEqual({r["event"] for r in written["runs"]}, {"push", "pull_request"})
        self.assertEqual(sorted(written["jobs"]), ["101", "201"])
        self.assertIn("1 runs", out)

    def test_input_never_calls_runner(self):
        def runner(argv):
            self.fail("no network with --input")

        code, _, _ = self.run_main(["--input", self.dump, "--since", SINCE], runner=runner)
        self.assertEqual(code, 0)


if __name__ == "__main__":
    unittest.main()
