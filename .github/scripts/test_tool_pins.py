import importlib.util
import os
import re
import unittest
from pathlib import Path

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = Path(HERE).resolve().parents[1]
PINS = REPO / ".github" / "tool-pins"


def load(name):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, f"{name}.py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


prefetch_pins = load("prefetch_pins")
scala_legs = load("scala_legs")

SCALA_LIBRARY = "org/scala-lang/scala3-library_3/{v}/scala3-library_3-{v}.pom"


def matrix_versions():
    values = scala_legs.parse_properties((REPO / "gradle.properties").read_text(encoding="utf-8"))
    legs = scala_legs.split_list(values["kettleScalaPushLegs"])
    return [leg for leg in legs if re.fullmatch(r"\d+\.\d+\.\d+", leg)]


def pinned_paths(manifest):
    _, entries = prefetch_pins.parse_manifest(PINS / f"{manifest}.tsv")
    return {path for path, _, _ in entries}


GRADLE_MANIFESTS = ("gradle-libs", "gradle-plugins")


def gradle_pinned_paths():
    return set().union(*(pinned_paths(manifest) for manifest in GRADLE_MANIFESTS))


class EveryMatrixLegIsPinned(unittest.TestCase):
    def test_matrix_is_not_empty(self):
        self.assertTrue(matrix_versions())

    def test_every_scala_leg_has_its_scala3_library_pom_pinned_for_mill_and_sbt(self):
        for manifest in ("mill", "sbt"):
            pinned = pinned_paths(manifest)
            for version in matrix_versions():
                with self.subTest(manifest=manifest, scala=version):
                    self.assertIn(SCALA_LIBRARY.format(v=version), pinned)

    def test_every_scala_leg_has_its_compiler_and_tasty_core_pinned_for_mill_and_sbt(self):
        for manifest in ("mill", "sbt"):
            pinned = pinned_paths(manifest)
            for version in matrix_versions():
                for artifact in ("scala3-compiler_3", "tasty-core_3"):
                    path = f"org/scala-lang/{artifact}/{version}/{artifact}-{version}.pom"
                    with self.subTest(manifest=manifest, scala=version, artifact=artifact):
                        self.assertIn(path, pinned)


class SbtTwoClosureIsPinned(unittest.TestCase):
    """The sbt 2 launcher tests resolve sbt 2.0.4 and the Scala 3.8.4 it runs on from the same seed as sbt 1."""

    def test_sbt_two_and_its_scala_runtime_are_pinned(self):
        pinned = pinned_paths("sbt")
        for path in (
            "org/scala-sbt/sbt/2.0.4/sbt-2.0.4.jar",
            "org/scala-sbt/sbt/2.0.4/sbt-2.0.4.pom",
            "org/scala-sbt/main_3/2.0.4/main_3-2.0.4.jar",
            "org/scala-lang/scala3-library_3/3.8.4/scala3-library_3-3.8.4.jar",
        ):
            with self.subTest(path=path):
                self.assertIn(path, pinned)


PROBE_TEST = (
    REPO / "kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/ScalaCliDerivedJarProbeTest.kt"
)
WORKFLOWS = REPO / ".github" / "workflows"
BLOOP_FRONTEND = "ch/epfl/scala/bloop-frontend_2.12/{v}/bloop-frontend_2.12-{v}.{ext}"


def scala_cli_header(name):
    lines = (PINS / "scala-cli.tsv").read_text(encoding="utf-8").splitlines()
    values = [line.split(":", 1)[1].strip() for line in lines if line.startswith(f"# {name}:")]
    return values[0] if values else None


def probe_arrow_version():
    return re.search(r'const val ARROW_VERSION = "([^"]+)"', PROBE_TEST.read_text(encoding="utf-8")).group(1)


def launcher_scala_versions():
    values = scala_legs.parse_properties((REPO / "gradle.properties").read_text(encoding="utf-8"))
    return sorted({values["kettleScalaLtsVersion"], values["kettleScalaLatestVersion"]})


