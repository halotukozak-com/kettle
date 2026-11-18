import importlib.util
import io
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("check_publication", os.path.join(HERE, "check_publication.py"))
check_publication = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check_publication)

GROUP = "com.halotukozak"

LICENSE_BLOCK = (
    "<licenses><license><name>Apache-2.0</name>"
    "<url>https://www.apache.org/licenses/LICENSE-2.0</url></license></licenses>"
)


def pom(
    group=GROUP,
    artifact="kettle-model",
    name="Kettle Model",
    description="Model of the Kotlin to Scala derivation",
    url="https://github.com/halotukozak/kettle",
    scm="<scm><url>https://github.com/halotukozak/kettle</url>"
    "<connection>scm:git:https://github.com/halotukozak/kettle.git</connection></scm>",
    developers="<developers><developer><id>halotukozak</id><name>Dev</name></developer></developers>",
    licenses="",
    namespace=True,
    parent="",
):
    parts = [
        f"<groupId>{group}</groupId>" if group is not None else "",
        f"<artifactId>{artifact}</artifactId>",
        "<version>0.1.0</version>",
        f"<name>{name}</name>" if name is not None else "",
        f"<description>{description}</description>" if description is not None else "",
        f"<url>{url}</url>" if url is not None else "",
        licenses,
        developers,
        scm,
        parent,
    ]
    ns = ' xmlns="http://maven.apache.org/POM/4.0.0"' if namespace else ""
    return f"<?xml version='1.0'?><project{ns}><modelVersion>4.0.0</modelVersion>{''.join(parts)}</project>"


TABLE_DOC = """# Coordinates

## Gradle artifacts

| Group | Artifact |
| --- | --- |
| `com.halotukozak` | `kettle-model` |
| com.halotukozak | kettle-util |

## Plugins

| Plugin id | Marker group | Marker artifact |
| --- | --- | --- |
| `com.halotukozak.kettle` | `com.halotukozak.kettle` | `com.halotukozak.kettle.gradle.plugin` |
"""


def write_pom(repo, group, artifact, text, version="0.1.0"):
    directory = os.path.join(repo, *group.split("."), artifact, version)
    os.makedirs(directory, exist_ok=True)
    with open(os.path.join(directory, f"{artifact}-{version}.pom"), "w", encoding="utf-8") as handle:
        handle.write(text)


class CheckPomTest(unittest.TestCase):
    def problems(self, text, require_license=False):
        return check_publication.check_pom(text, GROUP, require_license)

    def assert_problem(self, text, fragment, require_license=False):
        found = self.problems(text, require_license)
        self.assertTrue(any(fragment in p for p in found), found)

    def test_accepts_complete_pom(self):
        self.assertEqual(self.problems(pom()), [])

    def test_accepts_pom_without_namespace(self):
        self.assertEqual(self.problems(pom(namespace=False)), [])

    def test_rejects_missing_name(self):
        self.assert_problem(pom(name=None), "name")

    def test_rejects_missing_description(self):
        self.assert_problem(pom(description=None), "description")

    def test_rejects_missing_url(self):
        self.assert_problem(pom(url=None), "url")

    def test_rejects_missing_scm(self):
        self.assert_problem(pom(scm=""), "scm")

    def test_rejects_scm_without_connection(self):
        self.assert_problem(pom(scm="<scm><url>https://github.com/halotukozak/kettle</url></scm>"), "scm")

    def test_rejects_missing_developers(self):
        self.assert_problem(pom(developers=""), "developers")

    def test_rejects_empty_developers(self):
        self.assert_problem(pom(developers="<developers></developers>"), "developers")

    def test_rejects_wrong_group(self):
        self.assert_problem(pom(group="org.example"), "group")

    def test_rejects_wrong_inherited_group(self):
        text = pom(group=None, parent="<parent><groupId>org.example</groupId><artifactId>p</artifactId></parent>")
        self.assert_problem(text, "group")

    def test_accepts_inherited_correct_group(self):
        text = pom(group=None, parent=f"<parent><groupId>{GROUP}</groupId><artifactId>p</artifactId></parent>")
        self.assertEqual(self.problems(text), [])

    def test_rejects_placeholder_markers_in_every_field(self):
        for marker in ("TODO", "CHANGEME", "example.com", "github.com/kettle/kettle", ""):
            for field in ("name", "description", "url"):
                with self.subTest(marker=marker, field=field):
                    self.assert_problem(pom(**{field: marker}), field)

    def test_rejects_placeholder_in_scm(self):
        scm = "<scm><url>https://github.com/kettle/kettle</url><connection>scm:git:x</connection></scm>"
        self.assert_problem(pom(scm=scm), "scm")

    def test_license_not_required_by_default(self):
        self.assertEqual(self.problems(pom(licenses="")), [])

    def test_license_required_when_requested(self):
        self.assert_problem(pom(licenses=""), "license", require_license=True)

    def test_accepts_license_when_requested(self):
        self.assertEqual(self.problems(pom(licenses=LICENSE_BLOCK), require_license=True), [])

    def test_rejects_placeholder_license(self):
        for block in (
            "<licenses><license><name>TODO</name><url>https://a.org/l</url></license></licenses>",
            "<licenses><license><name>MIT</name><url>CHANGEME</url></license></licenses>",
            "<licenses><license><name></name><url>https://a.org/l</url></license></licenses>",
            "<licenses><license><name>MIT</name><url></url></license></licenses>",
        ):
            with self.subTest(block=block):
                self.assert_problem(pom(licenses=block), "license", require_license=True)

    def test_malformed_xml_raises_value_error(self):
        with self.assertRaises(ValueError):
            self.problems("<project><name>")


