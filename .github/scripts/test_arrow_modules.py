import importlib.util
import io
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout
from datetime import datetime, timezone

HERE = os.path.dirname(os.path.abspath(__file__))
FIXTURES = os.path.join(HERE, "fixtures", "arrow-modules")
spec = importlib.util.spec_from_file_location("arrow_modules", os.path.join(HERE, "arrow_modules.py"))
arrow_modules = importlib.util.module_from_spec(spec)
spec.loader.exec_module(arrow_modules)

NOW = datetime(2026, 11, 15, tzinfo=timezone.utc)
TOO_EARLY = datetime(2026, 11, 1, tzinfo=timezone.utc)


class MemorySource:
    def __init__(self, files):
        self.files = files

    def get(self, path):
        return self.files.get(path)


def metadata(release):
    return f"<metadata><versioning><release>{release}</release></versioning></metadata>"


def pom_response(last_modified):
    return arrow_modules.Response("<project/>", last_modified)


class PickReleaseTest(unittest.TestCase):
    def setUp(self):
        self.source = arrow_modules.FixtureSource(FIXTURES)

    def test_picks_release_old_enough(self):
        self.assertEqual(arrow_modules.pick_release(self.source, NOW), "2.3.0")

    def test_refuses_release_younger_than_two_weeks(self):
        with self.assertRaisesRegex(ValueError, "2.3.0.*14 days"):
            arrow_modules.pick_release(self.source, TOO_EARLY)

    def test_refuses_prerelease_versions(self):
        for version in ["2.4.0-alpha.1", "2.4.0-RC", "2.4.0-rc.1", "2.4.0-beta.2"]:
            source = MemorySource({"arrow-core/maven-metadata.xml": arrow_modules.Response(metadata(version), None)})
            with self.assertRaisesRegex(ValueError, "stable"):
                arrow_modules.pick_release(source, NOW)

    def test_fails_when_metadata_is_missing(self):
        with self.assertRaisesRegex(ValueError, "maven-metadata.xml"):
            arrow_modules.pick_release(MemorySource({}), NOW)

    def test_fails_when_pom_has_no_last_modified(self):
        source = MemorySource(
            {
                "arrow-core/maven-metadata.xml": arrow_modules.Response(metadata("2.4.0"), None),
                "arrow-core/2.4.0/arrow-core-2.4.0.pom": pom_response(None),
            }
        )
        with self.assertRaisesRegex(ValueError, "Last-Modified"):
            arrow_modules.pick_release(source, NOW)


class PlatformFilterTest(unittest.TestCase):
    def test_drops_platform_artifacts(self):
        for name in [
            "arrow-core-android",
            "arrow-core-androidnativearm32",
            "arrow-core-iosarm64",
            "arrow-core-iossimulatorarm64",
            "arrow-core-js",
            "arrow-core-linuxx64",
            "arrow-core-macosarm64",
            "arrow-core-mingwx64",
            "arrow-core-tvosx64",
            "arrow-core-wasm-js",
            "arrow-core-wasm-wasi",
            "arrow-core-watchosdevicearm64",
            "suspendapp-ktor-linuxarm64",
        ]:
            self.assertTrue(arrow_modules.is_platform_artifact(name), name)

    def test_keeps_module_names_that_only_look_similar(self):
        for name in [
            "arrow-core",
            "arrow-core-high-arity",
            "arrow-core-jackson",
            "arrow-optics-reflect",
            "arrow-fx-coroutines",
            "arrow-core-jvm",
        ]:
            self.assertFalse(arrow_modules.is_platform_artifact(name), name)


class ListingTest(unittest.TestCase):
    def test_lists_directories_without_platform_artifacts(self):
        names = arrow_modules.list_candidate_artifacts(arrow_modules.FixtureSource(FIXTURES))
        self.assertIn("arrow-core", names)
        self.assertIn("arrow-core-jvm", names)
        self.assertIn("arrow-core-high-arity", names)
        self.assertNotIn("arrow-core-iosarm64", names)
        self.assertNotIn("arrow-core-high-arity-wasm-js", names)
        self.assertNotIn("..", names)


class ClassifyTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source = arrow_modules.FixtureSource(FIXTURES)
        cls.entries = {entry.artifact: entry for entry in arrow_modules.generate_entries(source, "2.3.0")}

    def test_multiplatform_module_is_kmp_candidate(self):
        self.assertEqual(self.entries["arrow-core"].kind, "kmp")
        self.assertEqual(self.entries["arrow-core"].status, "candidate")
        self.assertEqual(self.entries["arrow-core-high-arity"].kind, "kmp")

    def test_jvm_artifact_of_multiplatform_module_is_not_listed(self):
        self.assertNotIn("arrow-core-jvm", self.entries)
        self.assertNotIn("arrow-core-high-arity-jvm", self.entries)

    def test_plain_jar_is_jvm_only_candidate(self):
        self.assertEqual(self.entries["arrow-core-retrofit"].kind, "jvm-only")
        self.assertEqual(self.entries["arrow-core-retrofit"].status, "candidate")

    def test_bom_is_excluded(self):
        self.assertEqual(self.entries["arrow-stack"].status, "excluded:bom")

    def test_version_catalog_is_excluded(self):
        self.assertEqual(self.entries["arrow-version-catalog"].status, "excluded:catalog")

    def test_compiler_plugins_are_excluded(self):
        self.assertEqual(self.entries["arrow-optics-ksp-plugin"].status, "excluded:ksp-plugin")
        self.assertEqual(self.entries["arrow-optics-compiler-plugin"].status, "excluded:compiler-plugin")

    def test_artifacts_without_a_pom_at_the_release_are_skipped(self):
        self.assertNotIn("analysis", self.entries)
        self.assertNotIn("arrow-core-data", self.entries)

    def test_entries_are_sorted_by_name(self):
        names = list(self.entries)
        self.assertEqual(names, sorted(names))


class RenderTest(unittest.TestCase):
    def test_file_starts_with_the_release_and_has_one_line_per_coordinate(self):
        entries = arrow_modules.generate_entries(arrow_modules.FixtureSource(FIXTURES), "2.3.0")
        lines = arrow_modules.render("2.3.0", entries).splitlines()
        self.assertEqual(lines[0], "release 2.3.0")
        self.assertEqual(len(lines), 1 + len(entries))
        self.assertIn("arrow-core kmp candidate", lines)
        self.assertIn("arrow-stack pom excluded:bom", lines)


class FetchErrorTest(unittest.TestCase):
    def test_http_source_reports_url_and_status(self):
        error = arrow_modules.FetchError("https://example.invalid/x", 503)
        self.assertIn("https://example.invalid/x", str(error))
        self.assertIn("503", str(error))

    def test_cli_fails_with_message_instead_of_guessing(self):
        stderr = io.StringIO()
        with redirect_stderr(stderr), redirect_stdout(io.StringIO()):
            code = arrow_modules.main(["pick-release", "--fixtures-dir", os.path.join(FIXTURES, "missing")])
        self.assertEqual(code, 1)
        self.assertIn("ERROR", stderr.getvalue())


if __name__ == "__main__":
    unittest.main()
