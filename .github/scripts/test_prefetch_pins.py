import contextlib
import hashlib
import importlib.util
import io
import os
import tempfile
import unittest
from pathlib import Path

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("prefetch_pins", os.path.join(HERE, "prefetch_pins.py"))
prefetch_pins = importlib.util.module_from_spec(spec)
spec.loader.exec_module(prefetch_pins)

A_BYTES = b"alpha jar bytes"
B_BYTES = b"beta pom bytes"


def sha256(data):
    return hashlib.sha256(data).hexdigest()


class Workspace(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.root = Path(self._tmp.name)
        self.source = self.root / "source"
        self.dest = self.root / "dest"
        self.source.mkdir()

    def put(self, relative, data):
        target = self.source / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)

    def manifest(self, rows, header="# provenance: test fixture, not independent", name="pins.tsv"):
        lines = ([header] if header else []) + ["# a comment"] + ["\t".join(row) for row in rows]
        path = self.root / name
        path.write_text("\n".join(lines) + "\n")
        return path

    def base(self):
        return self.source.as_uri()

    def fetch(self, manifest, arch="ARM64"):
        return prefetch_pins.fetch(manifest, self.base(), self.dest, arch)


class VerifyTest(Workspace):
    def test_equal_digest_passes(self):
        file = self.root / "f"
        file.write_bytes(A_BYTES)
        prefetch_pins.verify(file, sha256(A_BYTES))

    def test_mismatch_names_file_expected_and_actual(self):
        file = self.root / "f"
        file.write_bytes(A_BYTES)
        with self.assertRaises(prefetch_pins.PinError) as raised:
            prefetch_pins.verify(file, sha256(B_BYTES))
        message = str(raised.exception)
        self.assertIn(str(file), message)
        self.assertIn(sha256(B_BYTES), message)
        self.assertIn(sha256(A_BYTES), message)

    def test_cli_mismatch_exits_non_zero_with_an_error_annotation(self):
        file = self.root / "f"
        file.write_bytes(A_BYTES)
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = prefetch_pins.main(["verify", "--file", str(file), "--sha256", sha256(B_BYTES)])
        self.assertNotEqual(code, 0)
        self.assertTrue(out.getvalue().startswith("::error::"))


class ManifestTest(Workspace):
    def test_parses_rows_and_provenance(self):
        path = self.manifest([("a/b/a.jar", "any", sha256(A_BYTES))])
        provenance, entries = prefetch_pins.parse_manifest(path)
        self.assertEqual(provenance, "test fixture, not independent")
        self.assertEqual(entries, [("a/b/a.jar", "any", sha256(A_BYTES))])

    def test_missing_provenance_header_fails(self):
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))], header=None)
        with self.assertRaises(prefetch_pins.PinError) as raised:
            prefetch_pins.parse_manifest(path)
        self.assertIn("provenance", str(raised.exception))

    def test_malformed_row_fails(self):
        path = self.manifest([("a.jar", "any")])
        with self.assertRaises(prefetch_pins.PinError):
            prefetch_pins.parse_manifest(path)

    def test_path_escaping_the_destination_fails(self):
        for bad in ["../x.jar", "/abs/x.jar", "a/../../x.jar"]:
            with self.subTest(path=bad):
                path = self.manifest([(bad, "any", sha256(A_BYTES))])
                with self.assertRaises(prefetch_pins.PinError):
                    prefetch_pins.parse_manifest(path)


