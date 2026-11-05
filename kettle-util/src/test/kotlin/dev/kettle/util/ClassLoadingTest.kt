package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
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
        urlClassLoaderOf(listOf(a, b), ClassLoader.getPlatformClassLoader()).use { loader ->
            assertEquals(listOf(a.toUri().toURL(), b.toUri().toURL()), loader.urLs.toList())
        }
    }

    @Test
    fun `the given parent is used as is`(
        @TempDir tmp: Path,
    ) {
        urlClassLoaderOf(listOf(tmp), ClassLoader.getPlatformClassLoader()).use { loader ->
            assertSame(ClassLoader.getPlatformClassLoader(), loader.parent)
        }
    }

    @Test
    fun `a null parent means the bootstrap loader`(
        @TempDir tmp: Path,
    ) {
        urlClassLoaderOf(listOf(tmp), null).use { loader ->
            assertNull(loader.parent)
        }
    }

    @Test
    fun `a resource in a listed directory is visible`(
        @TempDir tmp: Path,
    ) {
        tmp.resolve("marker.txt").writeText("x")
        urlClassLoaderOf(listOf(tmp), ClassLoader.getPlatformClassLoader()).use { loader ->
            assertEquals("x", loader.getResource("marker.txt")?.readText())
        }
    }
}