class ListArtifactsTest(unittest.TestCase):
    def test_lists_sorted_coordinates(self):
        with tempfile.TemporaryDirectory() as repo:
            write_pom(repo, GROUP, "kettle-util", pom(artifact="kettle-util"))
            write_pom(repo, GROUP, "kettle-model", pom())
            write_pom(repo, "com.halotukozak.kettle", "com.halotukozak.kettle.gradle.plugin", pom(), "0.2.0")
            self.assertEqual(
                check_publication.list_artifacts(repo),
                [
                    (GROUP, "kettle-model", "0.1.0"),
                    (GROUP, "kettle-util", "0.1.0"),
                    ("com.halotukozak.kettle", "com.halotukozak.kettle.gradle.plugin", "0.2.0"),
                ],
            )

    def test_ignores_metadata_and_other_files(self):
        with tempfile.TemporaryDirectory() as repo:
            write_pom(repo, GROUP, "kettle-model", pom())
            directory = os.path.join(repo, *GROUP.split("."), "kettle-model")
            for path in (
                os.path.join(directory, "maven-metadata-local.xml"),
                os.path.join(directory, "0.1.0", "kettle-model-0.1.0.jar"),
                os.path.join(directory, "0.1.0", "kettle-model-0.1.0.module"),
            ):
                with open(path, "w", encoding="utf-8") as handle:
                    handle.write("x")
            self.assertEqual(check_publication.list_artifacts(repo), [(GROUP, "kettle-model", "0.1.0")])

    def test_empty_repo(self):
        with tempfile.TemporaryDirectory() as repo:
            self.assertEqual(check_publication.list_artifacts(repo), [])


class ParseCoordinatesTableTest(unittest.TestCase):
    def test_reads_both_tables(self):
        self.assertEqual(
            check_publication.parse_coordinates_table(TABLE_DOC),
            {
                (GROUP, "kettle-model"),
                (GROUP, "kettle-util"),
                ("com.halotukozak.kettle", "com.halotukozak.kettle.gradle.plugin"),
            },
        )

    def test_reads_only_first_table_under_heading(self):
        text = TABLE_DOC.replace(
            "## Plugins",
            "| Group | Artifact |\n| --- | --- |\n| `com.halotukozak` | `ignored` |\n\n## Plugins",
        )
        self.assertNotIn((GROUP, "ignored"), check_publication.parse_coordinates_table(text))

    def test_malformed_row_names_the_line(self):
        text = TABLE_DOC.replace("| com.halotukozak | kettle-util |", "| only-one-cell |")
        with self.assertRaises(ValueError) as caught:
            check_publication.parse_coordinates_table(text)
        self.assertIn("only-one-cell", str(caught.exception))
        self.assertIn("line", str(caught.exception))

    def test_missing_heading_raises(self):
        with self.assertRaises(ValueError):
            check_publication.parse_coordinates_table("# Nothing here\n")

    def test_missing_separator_raises(self):
        text = TABLE_DOC.replace("| --- | --- |\n| `com", "| `com", 1)
        with self.assertRaises(ValueError):
            check_publication.parse_coordinates_table(text)


