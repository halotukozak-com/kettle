import re
import subprocess
import unittest
from pathlib import Path

WORKFLOW = Path(__file__).resolve().parents[1] / "workflows" / "ci.yml"
SUITE_JOBS = ["test-kt", "test-plugin", "test-rest", "test-gradle-plugin", "showcase"]
LEG_EXPRESSION = (
    "${{ fromJson(github.event_name != 'pull_request' && needs.matrix.outputs.scala3-versions"
    " || needs.matrix.outputs.primary-versions) }}"
)


def job_block(text, name):
    match = re.search(rf"^  {re.escape(name)}:\n(.*?)(?=^  [a-z][\w-]*:\n|\Z)", text, re.S | re.M)
    return match.group(1)


class SuiteJobLegParity(unittest.TestCase):
    def setUp(self):
        self.text = WORKFLOW.read_text(encoding="utf-8")

    def test_every_suite_job_fans_out_over_the_same_legs(self):
        for name in SUITE_JOBS:
            with self.subTest(job=name):
                self.assertIn(f"scala3-version: {LEG_EXPRESSION}", job_block(self.text, name))

    def test_every_suite_job_honours_the_non_blocking_legs(self):
        for name in SUITE_JOBS:
            with self.subTest(job=name):
                self.assertIn("nonblocking-versions", job_block(self.text, name))

    def test_next_leg_blocks(self):
        properties = (WORKFLOW.parents[2] / "gradle.properties").read_text(encoding="utf-8")
        self.assertRegex(properties, r"(?m)^kettleScalaNonBlockingLegs=$")


class DraftPullRequestSkip(unittest.TestCase):
    DRAFT_GUARD = "if: ${{ github.event.pull_request.draft != true }}"

    def setUp(self):
        self.text = WORKFLOW.read_text(encoding="utf-8")

    def test_pull_request_trigger_includes_ready_for_review(self):
        self.assertRegex(
            self.text,
            r"(?m)^  pull_request:\n    types: \[ opened, synchronize, reopened, ready_for_review \]\n    paths:",
        )

    def test_root_jobs_skip_draft_pull_requests(self):
        for name in ["matrix", "lint", "detekt"]:
            with self.subTest(job=name):
                self.assertIn(self.DRAFT_GUARD, job_block(self.text, name))

    def test_collect_reports_requires_a_successful_matrix(self):
        self.assertIn("needs.matrix.result == 'success'", job_block(self.text, "collect-reports"))


class DetektWiring(unittest.TestCase):
    def setUp(self):
        self.text = WORKFLOW.read_text(encoding="utf-8")
        self.root = WORKFLOW.parents[2]

    def test_detekt_runs_in_its_own_job(self):
        block = job_block(self.text, "detekt")
        self.assertEqual(block.count("./gradlew detektMain detektTest detektTestFixtures detektRedPathCheck"), 1)
        self.assertIn("primary-versions", block)

    def test_detekt_is_not_a_lint_step(self):
        self.assertNotIn("detekt", job_block(self.text, "lint"))

    def test_check_does_not_reach_detekt(self):
        result = subprocess.run(
            ["./gradlew", "check", "--dry-run", "--console=plain", "-q"],
            cwd=self.root, capture_output=True, text=True, check=True,
        )
        reached = [line for line in result.stdout.splitlines() if re.search(r":detekt\w*\b", line)]
        self.assertEqual(reached, [])

    def test_detekt_config_exists(self):
        self.assertTrue((self.root / "config" / "detekt" / "detekt.yml").is_file())

    def test_red_path_fixture_is_outside_the_real_source_sets(self):
        fixture = self.root / "config" / "detekt" / "fixtures" / "RedPath.kt"
        self.assertIn("!!", fixture.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
