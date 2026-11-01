package dev.kettle.testkit

import java.nio.file.Path
import java.util.Properties

/**
 * Parses and displays a fixture folder's required `description` property -- the folder-fixture
 * replacement for the KDoc a hand-written `@Test` method used to carry. Shared by every folder-per-test
 * fixture family (`ConsumerFixture`, `ScalaExecFixture`, `TastyDumpFixture`), which otherwise each
 * duplicated the same parse-and-display logic.
 */
object FixtureDescription {
    fun parse(props: Properties, setupFile: Path): String =
        props.getProperty("description")?.trim()?.ifBlank { null }
            ?: error("$setupFile is missing required key 'description'")

    fun displayName(dirName: String, description: String): String = "$dirName -- $description"
}