class ScalaCliClosureIsPinned(unittest.TestCase):
    """The derived-jar probe starts scala-cli and its Bloop BSP server; neither may download anything at test time."""

    def test_the_manifest_exists_and_says_where_its_digests_came_from(self):
        self.assertTrue((PINS / "scala-cli.tsv").is_file())
        provenance, entries = prefetch_pins.parse_manifest(PINS / "scala-cli.tsv")
        self.assertTrue(provenance.startswith("mirror-served, NOT independent"))
        self.assertTrue(entries)

    def test_the_scala_cli_version_is_recorded_and_matches_every_workflow_that_prefetches_it(self):
        version = scala_cli_header("scala-cli")
        self.assertRegex(version or "", r"\d+\.\d+\.\d+")
        for workflow in ("ci.yml", "external-tools.yml"):
            text = (WORKFLOWS / workflow).read_text(encoding="utf-8")
            with self.subTest(workflow=workflow):
                self.assertRegex(text, rf"scala-cli-prefetch\n\s+with:\n\s+version: '{re.escape(version)}'")

    def test_the_installed_launcher_is_the_version_the_closure_was_measured_with(self):
        version = scala_cli_header("scala-cli")
        paths = pinned_paths("scala-cli-launcher")
        self.assertTrue(paths)
        for path in paths:
            with self.subTest(path=path):
                self.assertTrue(path.startswith(f"v{version}/"))

    def test_every_workflow_that_hands_scala_cli_to_the_tests_prefetches_its_closure(self):
        for workflow in WORKFLOWS.glob("*.yml"):
            text = workflow.read_text(encoding="utf-8")
            if "-PscalaCliLauncher" in text:
                with self.subTest(workflow=workflow.name):
                    self.assertIn("./.github/actions/scala-cli-prefetch", text)

    def test_the_bloop_server_scala_cli_starts_is_pinned_with_its_pom(self):
        pinned = pinned_paths("scala-cli")
        bloop = scala_cli_header("bloop")
        self.assertRegex(bloop or "", r"\d+\.\d+\.\d+")
        for ext in ("jar", "pom"):
            with self.subTest(ext=ext):
                self.assertIn(BLOOP_FRONTEND.format(v=bloop, ext=ext), pinned)

    def test_the_scala_compiler_scala_cli_runs_for_each_launcher_leg_is_pinned(self):
        pinned = pinned_paths("scala-cli")
        for version in launcher_scala_versions():
            for artifact in ("scala3-compiler_3", "scala3-library_3", "tasty-core_3", "scala3-sbt-bridge"):
                for ext in ("jar", "pom"):
                    path = f"org/scala-lang/{artifact}/{version}/{artifact}-{version}.{ext}"
                    with self.subTest(scala=version, path=path):
                        self.assertIn(path, pinned)

    def test_the_libraries_the_probe_resolves_are_pinned(self):
        pinned = pinned_paths("scala-cli")
        arrow = probe_arrow_version()
        for artifact in ("arrow-core-jvm", "arrow-fx-coroutines-jvm"):
            for ext in ("jar", "pom"):
                path = f"io/arrow-kt/{artifact}/{arrow}/{artifact}-{arrow}.{ext}"
                with self.subTest(path=path):
                    self.assertIn(path, pinned)

    def test_every_pinned_file_is_the_same_for_all_architectures(self):
        _, entries = prefetch_pins.parse_manifest(PINS / "scala-cli.tsv")
        self.assertEqual({arch for _, arch, _ in entries}, {"any"})

    def test_no_pin_names_a_file_the_repository_rewrites_in_place(self):
        for path in pinned_paths("scala-cli"):
            with self.subTest(path=path):
                self.assertNotIn("maven-metadata", path)
                self.assertNotIn("SNAPSHOT", path)


WRAPPERS = {
    "root": REPO / "gradle" / "wrapper" / "gradle-wrapper.properties",
    "showcase": REPO / "examples" / "feature-showcase" / "kotlin-lib" / "gradle" / "wrapper" / "gradle-wrapper.properties",
}
SETTINGS_FIXTURE = REPO / "kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/support/KettleSampleProject.kt"
FOOJAY_MARKER = (
    "org/gradle/toolchains/foojay-resolver-convention/org.gradle.toolchains.foojay-resolver-convention.gradle.plugin"
    "/{v}/org.gradle.toolchains.foojay-resolver-convention.gradle.plugin-{v}.pom"
)


def wrapper_properties(name):
    pairs = (line.split("=", 1) for line in WRAPPERS[name].read_text(encoding="utf-8").splitlines() if "=" in line)
    return {key: value for key, value in pairs}


