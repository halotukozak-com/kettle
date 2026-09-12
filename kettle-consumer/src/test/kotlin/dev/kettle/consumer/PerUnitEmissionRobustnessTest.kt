package dev.kettle.consumer

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata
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

private const val METADATA_DESC = "Lkotlin/Metadata;"

/**
 * ROBUST-01's regression proof, driven over the REAL `DerivedJarAssembler.assemble(...)` entry point (never
 * the private `assembleFromModule`) against a real, in-process-compiled fixture jar carrying three good units
 * and one deliberately-broken unit.
 *
 * RE-SCOPE NOTE (36-01 Task 2, 2026-09-12 -- read before "fixing" this test):
 * The ORIGINAL plan built the broken unit from a real, still-open engine gap (LENS-01: a method type
 * parameter whose bound references an enclosing class type parameter, `org.http4k.lens.LensInjector`'s real
 * shape). MEASURED (see `.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt`):
 * `kettle-mapper`'s own Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (`KotlinToScala3Mapper.kt`)
 * already intercepts every measured LensInjector-shaped Kotlin source BEFORE it ever reaches the emitter --
 * LENS-01 is no longer reachable at this catch site from any real, kotlinc-compilable source. Further
 * research (this task) found every OTHER currently-open v1.5 engine gap (FBOUND-01, COMPANION-01/02,
 * DEFAULTBRIDGE-01, VARARG-01) is likewise either refused gracefully by the mapper or degrades to a
 * non-crashing, merely-uncallable emitted shape -- NONE of them throw at emission time either. This
 * codebase's mapper-level `refuse()` coverage (`Scala3TypeMapping.unrepresentableConstruct`, the
 * `ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER`/`HIGHER_KINDED_TYPE` checks) is
 * measured to be exhaustive over every type position a real Kotlin source can drive.
 *
 * Per `36-CONTEXT.md`'s own explicitly-sanctioned fallback ("...OR a synthetic fault-injection point if
 * research finds no clean natural trigger"), this fixture instead forges ONE compiled unit's own
 * `@kotlin.Metadata` annotation (see [injectDanglingTypeParameterBound]) to give `LensInjector.inject`'s type
 * parameter `R` a DANGLING upper bound -- a type-parameter-id reference no real scope (neither `inject`'s own
 * type parameters nor `LensInjector`'s class-level ones) declares. `kettle-metadata-frontend`'s real,
 * unmodified `MetadataTypeMapper.typeParameterRef` degrades an unresolvable id gracefully into a
 * `T<id>`-named placeholder (never throws); `kettle-mapper`'s real, unmodified refuses never match that
 * placeholder's synthetic name against any real enclosing-class or method type-parameter name, so it maps
 * cleanly into `mapped.units`. It then reaches the REAL, unmodified `Scala3TreePickler.typeRef`'s
 * `requireNotNull(owner)` guard -- the EXACT throw site, and the EXACT `IllegalArgumentException` shape,
 * LENS-01 itself exercises -- because the placeholder is a type-parameter reference that is neither the
 * method's own (`methodTypeParamLabels`) nor qualifiable by an enclosing class (`owner` is deliberately
 * `null` in this self-aware bound-pickling context). This keeps the "real `assemble()` call -> real throw ->
 * real catch" bar: nothing here mocks `Scala3TastyEmitter().writeTo(...)`, touches any `src/main` file in
 * `kettle-tasty-emitter`/`kettle-mapper`, or adds a test-only hook to `DerivedJarAssembler` itself -- the
 * fault lives entirely in test-authored fixture DATA fed through the unmodified production pipeline.
 *
 * STALENESS MARKER: if a future engine-hardening phase teaches `kettle-metadata-frontend` or `kettle-mapper`
 * to detect and refuse a dangling type-parameter-id bound too (plausible, since it is the exact same "no
 * enclosing scope to qualify it" family LENS-01 belongs to), this fixture's `skipped.isNotEmpty()` assertions
 * will FAIL LOUDLY. That is the correct, expected signal to pick a new synthetic trigger -- not to delete
 * ROBUST-01's own isolation coverage.
 */
