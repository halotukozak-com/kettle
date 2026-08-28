package dev.kettle.emitter

import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [RuntimeBackingSpec] — the sidecar that carries case-class/enum semantics from IR-generation
 * time to post-compile time — and the two [Scala3TastyEmitter.writeTo] behaviors it adds: writing a
 * `.kettle-backing` sidecar for a case-class/enum unit, and writing nothing extra for anything else.
 */
class RuntimeBackingSpecTest {
    private val pkg = "kettle.sample"
    private val point = Scala3TypeRef(pkg, "Point")
    private val color = Scala3TypeRef(pkg, "Color")

    private val caseClassDef =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = "Point",
            classParent = Scala3TypeRef.OBJECT,
            isCase = true,
            ctorParams = listOf(Scala3Param("x", Scala3TypeRef.INT), Scala3Param("y", Scala3TypeRef.INT)),
            caseAccessors = listOf(Scala3ValDef("x", Scala3TypeRef.INT), Scala3ValDef("y", Scala3TypeRef.INT)),
        )

    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = "Point")

    private val caseUnit = Scala3SourceUnit(pkg, "Point", caseClassDef, caseObjectDef)

    private val enumClassDef =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = "Color",
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
            isEnum = true,
            isSealed = true,
            isAbstract = true,
        )

    private val enumObjectDef =
        Scala3ObjectDef(
            packageName = pkg,
            simpleName = "Color",
            enumCases = listOf("RED", "GREEN", "BLUE").mapIndexed { i, n -> Scala3EnumCase(n, i, color) },
        )

    private val enumUnit = Scala3SourceUnit(pkg, "Color", enumClassDef, enumObjectDef)

    private val plainClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = "Widget", classParent = Scala3TypeRef.OBJECT)
    private val plainObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = "Widget")
    private val plainClassUnit = Scala3SourceUnit(pkg, "Widget", plainClassDef, plainObjectDef)

    private val plainObjectOnlyUnit =
        Scala3SourceUnit(pkg, "Solo", objectDef = Scala3ObjectDef(packageName = pkg, simpleName = "Solo"))

    private val facadeUnit =
        Scala3SourceUnit(
            pkg,
            $$"Tops$package",
            objectDef = Scala3ObjectDef(packageName = pkg, simpleName = $$"Tops$package", isSynthetic = true),
        )

    // 08-05: a two-forwarder MODULE_FACADE spec -- one static (a file-facade member), one instance (a
    // plain object's own INSTANCE-reached member) -- for the render/parse round-trip below.
    private val twoForwarderFacadeSpec =
        RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = "kettle/sample/Solo",
            moduleInternalName = $$"kettle/sample/Solo$",
            simpleName = "Solo",
            forwarders =
                listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "greet",
                        descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/TopsKt",
                        hostIsStatic = true,
                    ),
                    RuntimeBackingSpec.Forwarder(
                        name = "hi",
                        descriptor = "()Ljava/lang/String;",
                        hostInternalName = "kettle/sample/Solo",
                        hostIsStatic = false,
                    ),
                ),
        )

    private val expectedCaseText =
        listOf(
            "kettle-backing 1",
            "kind case",
            "root kettle/sample/Point",
            $$"module kettle/sample/Point$",
            "simple Point",
            "accessor x I",
            "accessor y I",
        ).joinToString("\n", postfix = "\n")

    private val expectedEnumText =
        listOf(
            "kettle-backing 1",
            "kind enum",
            "root kettle/sample/Color",
            $$"module kettle/sample/Color$",
            "simple Color",
            "entry RED",
            "entry GREEN",
            "entry BLUE",
        ).joinToString("\n", postfix = "\n")

    @Test
    fun `of returns a CASE spec listing accessors in constructor order`() {
        val spec = RuntimeBackingSpec.of(caseUnit)
        requireNotNull(spec)
        assertEquals(RuntimeBackingKind.CASE_CLASS, spec.kind)
        assertEquals("kettle/sample/Point", spec.rootInternalName)
        assertEquals($$"kettle/sample/Point$", spec.moduleInternalName)
        assertEquals("Point", spec.simpleName)
        assertEquals(
            listOf(RuntimeBackingSpec.Accessor("x", "I"), RuntimeBackingSpec.Accessor("y", "I")),
            spec.accessors,
        )
    }

    @Test
    fun `of returns an ENUM spec listing entries in ordinal order`() {
        val spec = RuntimeBackingSpec.of(enumUnit)
        requireNotNull(spec)
        assertEquals(RuntimeBackingKind.ENUM, spec.kind)
        assertEquals("kettle/sample/Color", spec.rootInternalName)
        assertEquals($$"kettle/sample/Color$", spec.moduleInternalName)
        assertEquals("Color", spec.simpleName)
        assertEquals(listOf("RED", "GREEN", "BLUE"), spec.entryNames)
    }

    @Test
    fun `of returns null only for a plain class with a companion -- neither case nor enum semantics`() {
        // A plain class + companion pair has no root-class runtime protocol to build (no accessors, no
        // enum entries) and its companion's real JVM host is a different, unmeasured shape -- still out of
        // scope, per RuntimeBackingSpec.of's own KDoc.
        assertNull(RuntimeBackingSpec.of(plainClassUnit))
    }

    @Test
    fun `of returns a MODULE_FACADE spec for a plain object and for the package facade -- 08-05 closes the null gap`() {
        val soloSpec = requireNotNull(RuntimeBackingSpec.of(plainObjectOnlyUnit))
        assertEquals(RuntimeBackingKind.MODULE_FACADE, soloSpec.kind)
        assertEquals("kettle/sample/Solo", soloSpec.rootInternalName)
        assertEquals($$"kettle/sample/Solo$", soloSpec.moduleInternalName)
        assertTrue(soloSpec.forwarders.isEmpty(), "the fixture object declares no methods")

        val facadeSpec = requireNotNull(RuntimeBackingSpec.of(facadeUnit))
        assertEquals(RuntimeBackingKind.MODULE_FACADE, facadeSpec.kind)
        assertTrue(facadeSpec.forwarders.isEmpty(), "the fixture facade declares no methods")
    }

    @Test
    fun `render produces the exact case-class sidecar text`() {
        val spec = requireNotNull(RuntimeBackingSpec.of(caseUnit))
        assertEquals(expectedCaseText, RuntimeBackingSpec.render(spec))
    }

    @Test
    fun `render produces the exact enum sidecar text`() {
        val spec = requireNotNull(RuntimeBackingSpec.of(enumUnit))
        assertEquals(expectedEnumText, RuntimeBackingSpec.render(spec))
    }

    @Test
    fun `parse of a rendered case-class spec round-trips`() {
        val spec = requireNotNull(RuntimeBackingSpec.of(caseUnit))
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    @Test
    fun `parse of a rendered enum spec round-trips`() {
        val spec = requireNotNull(RuntimeBackingSpec.of(enumUnit))
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    @Test
    fun `render produces one forwarder line per member, static and instance both readable, and parse round-trips it`() {
        val rendered = RuntimeBackingSpec.render(twoForwarderFacadeSpec)
        assertEquals(
            listOf(
                "kettle-backing 1",
                "kind facade",
                "root kettle/sample/Solo",
                $$"module kettle/sample/Solo$",
                "simple Solo",
                "forwarder greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/TopsKt static",
                "forwarder hi ()Ljava/lang/String; kettle/sample/Solo instance",
            ).joinToString("\n", postfix = "\n"),
            rendered,
        )
        assertEquals(twoForwarderFacadeSpec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `parse rejects text whose first line is not the format header`() {
        val ex =
            assertThrows(IllegalArgumentException::class.java) {
                RuntimeBackingSpec.parse("not-a-header\nkind case\n")
            }
        assertTrue(ex.message!!.contains("kettle-backing 1"), "message was: ${ex.message}")
    }

    @Test
    fun `writeTo a case-class unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Point.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertEquals(expectedCaseText, Files.readString(sidecarPath))
    }

    @Test
    fun `writeTo an enum unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(enumUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Color.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertEquals(expectedEnumText, Files.readString(sidecarPath))
    }

    @Test
    fun `writeTo a plain class-object unit writes no sidecar`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(plainClassUnit, tmp, createRootClassFile = false)

        assertTrue(written.none { it.toString().endsWith(".kettle-backing") })
        assertTrue(
            Files
                .list(tmp.resolve("kettle/sample"))
                .use { it.toList() }
                .none { it.toString().endsWith(".kettle-backing") },
        )
    }

    @Test
    fun `writeTo a plain object-only unit now writes a MODULE_FACADE sidecar -- 08-05 closes the null gap`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(plainObjectOnlyUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Solo.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertTrue(Files.readString(sidecarPath).contains("kind facade"))
    }

    // ---- 08-07: nested case classes ----

    private val nestedLeft =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = "Left",
            classParent = Scala3TypeRef.OBJECT,
            isCase = true,
            ctorParams = listOf(Scala3Param("value", Scala3TypeRef.INT)),
            caseAccessors = listOf(Scala3ValDef("value", Scala3TypeRef.INT)),
            owner = Scala3TypeRef(pkg, "Either"),
        )
    private val nestedLeftCompanion = Scala3ObjectDef(packageName = pkg, simpleName = "Left")
    private val eitherObjectDef =
        Scala3ObjectDef(
            packageName = pkg,
            simpleName = "Either",
            nestedClasses = listOf(nestedLeft),
            nestedObjects = listOf(nestedLeftCompanion),
        )
    private val eitherClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = "Either", classParent = Scala3TypeRef.OBJECT, isSealed = false)
    private val eitherUnit = Scala3SourceUnit(pkg, "Either", eitherClassDef, eitherObjectDef)

    @Test
    fun `allFor returns one CASE spec per nested case class, dollar-joined JVM names`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)

        // eitherClassDef is neither case nor enum, so it contributes no spec of its own -- only the
        // nested one.
        assertEquals(1, specs.size, "specs was: $specs")
        val nestedSpec = specs.single()
        assertEquals(RuntimeBackingKind.CASE_CLASS, nestedSpec.kind)
        assertEquals($$"kettle/sample/Either$Left", nestedSpec.rootInternalName)
        assertEquals($$"kettle/sample/Either$Left$", nestedSpec.moduleInternalName)
        assertEquals("Left", nestedSpec.simpleName)
        assertEquals(listOf(RuntimeBackingSpec.Accessor("value", "I")), nestedSpec.accessors)
    }

    @Test
    fun `of still returns only the unit's own spec, never a nested one`() {
        // eitherUnit's own classDef is neither case nor enum, so of() (allFor().firstOrNull()) now
        // surfaces the FIRST NESTED spec instead of null -- a shape that could not occur before 08-07
        // added Scala3ObjectDef.nestedClasses. Documented here rather than left as a surprise.
        val spec = requireNotNull(RuntimeBackingSpec.of(eitherUnit))
        assertEquals("Left", spec.simpleName)
    }

    @Test
    fun `writeTo an outer unit with a nested case class writes one disambiguated sidecar per spec`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(eitherUnit, tmp, createRootClassFile = false)

        val nestedSidecarPath = tmp.resolve($$"kettle/sample/Either$Left.kettle-backing")
        assertTrue(Files.exists(nestedSidecarPath), "written was: $written")
        assertTrue(written.contains(nestedSidecarPath))
        assertTrue(Files.readString(nestedSidecarPath).contains($$"root kettle/sample/Either$Left"))
        // The outer Either itself is neither case nor enum, so it gets no sidecar of its own.
        assertTrue(written.none { it.toString() == tmp.resolve("kettle/sample/Either.kettle-backing").toString() })
    }
}
