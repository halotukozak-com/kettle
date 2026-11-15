import importlib.util
import io
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("release_version", os.path.join(HERE, "release_version.py"))
release_version = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release_version)


class VersionFromTagTest(unittest.TestCase):
    def test_accepts_release_tag(self):
        self.assertEqual(release_version.version_from_tag("v1.0.0"), "1.0.0")

    def test_accepts_prerelease_tags(self):
        self.assertEqual(release_version.version_from_tag("v1.2.3-rc.1"), "1.2.3-rc.1")
        self.assertEqual(release_version.version_from_tag("v0.28.0-beta.2"), "0.28.0-beta.2")

    def test_rejects_malformed_tags(self):
        for tag in [
            "1.0.0",
            "v1",
            "v1.0",
            "v01.0.0",
            "v1.0.0-SNAPSHOT",
            "v1.0.0+build",
            "",
            "vfoo",
            "refs/tags/v1.0.0",
        ]:
            with self.subTest(tag=tag):
                with self.assertRaises(ValueError):
                    release_version.version_from_tag(tag)


class IsPrereleaseTest(unittest.TestCase):
    def test_release_is_not_prerelease(self):
        self.assertFalse(release_version.is_prerelease("1.0.0"))

    def test_suffix_is_prerelease(self):
        self.assertTrue(release_version.is_prerelease("1.0.0-rc.1"))


class CliTest(unittest.TestCase):
    def run_cli(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = release_version.main(argv)
        return code, out.getvalue(), err.getvalue()

    def test_prints_version(self):
        self.assertEqual(self.run_cli(["v1.0.0"]), (0, "1.0.0\n", ""))

    def test_rejects_with_one_stderr_line(self):
        code, out, err = self.run_cli(["1.0.0"])
        self.assertEqual(code, 1)
        self.assertEqual(out, "")
        self.assertEqual(len(err.strip().splitlines()), 1)

    def test_is_prerelease_flag(self):
        self.assertEqual(self.run_cli(["--is-prerelease", "v1.0.0-rc.1"]), (0, "true\n", ""))
        self.assertEqual(self.run_cli(["--is-prerelease", "v1.0.0"]), (0, "false\n", ""))


if __name__ == "__main__":
    unittest.main()
