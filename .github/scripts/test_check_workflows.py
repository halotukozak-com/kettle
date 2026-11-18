import importlib.util
import io
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("check_workflows", os.path.join(HERE, "check_workflows.py"))
check_workflows = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check_workflows)

WORKFLOWS = Path(HERE).parent / "workflows"
SHA = "a" * 40


def workflow(jobs, header="on: push\npermissions:\n  contents: read\n"):
    return header + "jobs:\n" + jobs


def check(text, name="release.yml", publishing=()):
    return check_workflows.check_text(name, text, set(publishing))


class RunnerSecretRules(unittest.TestCase):
    def test_secret_on_self_hosted_runner_is_a_problem(self):
        text = workflow("  publish:\n    runs-on: self-hosted\n    steps:\n      - run: echo ${{ secrets.TOKEN }}\n")
        self.assertTrue(any("self-hosted" in p for p in check(text)))

    def test_environment_on_self_hosted_runner_is_a_problem(self):
        text = workflow("  deploy:\n    runs-on: [ self-hosted, linux ]\n    environment: release\n    steps:\n      - run: ls\n")
        self.assertTrue(any("self-hosted" in p for p in check(text)))

    def test_self_hosted_fallback_expression_counts(self):
        text = workflow("  deploy:\n    runs-on: ${{ vars.X || 'self-hosted' }}\n    environment: release\n    steps:\n      - run: ls\n")
        self.assertTrue(any("self-hosted" in p for p in check(text)))

    def test_hosted_runner_with_secret_in_publish_is_clean(self):
        text = workflow("  publish:\n    runs-on: ubuntu-latest\n    environment: release\n    steps:\n      - run: echo ${{ secrets.TOKEN }}\n")
        self.assertEqual(check(text), [])

    def test_self_hosted_without_secrets_is_clean(self):
        text = workflow("  build:\n    runs-on: self-hosted\n    steps:\n      - run: ls\n")
        self.assertEqual(check(text), [])

    def test_comment_mentions_are_ignored(self):
        text = workflow("  build:\n    runs-on: self-hosted\n    steps:\n      # never use secrets.TOKEN here\n      - run: ls\n")
        self.assertEqual(check(text), [])

    def test_pull_request_target_is_a_problem(self):
        text = workflow(
            "  a:\n    runs-on: ubuntu-latest\n    steps:\n      - run: ls\n",
            header="on:\n  pull_request_target:\npermissions: {}\n",
        )
        self.assertTrue(any("pull_request_target" in p for p in check(text)))

    def test_secret_outside_publish_job_is_a_problem(self):
        text = workflow("  build:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo ${{ secrets.TOKEN }}\n")
        problems = check(text)
        self.assertTrue(any(p.startswith("release.yml:build:") and "secrets." in p for p in problems))

    def test_secret_in_publish_job_is_clean(self):
        text = workflow("  publish:\n    runs-on: ubuntu-latest\n    steps:\n      - run: echo ${{ secrets.TOKEN }}\n")
        self.assertEqual(check(text), [])


class PublishingOnlyRules(unittest.TestCase):
    JOB = "  a:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: {ref}\n"

    def test_tag_reference_in_publishing_file_is_a_problem(self):
        text = workflow(self.JOB.format(ref="actions/checkout@v4"))
        self.assertTrue(any("40-character" in p for p in check(text, publishing={"release.yml"})))

    def test_sha_pinned_reference_in_publishing_file_is_clean(self):
        text = workflow(self.JOB.format(ref=f"actions/checkout@{SHA}  # v4"))
        self.assertEqual(check(text, publishing={"release.yml"}), [])

    def test_local_action_needs_no_pin(self):
        text = workflow(self.JOB.format(ref="./.github/actions/x"))
        self.assertEqual(check(text, publishing={"release.yml"}), [])

    def test_tag_reference_outside_publishing_list_is_clean(self):
        text = workflow(self.JOB.format(ref="actions/checkout@v4"))
        self.assertEqual(check(text), [])

    def test_missing_permissions_in_publishing_file_is_a_problem(self):
        text = workflow(self.JOB.format(ref=f"actions/checkout@{SHA}"), header="on: push\n")
        self.assertTrue(any("permissions" in p for p in check(text, publishing={"release.yml"})))

    def test_job_level_permissions_do_not_satisfy_workflow_level(self):
        text = workflow(
            "  a:\n    runs-on: ubuntu-latest\n    permissions:\n      contents: read\n    steps:\n      - run: ls\n",
            header="on: push\n",
        )
        self.assertTrue(any("permissions" in p for p in check(text, publishing={"release.yml"})))

    def test_missing_permissions_outside_publishing_list_is_clean(self):
        text = workflow(self.JOB.format(ref="actions/checkout@v4"), header="on: push\n")
        self.assertEqual(check(text), [])


class ExistingWorkflows(unittest.TestCase):
    def read(self, name):
        return (WORKFLOWS / name).read_text(encoding="utf-8")

    def test_existing_workflows_are_clean_without_a_publishing_list(self):
        for name in ["ci.yml", "scala-nightly.yml", "external-tools.yml"]:
            with self.subTest(workflow=name):
                self.assertEqual(check(self.read(name), name=name), [])

    def test_naming_ci_as_publishing_fails_pinning_and_permissions(self):
        problems = check(self.read("ci.yml"), name="ci.yml", publishing={"ci.yml"})
        self.assertTrue(any("40-character" in p for p in problems))
        self.assertTrue(any("permissions" in p for p in problems))


class CommandLine(unittest.TestCase):
    def run_main(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            try:
                code = check_workflows.main(argv)
            except SystemExit as exit_:
                code = exit_.code
        return code, out.getvalue(), err.getvalue()

    def test_comma_separated_equals_repeated(self):
        comma = check_workflows.parse_args(["--publishing", "a.yml,b.yml", "x.yml"])
        repeated = check_workflows.parse_args(["--publishing", "a.yml", "--publishing", "b.yml", "x.yml"])
        self.assertEqual(comma.publishing, repeated.publishing)
        self.assertEqual(comma.publishing, {"a.yml", "b.yml"})
        self.assertEqual(comma.files, ["x.yml"])

    def test_path_matches_by_basename(self):
        self.assertTrue(check_workflows.is_publishing(".github/workflows/release.yml", {"release.yml"}))
        self.assertFalse(check_workflows.is_publishing(".github/workflows/ci.yml", {"release.yml"}))

    def test_empty_file_set_exits_non_zero(self):
        code, _, _ = self.run_main([])
        self.assertEqual(code, 2)
        code, _, _ = self.run_main(["--publishing", "release.yml"])
        self.assertEqual(code, 2)

    def test_findings_exit_one_and_clean_exits_zero(self):
        code, out, _ = self.run_main([str(WORKFLOWS / "ci.yml"), "--publishing", "ci.yml"])
        self.assertEqual(code, 1)
        self.assertIn("ci.yml:", out)
        code, _, _ = self.run_main([str(WORKFLOWS / "ci.yml")])
        self.assertEqual(code, 0)


if __name__ == "__main__":
    unittest.main()
