package dev.kettle.consumer

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

private const val METADATA_DESC = "Lkotlin/Metadata;"

/**
 * Proves that a broken unit is recorded as a located skip instead of aborting the whole jar, driven over
 * the REAL `DerivedJarAssembler.assemble(...)` entry point (never the private `assembleFromModule`)
 * against a real, in-process-compiled fixture jar carrying three good units and one deliberately-broken
 * one.
 *
 * The mapper's `refuse()` coverage is exhaustive over every type position a real Kotlin source can drive,
 * so there is no natural Kotlin source that still reaches a throw in the emitter -- every known-broken
 * shape is now either refused gracefully by the mapper or degrades to a non-crashing, merely-uncallable
 * emitted shape. So the fixture instead forges ONE compiled unit's own `@kotlin.Metadata` annotation (see
 * [injectDanglingClassTypeParameterBound]) to give a CLASS type parameter a DANGLING upper bound -- a
 * type-parameter-id reference no real scope declares. `kettle-metadata-frontend`'s real, unmodified
 * `MetadataTypeMapper.typeParameterRef` degrades an unresolvable id gracefully into a `T<id>`-named
 * placeholder (never throws); `kettle-mapper`'s real, unmodified refuses never match that placeholder's
 * synthetic name against any real enclosing-class or method type-parameter name, so it maps cleanly into
 * `mapped.units`. It then reaches the REAL, unmodified `Scala3TreePickler.typeRef`'s `requireNotNull(owner)`
 * guard and throws there. This keeps the "real `assemble()` call -> real throw -> real catch" bar: nothing
 * here mocks `Scala3TastyEmitter().writeTo(...)`, touches any `src/main` file in
 * `kettle-tasty-emitter`/`kettle-mapper`, or adds a test-only hook to `DerivedJarAssembler` itself -- the
 * fault lives entirely in test-authored fixture DATA fed through the unmodified production pipeline.
 *
 * The trigger targets the CLASS type parameter (`LensInjector<IN, OUT>`'s `IN`) rather than a method type
 * parameter, because `Scala3TreePickler.primaryConstructor` re-pickles a class's own type parameters with
 * `owner = null` (a class is not its own enclosing class) and so still hits `requireNotNull(owner)` for a
 * dangling bound there, whereas the method-level (`defDef`) pickling path now resolves an
 * enclosing-class-bound method type parameter cleanly instead of throwing.
 *
 * Staleness note: if a future change teaches `kettle-metadata-frontend`/`kettle-mapper` to detect and
 * refuse a dangling type-parameter-id bound too, or threads a real owner through
 * `primaryConstructor`'s own call site as well, this fixture's `skipped.isNotEmpty()` assertions will fail
 * loudly. That is the correct signal to pick a new synthetic trigger -- never to delete this test's
 * isolation coverage.
 */
class PerUnitEmissionRobustnessTest {
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val fixtureSource =
        """
        package kettle.robustness

        class GoodOne(val x: Int) { fun describe(): String = "GoodOne(" + x + ")" }

        class GoodTwo(val y: String) { fun describe(): String = "GoodTwo(" + y + ")" }

        class GoodThree(val z: Boolean) { fun describe(): String = "GoodThree(" + z + ")" }

        // An ORDINARY, fully mapper-representable class -- `IN`/`OUT` carry no explicit bounds at all in
        // source. `compileFixtureJar` below forges the COMPILED metadata's own bound for CLASS type
        // parameter `IN` into a dangling type-parameter-id reference after kotlinc has already produced a
        // clean, valid class -- see this class's own KDoc for why the fault is injected post-compilation,
        // onto the CLASS type parameter, rather than written directly in source.
        class LensInjector<IN, OUT> {
            fun <R> inject(value: R, target: IN): IN = target
        }
        """.trimIndent()

