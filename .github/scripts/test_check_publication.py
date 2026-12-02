import base64
import hashlib
import io
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

import check_publication

GROUP = "com.halotukozak"
VERSION = "0.0.0-rehearsal.1"
SBT = "kettle-sbt-plugin_2.12_1.0"
SBT2 = "kettle-sbt-plugin_sbt2_3"
MILL = "kettle-mill-plugin_mill1_3"


def fake_signature():
    # A minimal OpenPGP packet stream whose first packet is a signature packet (tag 2, old format).
    body = bytes([0x88, 0x04, 0x04, 0x00, 0x01, 0x02])
    text = base64.b64encode(body).decode()
    return f"-----BEGIN PGP SIGNATURE-----\n\n{text}\n-----END PGP SIGNATURE-----\n"


def write_artifact(repo, artifact, version=VERSION, skip=(), corrupt=()):
    directory = repo / GROUP.replace(".", "/") / artifact / version
    directory.mkdir(parents=True)
    base = f"{artifact}-{version}"
    for name in [f"{base}.jar", f"{base}-sources.jar", f"{base}-javadoc.jar", f"{base}.pom"]:
        if name in skip:
            continue
        data = f"content of {name}".encode()
        (directory / name).write_bytes(data)
        (directory / f"{name}.md5").write_text(hashlib.md5(data).hexdigest())
        (directory / f"{name}.sha1").write_text(hashlib.sha1(data).hexdigest())
        signature = "not a signature" if name in corrupt else fake_signature()
        (directory / f"{name}.asc").write_text(signature)
    return directory


def run(repo, docs=None, signatures=True, require=()):
    argv = ["--repo", str(repo), "--group", GROUP]
    for artifact in require:
        argv += ["--require-artifact", artifact]
    if signatures:
        argv.append("--require-signatures")
    if docs is not None:
        argv += ["--docs", str(docs)]
    out, err = io.StringIO(), io.StringIO()
    with redirect_stdout(out), redirect_stderr(err):
        code = check_publication.main(argv)
    return code, out.getvalue() + err.getvalue()


class PluginTreesTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = Path(self.tmp.name) / "m2"

    def tearDown(self):
        self.tmp.cleanup()

    def test_both_complete_signed_plugin_trees_pass(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, MILL)
        code, output = run(self.repo)
        self.assertEqual(code, 0, output)

    def test_missing_sources_jar_fails_and_names_the_artifact(self):
        write_artifact(self.repo, SBT, skip={f"{SBT}-{VERSION}-sources.jar"})
        write_artifact(self.repo, MILL)
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"{SBT}-{VERSION}-sources.jar", output)

    def test_corrupt_signature_fails_and_names_the_artifact(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, MILL, corrupt={f"{MILL}-{VERSION}.pom"})
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"{MILL}-{VERSION}.pom.asc", output)

    def test_missing_signature_fails_only_when_signatures_are_required(self):
        directory = write_artifact(self.repo, MILL)
        (directory / f"{MILL}-{VERSION}.jar.asc").unlink()
        self.assertEqual(run(self.repo, signatures=False)[0], 0)
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"{MILL}-{VERSION}.jar.asc", output)

    def test_wrong_checksum_fails(self):
        directory = write_artifact(self.repo, SBT)
        (directory / f"{SBT}-{VERSION}.jar.sha1").write_text("0" * 40)
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"{SBT}-{VERSION}.jar.sha1", output)

    def test_artifact_not_named_in_docs_fails(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, MILL)
        docs = Path(self.tmp.name) / "publishing.md"
        docs.write_text(f"artifact `{GROUP}:{SBT}`\n")
        code, output = run(self.repo, docs=docs)
        self.assertEqual(code, 1)
        self.assertIn(MILL, output)
        docs.write_text(f"`{GROUP}:{SBT}` and `{GROUP}:{MILL}`\n")
        self.assertEqual(run(self.repo, docs=docs)[0], 0)

    def test_file_not_named_after_the_artifact_fails(self):
        directory = write_artifact(self.repo, SBT)
        (directory / f"kettle-sbt-plugin-{VERSION}.jar").write_bytes(b"legacy")
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"kettle-sbt-plugin-{VERSION}.jar", output)

    MARKER_SKIP = {f"{SBT}-{VERSION}{suffix}" for suffix in (".jar", "-sources.jar", "-javadoc.jar")}

    def test_pom_only_marker_artifact_passes(self):
        write_artifact(self.repo, SBT, skip=self.MARKER_SKIP)
        code, output = run(self.repo)
        self.assertEqual(code, 0, output)

    def test_pom_only_marker_artifact_still_needs_its_signature(self):
        directory = write_artifact(self.repo, SBT, skip=self.MARKER_SKIP)
        (directory / f"{SBT}-{VERSION}.pom.asc").unlink()
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn(f"{SBT}-{VERSION}.pom.asc", output)

    def test_empty_repository_fails(self):
        self.repo.mkdir(parents=True)
        code, output = run(self.repo)
        self.assertEqual(code, 1)
        self.assertIn("no artifacts", output)


class RequiredArtifactsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = Path(self.tmp.name) / "m2"
        self.both = (SBT, SBT2)

    def tearDown(self):
        self.tmp.cleanup()

    def test_both_sbt_artifacts_with_the_same_file_set_pass(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, SBT2)
        code, output = run(self.repo, require=self.both)
        self.assertEqual(code, 0, output)

    def test_a_missing_required_artifact_fails_and_names_it(self):
        write_artifact(self.repo, SBT)
        code, output = run(self.repo, require=self.both)
        self.assertEqual(code, 1)
        self.assertIn(f"required artifact {SBT2} is not published", output)

    def test_a_required_artifact_cannot_be_pom_only(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, SBT2, skip={f"{SBT2}-{VERSION}{s}" for s in (".jar", "-sources.jar", "-javadoc.jar")})
        code, output = run(self.repo, require=self.both)
        self.assertEqual(code, 1)
        self.assertIn(f"missing {SBT2}-{VERSION}.jar", output)

    def test_a_required_artifact_missing_its_javadoc_jar_fails(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, SBT2, skip={f"{SBT2}-{VERSION}-javadoc.jar"})
        code, output = run(self.repo, require=self.both)
        self.assertEqual(code, 1)
        self.assertIn(f"missing {SBT2}-{VERSION}-javadoc.jar", output)

    def test_required_artifacts_must_share_their_versions(self):
        write_artifact(self.repo, SBT)
        write_artifact(self.repo, SBT2, version="0.0.0-rehearsal.2")
        code, output = run(self.repo, require=self.both)
        self.assertEqual(code, 1)
        self.assertIn(f"{SBT2} has versions", output)

    def test_without_the_flag_a_missing_sbt2_artifact_is_not_an_error(self):
        write_artifact(self.repo, SBT)
        self.assertEqual(run(self.repo)[0], 0)


if __name__ == "__main__":
    unittest.main()
