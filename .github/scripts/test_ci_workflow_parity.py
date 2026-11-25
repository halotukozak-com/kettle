import re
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

    def test_detekt_job_runs_the_baseline_ratchet_after_detekt(self):
        block = job_block(self.text, "detekt")
        self.assertEqual(block.count("python3 -I .github/scripts/check_detekt_ratchet.py"), 1)
        self.assertLess(block.index("./gradlew detektMain"), block.index("check_detekt_ratchet.py"))

    def test_detekt_is_not_a_lint_step(self):
        self.assertNotIn("detekt", job_block(self.text, "lint"))

    def test_check_does_not_reach_detekt(self):
        build = (self.root / "build.gradle.kts").read_text(encoding="utf-8")
        self.assertRegex(
            build,
            r'(?s)name == "check".*?filterNot\s*\{[^}]*startsWith\("detekt"\)',
        )

    def test_detekt_config_exists(self):
        self.assertTrue((self.root / "config" / "detekt" / "detekt.yml").is_file())

    def test_red_path_fixture_is_outside_the_real_source_sets(self):
        fixture = self.root / "config" / "detekt" / "fixtures" / "RedPath.kt"
        self.assertIn("!!", fixture.read_text(encoding="utf-8"))


class PerJobGradleHome(unittest.TestCase):
    ACTION = "./.github/actions/gradle-home"
    MIRROR = "./.github/actions/maven-mirror"

    def setUp(self):
        self.root = WORKFLOW.parents[2]

    def workflows(self):
        return sorted((self.root / ".github" / "workflows").glob("*.yml"))

    def test_every_job_that_installs_the_mirror_first_isolates_the_gradle_home(self):
        for workflow in self.workflows():
            text = workflow.read_text(encoding="utf-8")
            jobs = re.split(r"(?m)^  (?=[a-z][\w-]*:\n)", text.split("\njobs:\n", 1)[1])
            for job in jobs:
                if self.MIRROR not in job:
                    continue
                with self.subTest(workflow=workflow.name, job=job.split(":", 1)[0]):
                    self.assertEqual(job.count(f"uses: {self.ACTION}"), 1)
                    self.assertLess(job.index(self.ACTION), job.index(self.MIRROR))

    def test_action_only_moves_the_home_on_self_hosted_runners(self):
        action = (self.root / ".github" / "actions" / "gradle-home" / "action.yml").read_text(encoding="utf-8")
        self.assertIn('"$RUNNER_ENVIRONMENT" = "self-hosted"', action)
        self.assertIn("GRADLE_USER_HOME=$RUNNER_TEMP/gradle-home", action)
        self.assertIn("GRADLE_RO_DEP_CACHE", action)


if __name__ == "__main__":
    unittest.main()