class PerUnitEmissionRobustnessTest {
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val fixtureSource =
        """
        package kettle.robustness

        class GoodOne(val x: Int) { fun describe(): String = "GoodOne(" + x + ")" }

        class GoodTwo(val y: String) { fun describe(): String = "GoodTwo(" + y + ")" }

        class GoodThree(val z: Boolean) { fun describe(): String = "GoodThree(" + z + ")" }

        // An ORDINARY, fully mapper-representable generic method -- `R` carries no explicit bound at all
        // in source. `compileFixtureJar` below forges the COMPILED metadata's own bound for `R` into a
        // dangling type-parameter-id reference after kotlinc has already produced a clean, valid class --
        // see this class's own KDoc ("RE-SCOPE NOTE") for why the fault is injected post-compilation rather
        // than written directly in this source string.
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
                        injectDanglingTypeParameterBound(bytes, functionName = "inject", typeParamName = "R")
                    } else {
                        bytes
                    }
                zos.write(toWrite)
                zos.closeEntry()
            }
        }
        return out
    }

    private fun entryNames(jar: Path): Set<String> =
        ZipFile(jar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toSet()
        }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(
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
        val result = derive(tmp) // if this THROWS, ROBUST-01 is not implemented -- that is the RED signal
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
        assertFalse(out.contains("kettle/robustness/LensInjector.tasty"), "the skipped unit must not have emitted a .tasty")
        assertTrue(out.contains("kettle/robustness/GoodOne.class"), "derived jar dropped an input .class entry")
        assertTrue(out.contains("kettle/robustness/LensInjector.class"), "the skipped unit's ORIGINAL .class must still ship")
    }

    @Test
    fun `the emission-failure skip message names the unit and the causing exception`(
        @TempDir tmp: Path,
    ) {
        val skip = derive(tmp).skipped.single()
        assertTrue(skip.startsWith("kettle: "), "skip message must match RuntimeBackingPass's 'kettle: ' convention: $skip")
        assertTrue(skip.contains("kettle.robustness.LensInjector"), "skip message must NAME the failed unit: $skip")
        assertTrue(skip.contains("IllegalArgumentException"), "skip message must name the causing exception type: $skip")
    }
}

private fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.annotationValue(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

private fun AnnotationNode.setAnnotationValue(
    key: String,
    newValue: Any,
) {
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
 * ROBUST-01's synthetic fault-injection trigger (36-01 Task 2 re-scope, see the class KDoc above for the
 * full rationale). Re-reads [classBytes]' own `@kotlin.Metadata` annotation with the SAME ASM recipe
 * `kettle-metadata-frontend`'s own `MetadataReader.kt`/`MetadataFixtures.kt` already use, decodes it with the
 * real `kotlin-metadata-jvm` library (`KotlinClassMetadata.readStrict` -- not `readLenient`, since only a
 * strict-read result can be [KotlinClassMetadata.Class.write]ten back), overwrites [functionName]'s
 * [typeParamName] type parameter's upper bound with a DANGLING `KmClassifier.TypeParameter([danglingId])`
 * reference, re-encodes via the real `write()`, and patches the class's `@Metadata` annotation values in
 * place (mirroring `MetadataFixtures.patchMetadataVersion`'s own "read node, mutate one annotation value,
 * `ClassWriter(0)`" recipe, generalized from `mv` to `k`/`mv`/`d1`/`d2`/`xi`).
 *
 * A non-frame-computing `ClassWriter(0)` is deliberate (same rationale as `MetadataFixtures.kt`): nothing
 * here touches real bytecode/control-flow, only the annotation payload, so frame computation is both
 * unnecessary and would require classloading this fixture's own not-yet-packaged classes.
 */
private fun injectDanglingTypeParameterBound(
    classBytes: ByteArray,
    functionName: String,
    typeParamName: String,
    danglingId: Int = 999,
): ByteArray {
    val node = classNodeOf(classBytes)
    val annotation =
        (node.visibleAnnotations ?: emptyList()).firstOrNull { it.desc == METADATA_DESC }
            ?: error("no @Metadata annotation on ${node.name}")
    val original =
        Metadata(
            kind = annotation.annotationValue<Int>("k"),
            metadataVersion = annotation.annotationValue<List<Int>>("mv")?.toIntArray(),
            data1 = annotation.annotationValue<List<String>>("d1")?.toTypedArray(),
            data2 = annotation.annotationValue<List<String>>("d2")?.toTypedArray(),
            extraString = annotation.annotationValue<String>("xs"),
            packageName = annotation.annotationValue<String>("pn"),
            extraInt = annotation.annotationValue<Int>("xi"),
        )
    val parsed = KotlinClassMetadata.readStrict(original) as KotlinClassMetadata.Class
    val function = parsed.kmClass.functions.single { it.name == functionName }
    val typeParam = function.typeParameters.single { it.name == typeParamName }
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
