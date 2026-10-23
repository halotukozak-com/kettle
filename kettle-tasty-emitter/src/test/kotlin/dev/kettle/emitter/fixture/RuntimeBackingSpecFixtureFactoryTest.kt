package dev.kettle.emitter.fixture

import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.TestFactory
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.name

class RuntimeBackingSpecFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    fun `runtime backing spec fixtures`(): List<DynamicTest> {
        val root = javaClass.classLoader.getResource("runtimeBackingSpecFixtures")
            ?.let { Path.of(it.toURI()) }
            ?: error("runtimeBackingSpecFixtures resource directory not found on the test runtime classpath")
        val fixtures = RuntimeBackingSpecFixtureRunner.discover(root)
        check(fixtures.isNotEmpty()) { "no fixture folders found under $root" }
        return fixtures.map { dir ->
            val description = RuntimeBackingSpecFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = if (description != null) "${dir.name} -- $description" else dir.name
            DynamicTest.dynamicTest(displayName) {
                val result = RuntimeBackingSpecFixtureRunner.run(dir)
                println(result.diagnostics)
                check(result.passed) { result.failureMessage }
            }
        }
    }
}