class MainTest(unittest.TestCase):
    def run_main(self, argv):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = check_publication.main(argv)
        return code, err.getvalue()

    def fixture(self, directory, util_pom=None, extra=False, skip_plugin=False):
        repo = os.path.join(directory, "repo")
        write_pom(repo, GROUP, "kettle-model", pom())
        write_pom(repo, GROUP, "kettle-util", util_pom or pom(artifact="kettle-util"))
        if not skip_plugin:
            write_pom(repo, "com.halotukozak.kettle", "com.halotukozak.kettle.gradle.plugin", pom())
        if extra:
            write_pom(repo, GROUP, "kettle-extra", pom(artifact="kettle-extra"))
        docs = os.path.join(directory, "coordinates.md")
        with open(docs, "w", encoding="utf-8") as handle:
            handle.write(TABLE_DOC)
        return ["--repo", repo, "--docs", docs, "--group", GROUP]

    def test_passes_on_consistent_repo(self):
        with tempfile.TemporaryDirectory() as directory:
            code, err = self.run_main(self.fixture(directory))
            self.assertEqual((code, err), (0, ""))

    def test_fails_on_missing_metadata(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory, util_pom=pom(artifact="kettle-util", description=None))
            code, err = self.run_main(argv)
            self.assertEqual(code, 1)
            self.assertIn(f"{GROUP}:kettle-util:", err)
            self.assertIn("description", err)

    def test_fails_on_unexpected_artifact(self):
        with tempfile.TemporaryDirectory() as directory:
            code, err = self.run_main(self.fixture(directory, extra=True))
            self.assertEqual(code, 1)
            self.assertIn("unexpected", err)
            self.assertIn("kettle-extra", err)

    def test_fails_on_missing_artifact(self):
        with tempfile.TemporaryDirectory() as directory:
            code, err = self.run_main(self.fixture(directory, skip_plugin=True))
            self.assertEqual(code, 1)
            self.assertIn("missing", err)
            self.assertIn("com.halotukozak.kettle.gradle.plugin", err)

    def test_licence_rule_is_opt_in(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory)
            self.assertEqual(self.run_main(argv)[0], 0)
            code, err = self.run_main(argv + ["--require-license"])
            self.assertEqual(code, 1)
            self.assertIn("license", err)

    def test_exit_two_on_unreadable_docs(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory)
            argv[argv.index("--docs") + 1] = os.path.join(directory, "absent.md")
            self.assertEqual(self.run_main(argv)[0], 2)

    def test_exit_two_on_missing_repo(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory)
            argv[argv.index("--repo") + 1] = os.path.join(directory, "absent")
            self.assertEqual(self.run_main(argv)[0], 2)

    def test_exit_two_on_malformed_pom(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory, util_pom="<project><name>")
            code, err = self.run_main(argv)
            self.assertEqual(code, 2)
            self.assertIn("kettle-util", err)

    def test_exit_two_on_malformed_table(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory)
            with open(argv[argv.index("--docs") + 1], "w", encoding="utf-8") as handle:
                handle.write("# nothing\n")
            self.assertEqual(self.run_main(argv)[0], 2)

    def test_version_is_not_compared(self):
        with tempfile.TemporaryDirectory() as directory:
            argv = self.fixture(directory)
            write_pom(argv[1], GROUP, "kettle-model", pom(), "9.9.9")
            self.assertEqual(self.run_main(argv)[0], 0)


if __name__ == "__main__":
    unittest.main()
