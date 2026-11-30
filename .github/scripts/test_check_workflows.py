import io
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

import check_workflows

WORKFLOWS = Path(__file__).resolve().parents[1] / "workflows"
SHA = "a" * 40


def workflow(job_body, publishing_header=True, trigger="pull_request"):
    header = "permissions:\n  contents: read\n" if publishing_header else ""
    return f"name: X\non:\n  {trigger}:\n{header}jobs:\n{job_body}"


def problems(text, name="release.yml", publishing=False):
    return check_workflows.check(name, text, publishing)


class RunnerAndSecretScope(unittest.TestCase):
    def test_secret_on_self_hosted_job_is_a_problem(self):
        text = workflow(
            "  publish:\n    runs-on: self-hosted\n    steps:\n      - run: echo\n        env:\n          K: ${{ secrets.PGP_PRIVATE_KEY }}\n"
        )
        self.assertTrue(any("self-hosted" in p and ":publish:" in p for p in problems(text)))

    def test_environment_on_self_hosted_expression_is_a_problem(self):
        text = workflow(
            "  publish:\n    runs-on: ${{ vars.R || 'self-hosted' }}\n    environment: release\n    steps:\n      - run: echo\n"
        )
        self.assertTrue(any("self-hosted" in p for p in problems(text)))

    def test_secret_on_hosted_publish_job_is_clean(self):
        text = workflow(
            "  publish:\n    runs-on: ubuntu-latest\n    environment: release\n    steps:\n      - run: echo\n        env:\n          K: ${{ secrets.PGP_PRIVATE_KEY }}\n"
        )
        self.assertEqual([], problems(text))

    def test_self_hosted_job_without_secrets_is_clean(self):
        text = workflow("  gate:\n    runs-on: self-hosted\n    steps:\n      - run: echo\n")
        self.assertEqual([], problems(text))

    def test_secret_in_a_job_not_named_publish_is_a_problem(self):
        text = workflow(
            "  build:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo\n        env:\n          K: ${{ secrets.X }}\n"
        )
        self.assertTrue(any(":build:" in p and "publish" in p for p in problems(text)))

    def test_secret_in_a_comment_is_ignored(self):
        text = workflow("  build:\n    runs-on: ubuntu-latest\n    steps:\n      # never use secrets.X here\n      - run: echo\n")
        self.assertEqual([], problems(text))

    def test_secret_in_top_level_env_is_a_problem(self):
        text = "name: X\non: push\npermissions:\n  contents: read\nenv:\n  K: ${{ secrets.X }}\njobs:\n  publish:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo\n"
        self.assertTrue(problems(text))

    def test_pull_request_target_is_a_problem(self):
        text = workflow("  build:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo\n", trigger="pull_request_target")
        self.assertTrue(any("pull_request_target" in p for p in problems(text)))

    def test_pull_request_target_in_a_comment_is_ignored(self):
        text = "# not pull_request_target\n" + workflow("  build:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo\n")
        self.assertEqual([], problems(text))


class PublishingOnlyRules(unittest.TestCase):
    TAGGED = "  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n"
    PINNED = f"  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@{SHA} # v4\n"

    def test_unpinned_uses_is_a_problem_in_a_publishing_file(self):
        found = problems(workflow(self.TAGGED), publishing=True)
        self.assertTrue(any("actions/checkout@v4" in p for p in found))

    def test_sha_pinned_uses_is_clean(self):
        self.assertEqual([], problems(workflow(self.PINNED), publishing=True))

    def test_local_action_is_clean(self):
        text = workflow("  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: ./.github/actions/x\n")
        self.assertEqual([], problems(text, publishing=True))

    def test_unpinned_uses_outside_the_list_is_clean(self):
        self.assertEqual([], problems(workflow(self.TAGGED)))

    def test_missing_permissions_is_a_problem_in_a_publishing_file(self):
        text = workflow(self.PINNED, publishing_header=False)
        self.assertTrue(any("permissions" in p for p in problems(text, publishing=True)))

    def test_missing_permissions_outside_the_list_is_clean(self):
        self.assertEqual([], problems(workflow(self.PINNED, publishing_header=False)))

    def test_job_level_permissions_do_not_count_as_workflow_level(self):
        text = workflow(
            "  build:\n    runs-on: ubuntu-latest\n    permissions:\n      contents: read\n    steps:\n      - run: echo\n",
            publishing_header=False,
        )
        self.assertTrue(any("permissions" in p for p in problems(text, publishing=True)))


class CurrentWorkflows(unittest.TestCase):
    def test_existing_workflows_are_clean_without_a_publishing_list(self):
        for name in ("ci.yml", "scala-nightly.yml"):
            with self.subTest(name=name):
                self.assertEqual([], problems((WORKFLOWS / name).read_text(encoding="utf-8"), name=name))

    def test_ci_named_as_publishing_would_fail_pinning_and_permissions(self):
        found = problems((WORKFLOWS / "ci.yml").read_text(encoding="utf-8"), name="ci.yml", publishing=True)
        self.assertTrue(any("permissions" in p for p in found))
        self.assertTrue(any("40-character" in p for p in found))


class CommandLine(unittest.TestCase):
    def run_main(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            try:
                code = check_workflows.main(argv)
            except SystemExit as exit_:
                code = exit_.code
        return code, out.getvalue(), err.getvalue()

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        directory = Path(self.tmp.name) / ".github" / "workflows"
        directory.mkdir(parents=True)
        body = "  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n"
        self.release = directory / "release.yml"
        self.other = directory / "other.yml"
        self.release.write_text(workflow(body, publishing_header=False))
        self.other.write_text(workflow(body, publishing_header=False))

    def test_comma_separated_equals_repeated(self):
        files = [str(self.release), str(self.other)]
        comma = self.run_main(["--publishing", "release.yml,other.yml", *files])
        repeated = self.run_main(["--publishing", "release.yml", "--publishing", "other.yml", *files])
        self.assertEqual(1, comma[0])
        self.assertEqual(comma, repeated)

    def test_publishing_matches_by_basename_only(self):
        code, _, err = self.run_main(["--publishing", "release.yml", str(self.release), str(self.other)])
        self.assertEqual(1, code)
        self.assertIn("release.yml", err)
        self.assertNotIn("other.yml", err)

    def test_clean_files_exit_zero(self):
        self.assertEqual(0, self.run_main([str(self.release), str(self.other)])[0])

    def test_no_files_is_a_usage_error(self):
        self.assertEqual(2, self.run_main([])[0])
        self.assertEqual(2, self.run_main(["--publishing", "release.yml"])[0])

    def test_findings_are_printed_as_file_job_problem(self):
        _, _, err = self.run_main(["--publishing", "release.yml", str(self.release)])
        self.assertRegex(err, r"release\.yml:build: ")


if __name__ == "__main__":
    unittest.main()
