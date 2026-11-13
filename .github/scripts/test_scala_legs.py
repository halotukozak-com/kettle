import importlib.util
import io
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("scala_legs", os.path.join(HERE, "scala_legs.py"))
scala_legs = importlib.util.module_from_spec(spec)
spec.loader.exec_module(scala_legs)


def props(push="3.3.9,3.9.0,next", nonblocking="next", lts="3.9.0", latest="3.9.0"):
    return {
        "kettleScalaPushLegs": push,
        "kettleScalaNonBlockingLegs": nonblocking,
        "kettleScalaLtsVersion": lts,
        "kettleScalaLatestVersion": latest,
    }


def metadata(*versions):
    items = "".join(f"<version>{v}</version>" for v in versions)
    return f"<metadata><versioning><latest>9.9.9</latest><versions>{items}</versions></versioning></metadata>"


class ValidateTest(unittest.TestCase):
    def test_accepts_well_formed(self):
        self.assertEqual(scala_legs.validate(props()), [])

    def test_accepts_empty_nonblocking(self):
        self.assertEqual(scala_legs.validate(props(nonblocking="")), [])

    def assert_rejected(self, expected_fragment, **kwargs):
        errors = scala_legs.validate(props(**kwargs))
        self.assertTrue(errors, "expected errors")
        self.assertTrue(any(expected_fragment in e for e in errors), errors)

    def test_rejects_empty_list(self):
        self.assert_rejected("kettleScalaPushLegs", push="")

    def test_rejects_floor_not_first(self):
        self.assert_rejected("3.3", push="3.9.0,3.3.9,next")

    def test_rejects_no_floor(self):
        self.assert_rejected("3.3", push="3.9.0,next")

    def test_rejects_duplicate(self):
        self.assert_rejected("duplicate", push="3.3.9,3.9.0,3.9.0")

    def test_rejects_rc(self):
        self.assert_rejected("3.9.0-RC1", push="3.3.9,3.9.0,3.9.0-RC1")

    def test_rejects_nightly(self):
        token = "3.9.0-RC1-bin-20261109-19119ba-NIGHTLY"
        self.assert_rejected(token, push=f"3.3.9,3.9.0,{token}")

    def test_rejects_whitespace(self):
        self.assert_rejected("3.9.0 ", push="3.3.9,3.9.0 ,next")

    def test_rejects_two_next(self):
        self.assert_rejected("next", push="3.3.9,3.9.0,next,next")

    def test_rejects_lts_not_in_legs(self):
        self.assert_rejected("kettleScalaLtsVersion", lts="3.8.0")

    def test_rejects_latest_not_in_legs(self):
        self.assert_rejected("kettleScalaLatestVersion", latest="3.8.0")

    def test_rejects_nonblocking_unknown(self):
        self.assert_rejected("3.7.0", nonblocking="3.7.0")

    def test_rejects_nonblocking_floor(self):
        self.assert_rejected("3.3.9", nonblocking="3.3.9")

    def test_rejects_nonblocking_lts(self):
        self.assert_rejected("3.9.0", nonblocking="3.9.0")

    def test_rejects_missing_key(self):
        values = props()
        del values["kettleScalaNonBlockingLegs"]
        errors = scala_legs.validate(values)
        self.assertTrue(any("kettleScalaNonBlockingLegs" in e for e in errors), errors)


class VersionOrderTest(unittest.TestCase):
    def test_ordering(self):
        ordered = ["3.10.1-RC2", "3.10.1", "3.10.2-RC1", "3.11.0-RC1", "3.11.0"]
        self.assertEqual(sorted(reversed(ordered), key=scala_legs.version_key), ordered)


class PickNextTest(unittest.TestCase):
    def test_picks_newest_above_lts_line(self):
        xml = metadata("3.9.0", "3.9.1", "3.10.1-RC2", "3.10.1", "3.10.2-RC1",
                       "3.10.2-RC1-bin-20261109-19119ba-NIGHTLY", "3.3.9")
        self.assertEqual(scala_legs.pick_next(xml, "3.9.0"), "3.10.2-RC1")

    def test_prefers_final_over_rc(self):
        xml = metadata("3.10.1-RC2", "3.10.1")
        self.assertEqual(scala_legs.pick_next(xml, "3.9.0"), "3.10.1")

    def test_ignores_same_line_patches(self):
        self.assertIsNone(scala_legs.pick_next(metadata("3.9.0", "3.9.5"), "3.9.0"))

    def test_ignores_nightlies_and_bin(self):
        xml = metadata("3.11.0-RC1-bin-20261109-19119ba-NIGHTLY", "3.11.0-bin-20261109-x")
        self.assertIsNone(scala_legs.pick_next(xml, "3.9.0"))


class PickNightlyTest(unittest.TestCase):
    XML = metadata(
        "3.10.2-RC1-bin-20261105-aaaaaaa-NIGHTLY",
        "3.3.10-bin-20261101-bbbbbbb-NIGHTLY",
        "3.9.1-bin-20261108-ccccccc-NIGHTLY",
        "3.3.10-bin-20261107-ddddddd-NIGHTLY",
        "3.10.2-RC1-bin-20261109-eeeeeee-NIGHTLY",
        "3.9.1-bin-20261102-fffffff-NIGHTLY",
        "3.9.0",
    )

    def test_line_3_3(self):
        self.assertEqual(scala_legs.pick_nightly(self.XML, "nightly-3.3"),
                         "3.3.10-bin-20261107-ddddddd-NIGHTLY")

    def test_line_3_9(self):
        self.assertEqual(scala_legs.pick_nightly(self.XML, "nightly-3.9"),
                         "3.9.1-bin-20261108-ccccccc-NIGHTLY")

    def test_main(self):
        self.assertEqual(scala_legs.pick_nightly(self.XML, "nightly-main"),
                         "3.10.2-RC1-bin-20261109-eeeeeee-NIGHTLY")

    def test_none_when_line_missing(self):
        self.assertIsNone(scala_legs.pick_nightly(metadata("3.9.0"), "nightly-3.3"))