    private fun compileFixtureJar(tmp: Path): Path {
        val compilation =
            KotlinCompilation().apply {
                sources = listOf(SourceFile.kotlin("RobustnessFixture.kt", fixtureSource))
                compilerPluginRegistrars = emptyList()
                inheritClassPath = true
                messageOutputStream = ByteArrayOutputStream()
                workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
                jvmTarget = "21"
            }
        val result = compilation.compile()
        check(result.exitCode == KotlinCompilation.ExitCode.OK) {
            "robustness fixture did not compile: ${result.messages}"
        }
        val classesDir = result.outputDirectory.toPath()
        val out = tmp.resolve("robustness-fixture.jar")
        val names =
            Files.walk(classesDir).use { s ->
                s.filter { Files.isRegularFile(it) }
                    .map { classesDir.relativize(it).toString().replace('\\', '/') }
                    .sorted()
                    .toList()
            }
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in names) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                val bytes = Files.readAllBytes(classesDir.resolve(name))
                val toWrite =
                    if (name == "kettle/robustness/LensInjector.class") {
                        injectDanglingClassTypeParameterBound(bytes, typeParamName = "IN")
                    } else {
                        bytes
                    }
                zos.write(toWrite)
                zos.closeEntry()
            }
        }
        return out
    }

    private fun entryNames(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
        zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toSet()
    }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = compileFixtureJar(tmp),
        classpath = listOf(kotlinStdlibJar),
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("derived.jar"),
    )

    @Test
    fun `the in-process fixture jar compiles and carries all four units`(
        @TempDir tmp: Path,
    ) {
        val names = entryNames(compileFixtureJar(tmp))
        assertTrue(names.contains("kettle/robustness/GoodOne.class"), "missing GoodOne.class: $names")
        assertTrue(names.contains("kettle/robustness/GoodTwo.class"), "missing GoodTwo.class: $names")
        assertTrue(names.contains("kettle/robustness/GoodThree.class"), "missing GoodThree.class: $names")
        assertTrue(names.contains("kettle/robustness/LensInjector.class"), "missing LensInjector.class: $names")
        assertTrue(
            names.any { it.startsWith("META-INF/") && it.endsWith(".kotlin_module") },
            "missing a META-INF/*.kotlin_module entry: $names",
        )
    }

    @Test
    fun `a throwing unit is recorded as a located skip instead of aborting the whole jar`(
        @TempDir tmp: Path,
    ) {
        val result = derive(tmp) // if this throws, per-unit isolation is broken
        assertTrue(Files.exists(result.jar), "expected assembly to complete and produce a derived jar at ${result.jar}")
        assertEquals(1, result.skipped.size, "expected exactly one located skip, got: ${result.skipped}")
    }

    @Test
    fun `the other units still derive into the completed jar despite the throwing unit`(
        @TempDir tmp: Path,
    ) {
        val result = derive(tmp)
        val out = entryNames(result.jar)
        assertTrue(out.contains("kettle/robustness/GoodOne.tasty"), "GoodOne lost its .tasty: $out")
        assertTrue(out.contains("kettle/robustness/GoodTwo.tasty"), "GoodTwo lost its .tasty: $out")
        assertTrue(out.contains("kettle/robustness/GoodThree.tasty"), "GoodThree lost its .tasty: $out")
        assertFalse(
            out.contains("kettle/robustness/LensInjector.tasty"),
            "the skipped unit must not have emitted a .tasty",
        )
        assertTrue(out.contains("kettle/robustness/GoodOne.class"), "derived jar dropped an input .class entry")
        assertTrue(
            out.contains("kettle/robustness/LensInjector.class"),
            "the skipped unit's ORIGINAL .class must still ship",
        )
    }

    @Test
    fun `the emission-failure skip message names the unit and the causing exception`(
        @TempDir tmp: Path,
    ) {
        val skip = derive(tmp).skipped.single()
        assertTrue(
            skip.startsWith("kettle: "),
            "skip message must match RuntimeBackingPass's 'kettle: ' convention: $skip",
        )
        assertTrue(skip.contains("kettle.robustness.LensInjector"), "skip message must NAME the failed unit: $skip")
        assertTrue(
            skip.contains("IllegalArgumentException"),
            "skip message must name the causing exception type: $skip",
        )
    }
}

private fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also {
    ClassReader(bytes).accept(it, ClassReader.SKIP_CODE)
}

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.annotationValue(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

private fun AnnotationNode.setAnnotationValue(key: String, newValue: Any) {
    val vs = values ?: mutableListOf<Any>().also { values = it }
    for (i in 0 until vs.size / 2) {
        if (vs[i * 2] == key) {
            vs[i * 2 + 1] = newValue
            return
        }
    }
    vs.add(key)
    vs.add(newValue)
}

/**
 * The synthetic fault-injection trigger for [PerUnitEmissionRobustnessTest], targeting a CLASS-level type
 * parameter's bound (see the class KDoc above for the full rationale).
 *
 * Re-reads [classBytes]' own `@kotlin.Metadata` annotation with the SAME ASM recipe `kettle-metadata-
 * frontend`'s own `MetadataReader.kt`/`MetadataFixtures.kt` already use, decodes it with the real
 * `kotlin-metadata-jvm` library (`KotlinClassMetadata.readStrict` -- not `readLenient`, since only a
 * strict-read result can be [KotlinClassMetadata.Class.write]ten back), overwrites the CLASS's own
 * [typeParamName] type parameter's upper bound with a DANGLING `KmClassifier.TypeParameter([danglingId])`
 * reference, re-encodes via the real `write()`, and patches the class's `@Metadata` annotation values in
 * place (mirroring `MetadataFixtures.patchMetadataVersion`'s own "read node, mutate one annotation value,
 * `ClassWriter(0)`" recipe, generalized from `mv` to `k`/`mv`/`d1`/`d2`/`xi`).
 *
 * A non-frame-computing `ClassWriter(0)` is deliberate (same rationale as `MetadataFixtures.kt`): nothing
 * here touches real bytecode/control-flow, only the annotation payload, so frame computation is both
 * unnecessary and would require classloading this fixture's own not-yet-packaged classes.
 */
private fun injectDanglingClassTypeParameterBound(
    classBytes: ByteArray,
    typeParamName: String,
    danglingId: Int = 999,
): ByteArray {
    val node = classNodeOf(classBytes)
    val annotation =
        (node.visibleAnnotations ?: emptyList()).firstOrNull { it.desc == METADATA_DESC }
            ?: error("no @Metadata annotation on ${node.name}")
    val original = Metadata(
        kind = annotation.annotationValue<Int>("k"),
        metadataVersion = annotation.annotationValue<List<Int>>("mv")?.toIntArray(),
        data1 = annotation.annotationValue<List<String>>("d1")?.toTypedArray(),
        data2 = annotation.annotationValue<List<String>>("d2")?.toTypedArray(),
        extraString = annotation.annotationValue<String>("xs"),
        packageName = annotation.annotationValue<String>("pn"),
        extraInt = annotation.annotationValue<Int>("xi"),
    )
    val parsed = KotlinClassMetadata.readStrict(original) as KotlinClassMetadata.Class
    val typeParam = parsed.kmClass.typeParameters.single { it.name == typeParamName }
    typeParam.upperBounds.clear()
    typeParam.upperBounds += KmType().apply { classifier = KmClassifier.TypeParameter(danglingId) }
    val patched = parsed.write()

    annotation.setAnnotationValue("k", patched.kind)
    annotation.setAnnotationValue("mv", patched.metadataVersion.toList())
    annotation.setAnnotationValue("d1", patched.data1.toList())
    annotation.setAnnotationValue("d2", patched.data2.toList())
    annotation.setAnnotationValue("xi", patched.extraInt)

    val writer = ClassWriter(0)
    node.accept(writer)
    return writer.toByteArray()
}
