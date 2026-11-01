package dev.kettle.emitter.support

import dev.kettle.testkit.ScalaOracle
import java.net.URLClassLoader

/**
 * A `ClassLoader` that defines classes directly from in-memory bytecode by internal name (e.g.
 * `"kettle/sample/Point"`), falling through to [parent] for everything else. The JVM verifier, linker and
 * executor behave identically whether `defineClass` is fed bytes read back from disk or bytes already in
 * memory, so RuntimeBacking tests that hand-build ASM bytecode load it through this instead of a
 * write-to-tempdir-then-`URLClassLoader` round-trip.
 */
class InMemoryClassLoader(
    vararg classes: Pair<String, ByteArray>,
    parent: ClassLoader,
) : ClassLoader(parent) {
    private val classesByInternalName: Map<String, ByteArray> = classes.toMap()

    override fun findClass(name: String): Class<*> {
        val bytes = classesByInternalName[name.replace('.', '/')] ?: throw ClassNotFoundException(name)
        return defineClass(name, bytes, 0, bytes.size)
    }
}

/** A parent classloader resolving the real scala3-library and test classpath jars, for stubs that
 *  reference Scala runtime types (`scala.Product`, etc.). */
fun scalaRuntimeClasspath(): ClassLoader {
    val urls = (listOf(ScalaOracle.scala3LibraryJar) + ScalaOracle.classpathEntries)
        .distinct()
        .map { it.toUri().toURL() }
        .toTypedArray()
    return URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
}
