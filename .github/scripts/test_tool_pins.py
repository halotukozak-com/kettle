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


if __name__ == "__main__":
    unittest.main()