class CliTest(unittest.TestCase):
    def write_props(self, values):
        handle = tempfile.NamedTemporaryFile("w", suffix=".properties", delete=False)
        self.addCleanup(os.unlink, handle.name)
        handle.write("# comment\n" + "".join(f"{k}={v}\n" for k, v in values.items()))
        handle.close()
        return handle.name

    def run_cli(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = scala_legs.main(argv)
        return code, out.getvalue(), err.getvalue()

    def test_validate_ok(self):
        code, out, _ = self.run_cli(["--properties", self.write_props(props()), "validate"])
        self.assertEqual((code, out.strip()), (0, "OK"))

    def test_validate_error(self):
        path = self.write_props(props(push="3.9.0,next"))
        code, _, err = self.run_cli(["--properties", path, "validate"])
        self.assertEqual(code, 1)
        self.assertIn("ERROR:", err)

    def test_matrix(self):
        path = self.write_props(props())
        code, out, _ = self.run_cli(["--properties", path, "--next-override", "3.10.1", "matrix"])
        self.assertEqual(code, 0)
        self.assertEqual(out.splitlines(), [
            'scala3-versions=["3.3.9", "3.9.0", "3.10.1"]',
            'primary-versions=["3.9.0"]',
            'nonblocking-versions=["3.10.1"]',
            "floor-version=3.3.9",
            "next-version=3.10.1",
        ])

    def test_matrix_drops_duplicate_next(self):
        path = self.write_props(props())
        code, out, err = self.run_cli(["--properties", path, "--next-override", "3.9.0", "matrix"])
        self.assertEqual(code, 0)
        self.assertIn('scala3-versions=["3.3.9", "3.9.0"]', out)
        self.assertIn("nonblocking-versions=[]", out)
        self.assertIn("next-version=\n", out)
        self.assertIn("next", err)

    def test_matrix_next_none(self):
        path = self.write_props(props())
        code, out, _ = self.run_cli(["--properties", path, "--next-override", "none", "matrix"])
        self.assertEqual(code, 0)
        self.assertIn('scala3-versions=["3.3.9", "3.9.0"]', out)

    def test_matrix_rejects_invalid(self):
        path = self.write_props(props(push="3.9.0,next"))
        code, _, _ = self.run_cli(["--properties", path, "--next-override", "none", "matrix"])
        self.assertEqual(code, 1)

    def test_matrix_rejects_unsafe_override(self):
        path = self.write_props(props())
        code, _, _ = self.run_cli(["--properties", path, "--next-override", "3.10.1; rm -rf", "matrix"])
        self.assertEqual(code, 1)

    def test_resolve_nightly_override(self):
        path = self.write_props(props())
        version = "3.3.10-bin-20261107-ddddddd-NIGHTLY"
        code, out, _ = self.run_cli(["--properties", path, "--nightly-override", version,
                                     "resolve", "nightly-3.3"])
        self.assertEqual((code, out.strip()), (0, version))

    def test_resolve_next_override(self):
        path = self.write_props(props())
        code, out, _ = self.run_cli(["--properties", path, "--next-override", "3.10.1", "resolve", "next"])
        self.assertEqual((code, out.strip()), (0, "3.10.1"))

    def test_resolve_next_none_fails(self):
        path = self.write_props(props())
        code, _, err = self.run_cli(["--properties", path, "--next-override", "none", "resolve", "next"])
        self.assertEqual(code, 1)
        self.assertTrue(err)

    def with_fetch(self, fake):
        original = scala_legs.fetch
        scala_legs.fetch = fake
        self.addCleanup(setattr, scala_legs, "fetch", original)

    def test_matrix_fails_loudly_when_every_metadata_source_is_unreachable(self):
        def unreachable(url):
            raise OSError("HTTP Error 429: Too Many Requests")

        self.with_fetch(unreachable)
        code, out, err = self.run_cli(["--properties", self.write_props(props()), "matrix"])
        self.assertEqual(code, 1)
        self.assertEqual(out, "")
        self.assertIn("429", err)

    def test_matrix_uses_the_next_metadata_source_when_the_first_is_rate_limited(self):
        calls = []

        def second_source_works(url):
            calls.append(url)
            if len(calls) == 1:
                raise OSError("HTTP Error 429: Too Many Requests")
            return metadata("3.9.0", "3.10.1")

        self.with_fetch(second_source_works)
        code, out, _ = self.run_cli(["--properties", self.write_props(props()), "matrix"])
        self.assertEqual(code, 0)
        self.assertIn('scala3-versions=["3.3.9", "3.9.0", "3.10.1"]', out)
        self.assertEqual(len(set(calls)), 2)

    def test_matrix_omits_next_quietly_only_when_metadata_has_no_newer_release(self):
        self.with_fetch(lambda url: metadata("3.3.9", "3.9.0"))
        code, out, err = self.run_cli(["--properties", self.write_props(props()), "matrix"])
        self.assertEqual(code, 0)
        self.assertIn('scala3-versions=["3.3.9", "3.9.0"]', out)
        self.assertIn("leg omitted", err)

    def test_compat_versions(self):
        path = self.write_props(props(push="3.3.9,3.9.0,next", lts="3.9.0", latest="3.9.0"))
        code, out, _ = self.run_cli(["--properties", path, "compat-versions"])
        self.assertEqual((code, out.split()), (0, ["3.3.9", "3.9.0"]))


if __name__ == "__main__":
    unittest.main()
