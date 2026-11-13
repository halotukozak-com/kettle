"""Unit tests for classify.py. Run: python3 -I test_classify.py"""

import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import classify  # noqa: E402

COORD = "kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt"


def run(path, line, overrides=None):
    hits = classify.classify_line(path, 1, line, overrides or {})
    return [(h.cls, h.old, h.new) for h in hits]


def rewritten(path, line, overrides=None):
    out = line
    for h in sorted(classify.classify_line(path, 1, line, overrides or {}), key=lambda x: -x.start):
        assert h.cls != "UNCLASSIFIED", line
        out = out[: h.start] + h.new + out[h.end :]
    return out


class ClassifyTest(unittest.TestCase):
    def test_const_exact(self):
        self.assertEqual(
            rewritten(COORD, '    const val GROUP_ID: String = "dev.kettle"'),
            '    const val GROUP_ID: String = "com.halotukozak"',
        )
        self.assertEqual(
            rewritten(COORD, '    const val GRADLE_PLUGIN_ID: String = "dev.kettle"'),
            '    const val GRADLE_PLUGIN_ID: String = "com.halotukozak.kettle"',
        )
        self.assertEqual(
            rewritten(COORD, '    const val PLUGIN_ID: String = "dev.kettle.kettle-compiler-plugin"'),
            '    const val PLUGIN_ID: String = "com.halotukozak.kettle.kettle-compiler-plugin"',
        )
        self.assertEqual(run(COORD, '    const val GROUP_ID: String = "dev.kettle"')[0][0], "CONST-EXACT")

    def test_plugin_ids(self):
        self.assertEqual(run("a/build.gradle.kts", '    id = "dev.kettle"'), [("PLUGIN-ID", "dev.kettle", "com.halotukozak.kettle")])
        self.assertEqual(rewritten("a/build.gradle.kts", '    id = "dev.kettle.consumer"'), '    id = "com.halotukozak.kettle.consumer"')
        self.assertEqual(rewritten("a/build.gradle.kts", 'plugins { id("dev.kettle") version "1" }'), 'plugins { id("com.halotukozak.kettle") version "1" }')
        self.assertEqual(rewritten("a/b.kt", 'id("dev.kettle.consumer") version "$v"'), 'id("com.halotukozak.kettle.consumer") version "$v"')

    def test_consumer_plugin_id_vs_package(self):
        self.assertEqual(run("a/b.kt", "import dev.kettle.consumer.ConsumerMain"), [("PACKAGE", "dev.kettle", "halotukozak.kettle")])
        self.assertEqual(rewritten("a/b.kt", 'val m = "dev.kettle.consumer.ConsumerMain"'), 'val m = "halotukozak.kettle.consumer.ConsumerMain"')
        self.assertEqual(run("a/b.kt", 'id("dev.kettle.consumer") version "1"')[0][0], "PLUGIN-ID")

    def test_derived_attribute_is_package_everywhere(self):
        const = rewritten("a/Plugin.kt", 'const val N: String = "dev.kettle.derived"')
        doc = rewritten("docs/ARCHITECTURE.md", "dedicated `dev.kettle.derived` boolean attribute")
        self.assertIn('"halotukozak.kettle.derived"', const)
        self.assertIn("`halotukozak.kettle.derived`", doc)

    def test_maven_group(self):
        self.assertEqual(rewritten("build.gradle.kts", '    group = "dev.kettle"'), '    group = "com.halotukozak"')
        self.assertEqual(rewritten("build.sbt", 'libraryDependencies += "dev.kettle" % "kettle-runtime" % "1"'), 'libraryDependencies += "com.halotukozak" % "kettle-runtime" % "1"')
        self.assertEqual(rewritten("build.sbt", 'ThisBuild / organization := "dev.kettle"'), 'ThisBuild / organization := "com.halotukozak"')
        self.assertEqual(rewritten("build.mill", '    organization = "dev.kettle",'), '    organization = "com.halotukozak",')
        self.assertEqual(rewritten("plugins.sbt", 'addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "1")'), 'addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1")')
        self.assertEqual(rewritten("a.kt", 'dep("dev.kettle:kettle-consumer:1")'), 'dep("com.halotukozak:kettle-consumer:1")')
        self.assertEqual(rewritten("M.kt", 'val p = "~/.m2/repository/dev/kettle"'), 'val p = "~/.m2/repository/com/halotukozak"')
        self.assertEqual(rewritten("M.kt", 'val d = repo.resolve("dev/kettle")'), 'val d = repo.resolve("com/halotukozak")')
        self.assertEqual(rewritten("M.kt", 'build/kettle-test-repo/dev/kettle/x'), 'build/kettle-test-repo/com/halotukozak/x')

    def test_package_forms(self):
        self.assertEqual(rewritten("a.kt", "package dev.kettle.model"), "package halotukozak.kettle.model")
        self.assertEqual(rewritten("a.kt", "import dev.kettle.model.Name"), "import halotukozak.kettle.model.Name")
        self.assertEqual(rewritten("a.kt", 'val n = "dev/kettle/model/Name"'), 'val n = "halotukozak/kettle/model/Name"')
        self.assertEqual(rewritten("a.txt", "Ldev/kettle/runtime/Foo;"), "Lhalotukozak/kettle/runtime/Foo;")
        self.assertEqual(rewritten("a.kt", 'names.filter { "dev/kettle" in it }'), 'names.filter { "halotukozak/kettle" in it }')
        self.assertEqual(rewritten("a.kt", 'Regex("^import dev\\\\.kettle\\\\.mill\\\\.")'), 'Regex("^import halotukozak\\\\.kettle\\\\.mill\\\\.")')

    def test_prose_resolved_through_table(self):
        line = "Apply the `dev.kettle` plugin alongside the Kotlin Gradle plugin"
        table = {("docs/USAGE.md", 1): "plugin-id"}
        self.assertEqual(run("docs/USAGE.md", line, table), [("PROSE-PLUGIN-ID", "dev.kettle", "com.halotukozak.kettle")])
        self.assertEqual(run("docs/USAGE.md", line, {})[0][0], "UNCLASSIFIED")
        self.assertEqual(run("docs/USAGE.md", line, {("docs/USAGE.md", 1): "TODO"})[0][0], "UNCLASSIFIED")

    def test_unknown_code_context_is_unclassified(self):
        self.assertEqual(run("a.kt", 'val x = "dev.kettle"')[0][0], "UNCLASSIFIED")

    def test_cli_exits_one_on_unclassified(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            subprocess.run(["git", "init", "-q", str(root)], check=True)
            (root / "a.kt").write_text('val x = "dev.kettle"\n')
            subprocess.run(["git", "-C", str(root), "add", "a.kt"], check=True)
            r = subprocess.run([sys.executable, "-I", str(Path(classify.__file__)), "apply", str(root)], capture_output=True, text=True)
            self.assertEqual(r.returncode, 1)
            self.assertIn("UNCLASSIFIED a.kt:1", r.stderr)
            self.assertEqual((root / "a.kt").read_text(), 'val x = "dev.kettle"\n')


if __name__ == "__main__":
    unittest.main()
