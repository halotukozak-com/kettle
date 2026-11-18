package halotukozak.kettle.util

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class ClassLoadingTest {
    @Test
    fun `urls follow the given path order`(
        @TempDir tmp: Path,
    ) {
        val a = tmp.resolve("a")
        val b = tmp.resolve("b")
        urlClassLoaderOf([a, b], ClassLoader.getPlatformClassLoader()).use { loader ->
            loader.urLs.toList() shouldEqual [a.toUri().toURL(), b.toUri().toURL()]
        }
    }

    @Test
    fun `the given parent is used as is`(
        @TempDir tmp: Path,
    ) {
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            loader.parent shouldBeSameInstanceAs ClassLoader.getPlatformClassLoader()
        }
    }

    @Test
    fun `a null parent means the bootstrap loader`(
        @TempDir tmp: Path,
    ) {
        urlClassLoaderOf([tmp], null).use { loader ->
            loader.parent.shouldBeNull()
        }
    }

    @Test
    fun `a resource in a listed directory is visible`(
        @TempDir tmp: Path,
    ) {
        tmp.resolve("marker.txt").writeText("x")
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            loader.getResource("marker.txt")?.readText() shouldEqual "x"
        }
    }

    @Test
    fun `classes written from bytes are loadable and the loader is closeable`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassLoadingTest::class.java
            .getResourceAsStream(
                "/" + ClassLoadingTest::class.java.name.replace('.', '/') + ".class",
            )!!
            .use { it.readBytes() }
        val name = ClassLoadingTest::class.java.name.replace('.', '/')
        urlClassLoaderOfClasses(tmp, mapOf(name to bytes), ClassLoader.getPlatformClassLoader()).use { loader ->
            tmp.resolve("$name.class").toFile().exists() shouldEqual true
            loader.urLs.toList() shouldEqual [tmp.toUri().toURL()]
        }
    }
}
