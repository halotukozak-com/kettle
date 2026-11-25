import importlib.util
import io
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout
from datetime import datetime, timezone
from email.utils import parsedate_to_datetime

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("arrow_modules", os.path.join(HERE, "arrow_modules.py"))
arrow_modules = importlib.util.module_from_spec(spec)
spec.loader.exec_module(arrow_modules)

NOW = datetime(2026, 11, 15, tzinfo=timezone.utc)
TOO_EARLY = datetime(2026, 11, 1, tzinfo=timezone.utc)
RELEASE_DATE = parsedate_to_datetime("Mon, 26 Oct 2026 11:07:48 GMT")


class MemorySource:
    def __init__(self, files):
        self.files = files

    def get(self, path):
        return self.files.get(path)


def metadata(release):
    return f"<metadata><versioning><release>{release}</release></versioning></metadata>"


def pom(packaging=None):
    element = f"<packaging>{packaging}</packaging>" if packaging else ""
    return f"<project>{element}</project>"


def response(body, last_modified=None):
    return arrow_modules.Response(body, last_modified)


def listing(*names):
    links = "".join(f'<a href="{name}/">{name}/</a>\n' for name in names)
    return response(f'<a href="../">../</a>\n{links}')


def release_source(release="2.3.0"):
    return MemorySource(
        {
            "arrow-core/maven-metadata.xml": response(metadata(release)),
            f"arrow-core/{release}/arrow-core-{release}.pom": response(pom(), RELEASE_DATE),
        }
    )


GROUP_ENTRIES = [
    "arrow-stack",
    "arrow-version-catalog",
    "arrow-core",
    "arrow-core-jvm",
    "arrow-core-iosarm64",
    "arrow-core-retrofit",
    "arrow-optics-ksp-plugin",
    "arrow-optics-compiler-plugin",
    "arrow-core-data",
]


def group_source():
    files = {
        "": listing(*GROUP_ENTRIES),
        "arrow-stack/2.3.0/arrow-stack-2.3.0.pom": response(pom("pom")),
        "arrow-version-catalog/2.3.0/arrow-version-catalog-2.3.0.pom": response(pom("toml")),
        "arrow-core/2.3.0/arrow-core-2.3.0.pom": response(pom()),
        "arrow-core-jvm/2.3.0/arrow-core-jvm-2.3.0.pom": response(pom()),
        "arrow-core-retrofit/2.3.0/arrow-core-retrofit-2.3.0.pom": response(pom("jar")),
        "arrow-optics-ksp-plugin/2.3.0/arrow-optics-ksp-plugin-2.3.0.pom": response(pom()),
        "arrow-optics-compiler-plugin/2.3.0/arrow-optics-compiler-plugin-2.3.0.pom": response(pom()),
    }
    return MemorySource(files)


class PickReleaseTest(unittest.TestCase):
    def test_picks_release_old_enough(self):
        self.assertEqual(arrow_modules.pick_release(release_source(), NOW), "2.3.0")

    def test_refuses_release_younger_than_two_weeks(self):
        with self.assertRaisesRegex(ValueError, "2.3.0.*14 days"):
            arrow_modules.pick_release(release_source(), TOO_EARLY)

    def test_refuses_prerelease_versions(self):
        for version in ["2.4.0-alpha.1", "2.4.0-RC", "2.4.0-rc.1", "2.4.0-beta.2"]:
            source = MemorySource({"arrow-core/maven-metadata.xml": response(metadata(version))})
            with self.assertRaisesRegex(ValueError, "stable"):
                arrow_modules.pick_release(source, NOW)

    def test_fails_when_metadata_is_missing(self):
        with self.assertRaisesRegex(ValueError, "maven-metadata.xml"):
            arrow_modules.pick_release(MemorySource({}), NOW)

    def test_fails_when_pom_has_no_last_modified(self):
        source = MemorySource(
            {
                "arrow-core/maven-metadata.xml": response(metadata("2.4.0")),
                "arrow-core/2.4.0/arrow-core-2.4.0.pom": response(pom()),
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
        names = arrow_modules.list_candidate_artifacts(group_source())
        self.assertIn("arrow-core", names)
        self.assertIn("arrow-core-jvm", names)
        self.assertNotIn("arrow-core-iosarm64", names)
        self.assertNotIn("..", names)


class ClassifyTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.entries = {entry.artifact: entry for entry in arrow_modules.generate_entries(group_source(), "2.3.0")}

    def test_multiplatform_module_is_kmp_candidate(self):
        self.assertEqual(self.entries["arrow-core"].kind, "kmp")
        self.assertEqual(self.entries["arrow-core"].status, "candidate")

    def test_jvm_artifact_of_multiplatform_module_is_not_listed(self):
        self.assertNotIn("arrow-core-jvm", self.entries)

    def test_plain_jar_is_jvm_only_candidate(self):
        self.assertEqual(self.entries["arrow-core-retrofit"].kind, "jvm-only")
        self.assertEqual(self.entries["arrow-core-retrofit"].status, "candidate")

    def test_bom_is_excluded(self):
        self.assertEqual(self.entries["arrow-stack"].status, "excluded:bom")

    def test_version_catalog_is_excluded(self):
        self.assertEqual(self.entries["arrow-version-catalog"].status, "excluded:catalog")

    def test_compiler_plugins_are_informational(self):
        self.assertEqual(self.entries["arrow-optics-ksp-plugin"].status, "informational:ksp-plugin")
        self.assertEqual(self.entries["arrow-optics-compiler-plugin"].status, "informational:compiler-plugin")

    def test_manual_exclusion_survives_regeneration(self):
        entry = arrow_modules.classify("arrow-optics-compose", "jar", True)
        self.assertEqual(entry.kind, "kmp")
        self.assertEqual(entry.status, "excluded:compose-runtime-not-on-maven-central")

    def test_every_manual_exclusion_has_a_reason(self):
        for artifact, reason in arrow_modules.MANUAL_EXCLUSIONS.items():
            self.assertTrue(reason, artifact)
            self.assertNotIn(" ", reason, artifact)

    def test_artifacts_without_a_pom_at_the_release_are_skipped(self):
        self.assertNotIn("arrow-core-data", self.entries)

    def test_entries_are_sorted_by_name(self):
        names = list(self.entries)
        self.assertEqual(names, sorted(names))


class RenderTest(unittest.TestCase):
    def test_file_starts_with_the_release_and_has_one_line_per_coordinate(self):
        entries = arrow_modules.generate_entries(group_source(), "2.3.0")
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
            code = arrow_modules.main(["pick-release"], MemorySource({}))
        self.assertEqual(code, 1)
        self.assertIn("ERROR", stderr.getvalue())


if __name__ == "__main__":
    unittest.main()