class GradleDistributionsAreChecksummed(unittest.TestCase):
    """The wrapper verifies the zip itself, but only when the properties file carries the digest."""

    def test_every_wrapper_carries_a_sha256_for_the_zip_it_downloads(self):
        for name in WRAPPERS:
            properties = wrapper_properties(name)
            with self.subTest(wrapper=name):
                self.assertRegex(properties.get("distributionSha256Sum", ""), r"[0-9a-f]{64}")
                self.assertRegex(properties["distributionUrl"], r"/gradle-\d+\.\d+(\.\d+)?-bin\.zip$")

    def test_the_wrappers_do_not_add_a_retry(self):
        for name in WRAPPERS:
            properties = wrapper_properties(name)
            with self.subTest(wrapper=name):
                self.assertEqual(properties["retries"], "0")


class GradlePluginClosureIsPinned(unittest.TestCase):
    """Nested TestKit builds resolve their plugins from the seed; none of them may reach the plugin portal."""

    def test_the_manifests_exist_and_say_where_their_digests_came_from(self):
        for manifest in GRADLE_MANIFESTS:
            with self.subTest(manifest=manifest):
                self.assertTrue((PINS / f"{manifest}.tsv").is_file())
                provenance, entries = prefetch_pins.parse_manifest(PINS / f"{manifest}.tsv")
                self.assertTrue(provenance)
                self.assertTrue(entries)

    def test_the_mirror_served_manifest_says_it_is_not_independent(self):
        provenance, _ = prefetch_pins.parse_manifest(PINS / "gradle-libs.tsv")
        self.assertTrue(provenance.startswith("mirror-served, NOT independent"))

    def test_no_file_is_pinned_in_both_manifests_with_a_different_digest(self):
        digests = {}
        for manifest in GRADLE_MANIFESTS:
            _, entries = prefetch_pins.parse_manifest(PINS / f"{manifest}.tsv")
            for path, _, digest in entries:
                self.assertEqual(digests.setdefault(path, digest), digest, path)

    def test_the_foojay_resolver_the_sample_projects_apply_is_pinned_with_its_marker(self):
        version = re.search(
            r'foojay-resolver-convention"\) version "([^"]+)"', SETTINGS_FIXTURE.read_text(encoding="utf-8")
        ).group(1)
        self.assertIn(FOOJAY_MARKER.format(v=version), gradle_pinned_paths())

    def test_the_kotlin_plugin_marker_of_the_matrix_kotlin_version_is_pinned(self):
        values = scala_legs.parse_properties((REPO / "gradle.properties").read_text(encoding="utf-8"))
        version = values["kettleKotlinVersion"]
        marker = f"org/jetbrains/kotlin/jvm/org.jetbrains.kotlin.jvm.gradle.plugin/{version}/org.jetbrains.kotlin.jvm.gradle.plugin-{version}.pom"
        self.assertIn(marker, gradle_pinned_paths())

    def test_every_pinned_file_is_the_same_for_all_architectures(self):
        for manifest in GRADLE_MANIFESTS:
            _, entries = prefetch_pins.parse_manifest(PINS / f"{manifest}.tsv")
            with self.subTest(manifest=manifest):
                self.assertEqual({arch for _, arch, _ in entries}, {"any"})

    def test_no_pin_names_a_file_the_repository_rewrites_in_place(self):
        for path in gradle_pinned_paths():
            with self.subTest(path=path):
                self.assertNotIn("maven-metadata", path)
                self.assertNotIn("SNAPSHOT", path)

    def test_no_pin_names_a_module_a_test_publishes_itself(self):
        for path in gradle_pinned_paths():
            with self.subTest(path=path):
                self.assertFalse(path.startswith(("com/halotukozak/", "com/example/")))

    def test_every_workflow_that_runs_gradle_plugin_tests_or_the_showcase_prefetches_the_gradle_seed(self):
        for workflow in WORKFLOWS.glob("*.yml"):
            text = workflow.read_text(encoding="utf-8")
            if ":kettle-gradle-plugin:test" in text or "feature-showcase/kotlin-lib" in text:
                with self.subTest(workflow=workflow.name):
                    self.assertIn("./.github/actions/gradle-prefetch", text)


if __name__ == "__main__":
    unittest.main()