class FetchTest(Workspace):
    def test_downloads_verifies_and_places_every_entry(self):
        self.put("g/a/1/a-1.jar", A_BYTES)
        self.put("g/a/1/a-1.pom", B_BYTES)
        path = self.manifest([("g/a/1/a-1.jar", "any", sha256(A_BYTES)), ("g/a/1/a-1.pom", "any", sha256(B_BYTES))])
        self.fetch(path)
        self.assertEqual((self.dest / "g/a/1/a-1.jar").read_bytes(), A_BYTES)
        self.assertEqual((self.dest / "g/a/1/a-1.pom").read_bytes(), B_BYTES)

    def test_mismatch_fails_and_leaves_no_file_in_dest(self):
        self.put("a.jar", B_BYTES)
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))])
        with self.assertRaises(prefetch_pins.PinError):
            self.fetch(path)
        leftovers = [p for p in self.dest.rglob("*") if p.is_file()] if self.dest.exists() else []
        self.assertEqual(leftovers, [])

    def test_missing_file_fails_on_the_first_entry_without_trying_later_ones(self):
        self.put("second.jar", B_BYTES)
        path = self.manifest([("first.jar", "any", sha256(A_BYTES)), ("second.jar", "any", sha256(B_BYTES))])
        with self.assertRaises(prefetch_pins.PinError) as raised:
            self.fetch(path)
        self.assertIn("first.jar", str(raised.exception))
        self.assertFalse((self.dest / "second.jar").exists())

    def test_unreachable_base_fails_once(self):
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))])
        with self.assertRaises(prefetch_pins.PinError):
            prefetch_pins.fetch(path, (self.root / "does-not-exist").as_uri(), self.dest, "ARM64")

    def test_manifest_for_another_arch_fails_naming_the_arch_and_the_file(self):
        self.put("native.bin", A_BYTES)
        path = self.manifest([("native.bin", "X64", sha256(A_BYTES))])
        with self.assertRaises(prefetch_pins.PinError) as raised:
            self.fetch(path, arch="ARM64")
        message = str(raised.exception)
        self.assertIn("ARM64", message)
        self.assertIn(str(path), message)

    def test_arch_specific_rows_are_selected_by_arch_and_any_rows_always(self):
        self.put("neutral.jar", A_BYTES)
        self.put("native-arm.bin", B_BYTES)
        path = self.manifest(
            [
                ("neutral.jar", "any", sha256(A_BYTES)),
                ("native-arm.bin", "ARM64", sha256(B_BYTES)),
                ("native-x64.bin", "X64", sha256(B_BYTES)),
            ]
        )
        self.fetch(path, arch="arm64")
        self.assertTrue((self.dest / "neutral.jar").exists())
        self.assertTrue((self.dest / "native-arm.bin").exists())
        self.assertFalse((self.dest / "native-x64.bin").exists())

    def test_present_verified_file_is_kept_without_a_download(self):
        (self.dest).mkdir()
        (self.dest / "a.jar").write_bytes(A_BYTES)
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))])
        self.fetch(path)
        self.assertEqual((self.dest / "a.jar").read_bytes(), A_BYTES)

    def test_corrupt_present_file_fails_instead_of_being_replaced(self):
        self.put("a.jar", A_BYTES)
        self.dest.mkdir()
        (self.dest / "a.jar").write_bytes(b"tampered")
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))])
        with self.assertRaises(prefetch_pins.PinError):
            self.fetch(path)
        self.assertEqual((self.dest / "a.jar").read_bytes(), b"tampered")

    def test_cli_failure_prints_an_error_annotation_and_returns_non_zero(self):
        path = self.manifest([("a.jar", "any", sha256(A_BYTES))])
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = prefetch_pins.main(
                ["fetch", "--manifest", str(path), "--base", self.base(), "--dest", str(self.dest), "--arch", "ARM64"]
            )
        self.assertNotEqual(code, 0)
        self.assertIn("::error::", out.getvalue())


class RefreshTest(Workspace):
    def setUp(self):
        super().setUp()
        self.central = self.root / "central"
        self.mirror = self.root / "mirror"
        for base in (self.central, self.mirror):
            (base / "g").mkdir(parents=True)
            (base / "g/a.jar").write_bytes(A_BYTES)
        (self.central / "g/a.jar.sha1").write_text(hashlib.sha1(A_BYTES).hexdigest() + "  a.jar\n")
        self.paths = self.root / "paths.txt"
        self.paths.write_text("g/a.jar\n")
        self.out = self.root / "out.tsv"

    def refresh(self, central=None, mirror=None, mirror_only=False):
        return prefetch_pins.refresh(
            self.paths,
            (central or self.central).as_uri() if not mirror_only else None,
            (mirror or self.mirror).as_uri(),
            self.out,
            mirror_only=mirror_only,
        )

    def test_writes_the_manifest_with_a_central_provenance_header(self):
        self.refresh()
        provenance, entries = prefetch_pins.parse_manifest(self.out)
        self.assertIn("central-direct", provenance)
        self.assertIn("sha1-checked", provenance)
        self.assertEqual(entries, [("g/a.jar", "any", sha256(A_BYTES))])

    def test_central_unreachable_fails_and_writes_nothing(self):
        with self.assertRaises(prefetch_pins.PinError):
            self.refresh(central=self.root / "unreachable")
        self.assertFalse(self.out.exists())

    def test_mirror_differing_from_central_fails_and_writes_nothing(self):
        (self.mirror / "g/a.jar").write_bytes(B_BYTES)
        with self.assertRaises(prefetch_pins.PinError):
            self.refresh()
        self.assertFalse(self.out.exists())

    def test_published_sha1_mismatch_fails_and_writes_nothing(self):
        (self.central / "g/a.jar.sha1").write_text(hashlib.sha1(B_BYTES).hexdigest() + "\n")
        with self.assertRaises(prefetch_pins.PinError):
            self.refresh()
        self.assertFalse(self.out.exists())

    def test_mirror_only_is_explicit_and_states_it_is_not_independent(self):
        self.refresh(mirror_only=True)
        provenance, _ = prefetch_pins.parse_manifest(self.out)
        self.assertIn("mirror-served", provenance)
        self.assertIn("NOT independent", provenance)


class RepositoryHygieneTest(unittest.TestCase):
    def test_the_script_has_no_retry_or_wait(self):
        source = Path(HERE, "prefetch_pins.py").read_text()
        code = "\n".join(line for line in source.splitlines() if not line.lstrip().startswith("#"))
        for word in ["sleep", "retry", "backoff", "while "]:
            with self.subTest(word=word):
                self.assertNotIn(word, code)


if __name__ == "__main__":
    unittest.main()
