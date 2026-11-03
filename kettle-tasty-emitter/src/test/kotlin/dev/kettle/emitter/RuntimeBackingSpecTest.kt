package dev.kettle.emitter

import dev.kettle.emitter.classfile.DefaultReceiverSource
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.allFor
import dev.kettle.emitter.classfile.of
import dev.kettle.emitter.classfile.parse
import dev.kettle.emitter.classfile.render
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3EnumRoot
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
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
    private val pkg = Name("kettle.sample")
    private val point = Scala3TypeRef(pkg, Name("Point"))
    private val color = Scala3TypeRef(pkg, Name("Color"))
    private val function1 = Scala3TypeRef(Name("kotlin.jvm.functions"), Name("Function1"))
    private val function3 = Scala3TypeRef(Name("kotlin.jvm.functions"), Name("Function3"))

    private val caseClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = Name("Point"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(
            caseAccessors = [Scala3ValDef(Name("x"), Scala3TypeRef.INT), Scala3ValDef(Name("y"), Scala3TypeRef.INT)],
        ),
        ctorParams = [Scala3Param(Name("x"), Scala3TypeRef.INT), Scala3Param(Name("y"), Scala3TypeRef.INT)],
    )

    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Point"))

    private val caseUnit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, caseObjectDef)

    private val enumClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = Name("Color"),
        classParent = Scala3TypeRef.OBJECT,
        traitParents = [Scala3TypeRef.REFLECT_ENUM],
        kind = Scala3EnumRoot,
        isSealed = true,
        isAbstract = true,
    )

    private val enumObjectDef = Scala3ObjectDef(
        packageName = pkg,
        simpleName = Name("Color"),
        enumCases = ["RED", "GREEN", "BLUE"].mapIndexed { i, n -> Scala3EnumCase(Name(n), i, color) },
    )

    private val enumUnit = Scala3SourceUnit(pkg, Name("Color"), enumClassDef, enumObjectDef)

    private val plainClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = Name("Widget"), classParent = Scala3TypeRef.OBJECT)
    private val plainObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Widget"))
    private val plainClassUnit = Scala3SourceUnit(pkg, Name("Widget"), plainClassDef, plainObjectDef)

    private val plainObjectOnlyUnit =
        Scala3SourceUnit(pkg, Name("Solo"), objectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Solo")))

    private val facadeUnit = Scala3SourceUnit(
        pkg,
        Name($$"Tops$package"),
        objectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name($$"Tops$package"), isSynthetic = true),
    )

    // 08-05: a two-forwarder MODULE_FACADE spec -- one static (a file-facade member), one instance (a
    // plain object's own INSTANCE-reached member) -- for the render/parse round-trip below.
    private val twoForwarderFacadeSpec = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = Name("kettle/sample/Solo"),
        moduleInternalName = Name($$"kettle/sample/Solo$"),
        simpleName = Name("Solo"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = Name("greet"),
                    descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                    hostInternalName = Name("kettle/sample/TopsKt"),
                    hostIsStatic = true,
                ),
                RuntimeBackingSpec.Forwarder(
                    name = Name("hi"),
                    descriptor = Name("()Ljava/lang/String;"),
                    hostInternalName = Name("kettle/sample/Solo"),
                    hostIsStatic = false,
                ),
            ],
            defaultForwarders = [],
        ),
    )

    private val expectedCaseText = [
        "kettle-backing 1",
        "kind case",
        "root kettle/sample/Point",
        $$"module kettle/sample/Point$",
        "simple Point",
        "accessor x I",
        "accessor y I",
    ].joinToString("\n", postfix = "\n")

    private val expectedEnumText = [
        "kettle-backing 1",
        "kind enum",
        "root kettle/sample/Color",
        $$"module kettle/sample/Color$",
        "simple Color",
        "entry RED",
        "entry GREEN",
        "entry BLUE",
    ].joinToString("\n", postfix = "\n")

    @Test
    fun `of returns a CASE spec listing accessors in constructor order`() {
        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(caseUnit)))
        assertEquals("kettle/sample/Point", spec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Point$", spec.moduleInternalName?.toString())
        assertEquals("Point", spec.simpleName.toString())
        assertEquals(
            listOf(RuntimeBackingSpec.Accessor(Name("x"), Name("I")), RuntimeBackingSpec.Accessor(Name("y"), Name("I"))),
            spec.accessors,
        )
    }

    @Test
    fun `of returns an ENUM spec listing entries in ordinal order`() {
        val spec =
            assertInstanceOf(RuntimeBackingSpec.EnumClass::class.java, requireNotNull(RuntimeBackingSpec.of(enumUnit)))
        assertEquals("kettle/sample/Color", spec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Color$", spec.moduleInternalName?.toString())
        assertEquals("Color", spec.simpleName.toString())
        assertEquals(listOf("RED", "GREEN", "BLUE"), spec.entryNames)
    }

    @Test
    fun `of returns a MODULE_FACADE spec for a plain class's own companion -- neither case nor enum semantics`() {
        // Fixed: a plain class + companion pair previously
        // built NO spec at all for the companion, a real, reproduced NoSuchFieldError: MODULE$ at the
        // consumer's runtime the moment ANY companion member was called. `allFor` now builds a
        // companionFacadeSpec independent of ownSpec (which stays null here -- the fixture's plain class
        // has no properties of its own, only a companion).
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(plainClassUnit)),
            )
        assertEquals("kettle/sample/Widget", spec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Widget$", spec.moduleInternalName?.toString())
        assertTrue(spec.facade.forwarders.isEmpty(), "the fixture companion declares no methods")
    }

    @Test
    fun `of returns a MODULE_FACADE spec for a plain object and for the package facade -- 08-05 closes the null gap`() {
        val soloSpec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(plainObjectOnlyUnit)),
            )
        assertEquals("kettle/sample/Solo", soloSpec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Solo$", soloSpec.moduleInternalName?.toString())
        assertTrue(soloSpec.facade.forwarders.isEmpty(), "the fixture object declares no methods")

        val facadeSpec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnit)),
            )
        assertTrue(facadeSpec.facade.forwarders.isEmpty(), "the fixture facade declares no methods")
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
                "forwarder greet greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/TopsKt static",
                "forwarder hi hi ()Ljava/lang/String; kettle/sample/Solo instance",
            ).joinToString("\n", postfix = "\n"),
            rendered,
        )
        assertEquals(twoForwarderFacadeSpec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `render uses the forwarder's hostName, not its name, when the two differ -- FIDELITY-10`() {
        // A property-derived forwarder (defaultOrigin -> getDefaultOrigin): the module's own forwarding
        // method must still be named `defaultOrigin` (the Scala-visible identity), but the sidecar's
        // forwarder line must carry BOTH names so the real host lookup targets `getDefaultOrigin`.
        val propertyForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Tops$package"),
            moduleInternalName = Name($$"kettle/sample/Tops$package$"),
            simpleName = Name($$"Tops$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("defaultOrigin"),
                        descriptor = Name("()Lkettle/sample/Point;"),
                        hostInternalName = Name("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                        hostName = Name("getDefaultOrigin"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(propertyForwarderSpec)
        assertTrue(
            rendered.contains(
                "forwarder defaultOrigin getDefaultOrigin ()Lkettle/sample/Point; kettle/sample/TopsKt static",
            ),
            "rendered was: $rendered",
        )
        assertEquals(propertyForwarderSpec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `render carries the optional mangled token, and parse round-trips it -- VALCLASS-01`() {
        val mangledForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Meters$package"),
            moduleInternalName = Name($$"kettle/sample/Meters$package$"),
            simpleName = Name("Meters"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("stretch"),
                        descriptor = Name("(D)D"),
                        hostInternalName = Name("kettle/sample/MetersKt"),
                        hostIsStatic = true,
                        hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(mangledForwarderSpec)
        assertTrue(
            rendered.contains("forwarder stretch stretch (D)D kettle/sample/MetersKt static mangled"),
            "rendered was: $rendered",
        )
        assertEquals(mangledForwarderSpec, RuntimeBackingSpec.parse(rendered))
        // A pre-17-02 line with no trailing token still parses as EXACT.
        val legacy = assertInstanceOf(
            RuntimeBackingSpec.ModuleFacade::class.java,
            RuntimeBackingSpec.parse(rendered.replace(" static mangled", " static")),
        )
        assertEquals(
            RuntimeBackingSpec.HostNameResolution.EXACT,
            legacy.facade.forwarders
                .single()
                .hostNameResolution,
        )
    }

    @Test
    fun `render carries the optional companion suffix, and parse round-trips it -- FIDELITY-09`() {
        val companionForwarderSpec = RuntimeBackingSpec.CaseClass(
            rootInternalName = Name("kettle/sample/Point"),
            moduleInternalName = Name($$"kettle/sample/Point$"),
            simpleName = Name("Point"),
            accessors = [RuntimeBackingSpec.Accessor(Name("x"), Name("I"))],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("origin"),
                        descriptor = Name("()Lkettle/sample/Point;"),
                        hostInternalName = Name($$"kettle/sample/Point$Companion"),
                        hostIsStatic = false,
                        companionOuterInternalName = Name("kettle/sample/Point"),
                        companionFieldName = Name("Companion"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(companionForwarderSpec)
        assertTrue(
            rendered.contains(
                $$"forwarder origin origin ()Lkettle/sample/Point; kettle/sample/Point$Companion instance " +
                    "companion kettle/sample/Point Companion",
            ),
            "rendered was: $rendered",
        )
        assertEquals(companionForwarderSpec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `a relocated companion apply's default forwarder targets the real host name, not apply`() {
        // A top-level `fun Cfg(from: Cfg = ..., width: Int)` re-homed onto Cfg's own companion as `apply`:
        // the full-arity overload's forwarder already targets its real host (jvmMethodName = Name("Cfg")) via the
        // pre-existing Forwarder.hostName path -- the reduced-arity overload's DefaultForwarder must target
        // that SAME real host for its `$default` call, not the Scala-visible method name `apply`.
        val cfg = Scala3TypeRef(pkg, Name("Cfg"))
        val full = Scala3DefDef(
            name = Name("apply"),
            returnType = cfg,
            params = [Scala3Param(Name("from"), cfg), Scala3Param(Name("width"), Scala3TypeRef.INT)],
            jvmMethodName = Name("Cfg"),
            jvmOwnerInternalName = Name("kettle/sample/CfgFactoryKt"),
            jvmOwnerIsStatic = true,
        )
        val reduced = full.copy(
            params = [Scala3Param(Name("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(Name("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, Name("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, Name("Cfg"), methods = [full, reduced])
        val unit = Scala3SourceUnit(pkg, Name("Cfg"), classDef, objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))

        val defaultForwarder = spec.facade.defaultForwarders.single()
        assertEquals(Name("apply"), defaultForwarder.name)
        assertEquals(Name("Cfg"), defaultForwarder.hostName)
        assertEquals(Name("kettle/sample/CfgFactoryKt"), defaultForwarder.hostInternalName)
        assertEquals(DefaultReceiverSource.NONE, defaultForwarder.receiverSource)
        assertEquals(
            Name("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
            defaultForwarder.defaultMethodDescriptor,
        )

        // Pins the already-working full-arity path as the reference this new field must match.
        val fullArityForwarder = spec.facade.forwarders.single { it.name == Name("apply") }
        assertEquals(Name("Cfg"), fullArityForwarder.hostName)
        assertTrue(fullArityForwarder.hostIsStatic)
    }

    @Test
    fun `a default forwarder whose host name equals its name renders byte-identically to before`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Greet$package"),
            moduleInternalName = Name($$"kettle/sample/Greet$package$"),
            simpleName = Name("Greet"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/GreetKt"),
                        defaultMethodDescriptor = Name($$"(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = ["Ljava/lang/String;"],
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        val line = rendered.lines().single { it.startsWith("defaultforward ") }
        assertEquals(
            $$"defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
                "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;",
            line,
        )
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `a diverging default-forwarder host name survives render and parse`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Cfg$package"),
            moduleInternalName = Name($$"kettle/sample/Cfg$package$"),
            simpleName = Name("Cfg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = Name("apply"),
                        hostName = Name("Cfg"),
                        descriptor = Name("(I)Lkettle/sample/Cfg;"),
                        hostInternalName = Name("kettle/sample/CfgFactoryKt"),
                        defaultMethodDescriptor = Name("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = ["Lkettle/sample/Cfg;"],
                    ),
                    RuntimeBackingSpec.DefaultForwarder(
                        name = Name("apply"),
                        hostName = Name("make"),
                        descriptor = Name("()Lkettle/sample/Widget;"),
                        hostInternalName = Name($$"kettle/sample/Widget$Companion"),
                        defaultMethodDescriptor = Name($$"(Lkettle/sample/Widget$Companion;ILjava/lang/Object;)Lkettle/sample/Widget;"),
                        receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
                        mask = 1,
                        droppedParamDescriptors = ["I"],
                        companionOuterInternalName = Name("kettle/sample/Widget"),
                        companionFieldName = Name("Companion"),
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        val lines = rendered.lines().filter { it.startsWith("defaultforward ") }
        assertEquals(2, lines.size)
        assertTrue(lines[0].endsWith(" host Cfg"), "rendered was: ${lines[0]}")
        assertTrue(lines[1].endsWith(" host make"), "rendered was: ${lines[1]}")
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `a legacy defaultforward line without a host token parses with hostName equal to name`() {
        // A sidecar written before this field existed never carried a host token -- the diverging-name
        // shape above (the `Json`-relocation fix) is precisely what the token was added for.
        val legacyText = [
            "kettle-backing 1",
            "kind facade",
            "root kettle/sample/Greet",
            $$"module kettle/sample/Greet$",
            "simple Greet",
            $$"defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
                "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;",
        ].joinToString("\n", postfix = "\n")
        val parsed = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, RuntimeBackingSpec.parse(legacyText))
        val forwarder = parsed.facade.defaultForwarders.single()
        assertEquals(Name("greet"), forwarder.name)
        assertEquals(Name("greet"), forwarder.hostName)
    }

    @Test
    fun `a value-class-mangled default forwarder keeps targeting its Kotlin name`() {
        val cfg = Scala3TypeRef(pkg, Name("Cfg"))
        val full = Scala3DefDef(
            name = Name("apply"),
            returnType = cfg,
            params = [Scala3Param(Name("from"), cfg), Scala3Param(Name("width"), Scala3TypeRef.INT)],
            jvmMethodName = Name($$"Cfg-abc123"),
            jvmOwnerInternalName = Name("kettle/sample/CfgFactoryKt"),
            jvmOwnerIsStatic = true,
            valueClassMangledHost = true,
        )
        val reduced = full.copy(
            params = [Scala3Param(Name("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(Name("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, Name("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, Name("Cfg"), methods = [full, reduced])
        val unit = Scala3SourceUnit(pkg, Name("Cfg"), classDef, objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val defaultForwarder = spec.facade.defaultForwarders.single()
        assertEquals(Name("apply"), defaultForwarder.name)
        assertEquals(Name("apply"), defaultForwarder.hostName)
    }

    @Test
    fun `an @JvmName-renamed top-level function's default forwarder targets the JVM name`() {
        val reduced = Scala3DefDef(
            name = Name("greet"),
            returnType = Scala3TypeRef.UNIT,
            jvmMethodName = Name("hello"),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("title"), Scala3TypeRef.STRING)],
                mask = 1,
            ),
        )
        val facade = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Tops$package"),
            isSynthetic = true,
            jvmFacadeInternalName = Name("kettle/sample/TopsKt"),
            methods = listOf(reduced),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Tops$package"), objectDef = facade)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val defaultForwarder = spec.facade.defaultForwarders.single()
        assertEquals(Name("greet"), defaultForwarder.name)
        assertEquals(Name("hello"), defaultForwarder.hostName)
    }

    @Test
    fun `parse rejects text whose first line is not the format header`() {
        val ex = assertThrows(IllegalArgumentException::class.java) {
            RuntimeBackingSpec.parse("not-a-header\nkind case\n")
        }
        assertTrue(ex.message!!.contains("kettle-backing 1"), "message was: ${ex.message}")
    }

    // scalac keeps Lscala/runtime/Nothing$; on the facade side while kotlinc's real host erases Nothing to
    // java.lang.Void -- the SAME shape of divergence a vararg or a suspend direct-bridge already explains.
    @Test
    fun `a Forwarder whose facade and host differ only by Nothing versus Void is accepted`() {
        RuntimeBackingSpec.Forwarder(
            name = Name("boom"),
            descriptor = Name("(Ljava/lang/String;)Lscala/runtime/Nothing\$;"),
            hostInternalName = Name("p/BoomKt"),
            hostIsStatic = true,
            hostDescriptor = Name("(Ljava/lang/String;)Ljava/lang/Void;"),
        )
    }

    @Test
    fun `a Forwarder with an unexplained facade and host divergence is still rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeBackingSpec.Forwarder(
                name = Name("bad"),
                descriptor = Name("(I)V"),
                hostInternalName = Name("p/BadKt"),
                hostIsStatic = true,
                hostDescriptor = Name("(J)V"),
            )
        }
    }

    @Test
    fun `writeTo a case-class unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Point.case_class.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertEquals(expectedCaseText, Files.readString(sidecarPath))
    }

    @Test
    fun `writeTo an enum unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(enumUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Color.enum.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertEquals(expectedEnumText, Files.readString(sidecarPath))
    }

    @Test
    fun `writeTo a plain class-object unit now writes a MODULE_FACADE sidecar for its companion -- companion-facade gap closed 2026-08-29`(
        @TempDir tmp: Path,
    ) {
        // Mirrors `writeTo a plain object-only unit now writes a MODULE_FACADE sidecar` right below: a
        // plain class's own companion previously got NO spec at all (see `allFor`'s `companionFacadeSpec`
        // KDoc) -- now it does, exactly like a plain top-level object.
        val written = Scala3TastyEmitter().writeTo(plainClassUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Widget.module_facade.kettle-backing")
        assertTrue(Files.exists(sidecarPath), "written was: $written")
        assertTrue(written.contains(sidecarPath))
        assertTrue(Files.readString(sidecarPath).contains("kind facade"))
    }

    @Test
    fun `writeTo a plain object-only unit now writes a MODULE_FACADE sidecar -- 08-05 closes the null gap`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(plainObjectOnlyUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Solo.module_facade.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertTrue(written.contains(sidecarPath))
        assertTrue(Files.readString(sidecarPath).contains("kind facade"))
    }

    // ---- 08-07: nested case classes ----

    private val nestedLeft = Scala3ClassDef(
        packageName = pkg,
        simpleName = Name("Left"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("value"), Scala3TypeRef.INT)]),
        ctorParams = [Scala3Param(Name("value"), Scala3TypeRef.INT)],
        owner = Scala3TypeRef(pkg, Name("Either")),
    )
    private val nestedLeftCompanion = Scala3ObjectDef(packageName = pkg, simpleName = Name("Left"))
    private val eitherObjectDef = Scala3ObjectDef(
        packageName = pkg,
        simpleName = Name("Either"),
        nestedClasses = [nestedLeft],
        nestedObjects = [nestedLeftCompanion],
    )
    private val eitherClassDef =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Either"),
            classParent = Scala3TypeRef.OBJECT,
            isSealed = false,
        )
    private val eitherUnit = Scala3SourceUnit(pkg, Name("Either"), eitherClassDef, eitherObjectDef)

    @Test
    fun `allFor returns one CASE spec per nested case class, dollar-joined JVM names, plus the outer companion's own MODULE_FACADE spec`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)

        // eitherClassDef is neither case nor enum, so it contributes no ownSpec of its own -- but it DOES
        // have a companion (eitherObjectDef), so `allFor` now also builds that companion's own
        // MODULE_FACADE spec (companion-facade gap closed 2026-08-29), listed BEFORE the nested one.
        assertEquals(2, specs.size, "specs was: $specs")
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        assertEquals($$"kettle/sample/Either$Left", nestedSpec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Either$Left$", nestedSpec.moduleInternalName?.toString())
        assertEquals("Left", nestedSpec.simpleName.toString())
        assertEquals(listOf(RuntimeBackingSpec.Accessor(Name("value"), Name("I"))), nestedSpec.accessors)

        val companionSpec = specs.filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        assertEquals("kettle/sample/Either", companionSpec.rootInternalName.toString())
    }

    @Test
    fun `of now returns the unit's OWN companion facade spec, never a nested one -- companion-facade gap closed 2026-08-29`() {
        // Before the companion-facade fix, eitherUnit's own classDef (neither case nor enum, no properties)
        // contributed no spec at all, so of() (allFor().firstOrNull()) fell through to the FIRST NESTED
        // spec instead. Now `allFor` lists the unit's OWN companion facade spec first, so of() returns
        // THAT -- matching its own documented contract ("for unit's OWN root/companion pair only -- never
        // a nested one"), a genuine improvement, not a regression to explain away.
        val spec = requireNotNull(RuntimeBackingSpec.of(eitherUnit))
        assertEquals("Either", spec.simpleName.toString())
        assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, spec)
    }

    @Test
    fun `writeTo an outer unit with a nested case class writes one disambiguated sidecar per spec`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(eitherUnit, tmp, createRootClassFile = false)

        val nestedSidecarPath = tmp.resolve($$"kettle/sample/Either$Left.case_class.kettle-backing")
        assertTrue(Files.exists(nestedSidecarPath), "written was: $written")
        assertTrue(written.contains(nestedSidecarPath))
        assertTrue(Files.readString(nestedSidecarPath).contains($$"root kettle/sample/Either$Left"))

        // The outer Either itself is neither case nor enum, but it DOES have a companion (eitherObjectDef)
        // -- companion-facade gap closed 2026-08-29 -- so it now ALSO gets its own sidecar.
        val outerSidecarPath = tmp.resolve("kettle/sample/Either.module_facade.kettle-backing")
        assertTrue(Files.exists(outerSidecarPath), "written was: $written")
        assertTrue(written.contains(outerSidecarPath))
        assertTrue(Files.readString(outerSidecarPath).contains("root kettle/sample/Either"))
    }

    // ---- FIDELITY-15: nested plain (non-case) classes ----

    private val nestedInner = Scala3ClassDef(
        packageName = pkg,
        simpleName = Name("Inner"),
        classParent = Scala3TypeRef.OBJECT,
        values = [
            Scala3ValDef(Name("count"), Scala3TypeRef.INT),
            Scala3ValDef(Name("label"), Scala3TypeRef.STRING, isMutable = true),
        ],
        owner = Scala3TypeRef(pkg, Name("Outer")),
    )
    private val outerObjectDefWithPlainInner = Scala3ObjectDef(
        packageName = pkg,
        simpleName = Name("Outer"),
        nestedClasses = [nestedInner],
    )
    private val outerClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = Name("Outer"), classParent = Scala3TypeRef.OBJECT)
    private val outerUnit = Scala3SourceUnit(pkg, Name("Outer"), outerClassDef, outerObjectDefWithPlainInner)

    @Test
    fun `allFor gives a nested plain class a PLAIN_ACCESSORS spec, dollar-joined JVM name`() {
        val specs = RuntimeBackingSpec.allFor(outerUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.PlainAccessors>().single()
        assertEquals($$"kettle/sample/Outer$Inner", nestedSpec.rootInternalName.toString())
        assertNull(nestedSpec.moduleInternalName?.toString())
        assertEquals("Inner", nestedSpec.simpleName.toString())
        assertEquals(
            listOf(
                RuntimeBackingSpec.Accessor(Name("count"), Name("I")),
                RuntimeBackingSpec.Accessor(Name("label"), Name("Ljava/lang/String;"), isMutable = true),
            ),
            nestedSpec.accessors,
        )
    }

    @Test
    fun `allFor gives a nested plain class with no properties no spec at all`() {
        val emptyInner = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Empty"),
            classParent = Scala3TypeRef.OBJECT,
            owner = Scala3TypeRef(pkg, Name("Outer")),
        )
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Outer"), nestedClasses = [emptyInner])
        val unit = Scala3SourceUnit(pkg, Name("Outer"), outerClassDef, objectDef)
        assertTrue(RuntimeBackingSpec.allFor(unit).none { it is RuntimeBackingSpec.PlainAccessors })
    }

    @Test
    fun `allFor gives a nested trait with values no PLAIN_ACCESSORS spec`() {
        val traitWithValues = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Traity"),
            kind = Scala3Trait,
            values = [Scala3ValDef(Name("x"), Scala3TypeRef.INT)],
            owner = Scala3TypeRef(pkg, Name("Outer")),
        )
        val objectDef =
            Scala3ObjectDef(packageName = pkg, simpleName = Name("Outer"), nestedClasses = [traitWithValues])
        val unit = Scala3SourceUnit(pkg, Name("Outer"), outerClassDef, objectDef)
        assertTrue(RuntimeBackingSpec.allFor(unit).none { it is RuntimeBackingSpec.PlainAccessors })
    }

    @Test
    fun `the pre-existing nested case class still gets the same CASE spec after generalizing to plain classes`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        assertEquals($$"kettle/sample/Either$Left", nestedSpec.rootInternalName.toString())
        assertEquals($$"kettle/sample/Either$Left$", nestedSpec.moduleInternalName?.toString())
        assertEquals("Left", nestedSpec.simpleName.toString())
        assertEquals(listOf(RuntimeBackingSpec.Accessor(Name("value"), Name("I"))), nestedSpec.accessors)
    }

    // ---- forwarders/accessors this project's own example project surfaced as missing ----

    @Test
    fun `FIDELITY-10 -- a facade's val property gets a forwarder whose hostName is the getter convention name`() {
        // A top-level `val defaultOrigin: Point`, mapped exactly the way KotlinToScala3Mapper.mapFile does:
        // Scala3ObjectDef.values carries it, jvmOwnerInternalName pointing at the real file-facade host.
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Tops$package"),
            isSynthetic = true,
            values = listOf(
                Scala3ValDef(
                    Name("defaultOrigin"),
                    point,
                    jvmOwnerInternalName = Name("kettle/sample/TopsKt"),
                    jvmOwnerIsStatic = true,
                ),
            ),
            jvmFacadeInternalName = Name("kettle/sample/TopsKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Tops$package"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals(1, spec.facade.forwarders.size, "forwarders was: ${spec.facade.forwarders}")
        val forwarder = spec.facade.forwarders.single()
        assertEquals(Name("defaultOrigin"), forwarder.name, "the Scala-visible name must stay the bare property name")
        assertEquals(Name("getDefaultOrigin"), forwarder.hostName, "the real host is Kotlin's own getter method")
        assertEquals(Name("()Lkettle/sample/Point;"), forwarder.descriptor)
        assertEquals(Name("kettle/sample/TopsKt"), forwarder.hostInternalName)
        assertTrue(forwarder.hostIsStatic)
    }

    @Test
    fun `FIDELITY-09 -- a data class's own companion method beyond apply-unapply gets a CASE_CLASS forwarder`() {
        // Point(x, y) with a Kotlin companion declaring `fun origin(): Point`, merged into this unit's
        // objectDef exactly the way KotlinToScala3Mapper.mapDataClassCompanion does.
        val companionWithOrigin = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = listOf(
                dev.kettle.model.scala3.Scala3DefDef(
                    name = Name("origin"),
                    returnType = point,
                    jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
                    jvmOwnerIsStatic = false,
                ),
            ),
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithOrigin)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals(
            listOf(RuntimeBackingSpec.Accessor(Name("x"), Name("I")), RuntimeBackingSpec.Accessor(Name("y"), Name("I"))),
            spec.accessors,
            "the case-class accessor mechanism must be unaffected by adding forwarders",
        )
        assertEquals(
            1,
            spec.facade
                ?.forwarders
                .orEmpty()
                .size,
            "forwarders was: ${spec.facade?.forwarders}",
        )
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single()
        assertEquals(Name("origin"), forwarder.name)
        assertEquals(Name("origin"), forwarder.hostName, "a Kotlin fun's host name equals its own name, unlike a val's")
        assertEquals(Name($$"kettle/sample/Point$Companion"), forwarder.hostInternalName)
        assertTrue(!forwarder.hostIsStatic, "a companion method is reached through an instance, not statically")
        // A companion's singleton is NOT an INSTANCE field on itself -- it's a named static field
        // ("Companion", Kotlin's own measured convention) on the OUTER class.
        assertEquals(Name("kettle/sample/Point"), forwarder.companionOuterInternalName)
        assertEquals(Name("Companion"), forwarder.companionFieldName)
    }

    @Test
    fun `FIDELITY-09 -- a data class with a companion declaring nothing beyond apply-unapply gets no forwarders`() {
        // caseUnit's own companion (caseObjectDef) declares no extra methods -- regression guard that the
        // forwarders field stays genuinely empty, not silently populated from nothing.
        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(caseUnit)))
        assertTrue(
            spec.facade
                ?.forwarders
                .orEmpty()
                .isEmpty(),
            "forwarders was: ${spec.facade?.forwarders}",
        )
    }

    @Test
    fun `FIDELITY-11 -- a plain class's own constructor property gets a PLAIN_ACCESSORS spec with no companion needed`() {
        // class Box<out T>(val value: T) -- no Kotlin companion object at all, exactly KotlinToScala3Mapper's
        // own shape for a plain class with no source companion (objectDef stays null).
        val boxClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = listOf(Scala3ValDef(Name("value"), Scala3TypeRef.INT)),
        )
        val unit = Scala3SourceUnit(pkg, Name("Box"), boxClassDef, objectDef = null)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.PlainAccessors::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals("kettle/sample/Box", spec.rootInternalName.toString())
        assertEquals(listOf(RuntimeBackingSpec.Accessor(Name("value"), Name("I"))), spec.accessors)
    }

    @Test
    fun `FIDELITY-11 -- a plain class with no properties at all still returns null, not a PLAIN_ACCESSORS spec`() {
        val emptyPlainClassDef =
            Scala3ClassDef(packageName = pkg, simpleName = Name("Empty"), classParent = Scala3TypeRef.OBJECT)
        val unit = Scala3SourceUnit(pkg, Name("Empty"), emptyPlainClassDef, objectDef = null)
        assertNull(RuntimeBackingSpec.of(unit))
    }

    @Test
    fun `an abstract-only property gets no accessor -- real crash guard for kotlin collections AbstractList`() {
        // Real, measured kotlin-stdlib shape: AbstractList re-declares Collection's `size` property
        // abstractly (`public abstract int getSize()`, no concrete body of its own); the inherited, REAL
        // Kotlin-compiled AbstractCollection.size() Java-interop bridge is permanently `final`. Before this
        // guard, PlainAccessorRuntimeBacking wrote a brand-new, non-final `size()` forwarder straight onto
        // AbstractList.class (no same-named field exists, so it fell back to INVOKEVIRTUAL-ing the real
        // getter) -- colliding with that inherited final method and producing a real
        // java.lang.IncompatibleClassChangeError the moment anything loads the class.
        val abstractListClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("AbstractList"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(Scala3ValDef(Name("size"), Scala3TypeRef.INT, isAbstract = true)),
        )
        val unit = Scala3SourceUnit(pkg, Name("AbstractList"), abstractListClassDef, objectDef = null)
        assertNull(RuntimeBackingSpec.of(unit), "an abstract-only property must not produce a PLAIN_ACCESSORS spec")
    }

    @Test
    fun `a mix of abstract and concrete properties backs only the concrete one`() {
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Mixed"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(
                Scala3ValDef(Name("size"), Scala3TypeRef.INT, isAbstract = true),
                Scala3ValDef(Name("value"), Scala3TypeRef.INT),
            ),
        )
        val unit = Scala3SourceUnit(pkg, Name("Mixed"), classDef, objectDef = null)
        val spec =
            assertInstanceOf(RuntimeBackingSpec.PlainAccessors::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals(listOf(RuntimeBackingSpec.Accessor(Name("value"), Name("I"))), spec.accessors)
    }

    @Test
    fun `propertyNameBridges backs an interface's abstract property whose real getter name differs -- Continuation-context shape`() {
        // Real, measured kotlin-stdlib shape: kotlin.coroutines.Continuation declares `context`
        // (Kotlin-source name), compiled as the real, always-abstract `getContext()` JVM method.
        // plainAccessorsSpec deliberately excludes abstract properties (nothing concrete to back), so
        // without a DIRECT_BOX_BRIDGE reverse-bridge, the real `getContext()` stays permanently
        // unsatisfiable by a Scala subclass overriding only the Kotlin-idiomatic `context` name.
        val continuationLike = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Continuation"),
            kind = Scala3Trait,
            values = listOf(
                Scala3ValDef(
                    Name("context"),
                    Scala3TypeRef.OBJECT,
                    isAbstract = true,
                    jvmGetterName = Name("getContext"),
                ),
            ),
        )
        val unit = Scala3SourceUnit(pkg, Name("Continuation"), continuationLike, objectDef = null)
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.DirectBoxBridgeRoot::class.java,
                requireNotNull(RuntimeBackingSpec.of(unit)),
            )
        assertEquals(1, spec.directBoxBridges.size)
        val bridge = spec.directBoxBridges.single()
        assertEquals(Name("context"), bridge.name)
        assertEquals(Name("getContext"), bridge.hostName)
    }

    @Test
    fun `propertyNameBridges does NOT back an abstract CLASS's abstract override -- regression guard for AbstractList-size`() {
        // Real, measured regression: kotlin.collections.AbstractList's `abstract override val size`
        // (jvmGetterName="getSize") has a mismatched real getter name, exactly like Continuation.context,
        // but a brand-new `size()` synthesized directly on AbstractList collides with the REAL, inherited,
        // always-final `AbstractCollection.size()` Java-interop bridge kotlinc generates -- a
        // java.lang.IncompatibleClassChangeError on class load. An override keeps its `targetName` from the
        // mapper, and a class-owned property carrying one is never bridged.
        val abstractListLike = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("AbstractList"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(
                Scala3ValDef(
                    Name("size"),
                    Scala3TypeRef.INT,
                    isAbstract = true,
                    jvmGetterName = Name("getSize"),
                    targetName = Name("getSize"),
                ),
            ),
        )
        val unit = Scala3SourceUnit(pkg, Name("AbstractList"), abstractListLike, objectDef = null)
        assertNull(
            RuntimeBackingSpec.of(unit),
            "an abstract class's abstract override must not get a propertyNameBridges DIRECT_BOX_BRIDGE spec",
        )
    }

    @Test
    fun `propertyNameBridges backs an abstract CLASS's fresh abstract property -- AbstractBody-kindLike shape`() {
        // A fresh abstract property of a class carries no `targetName` (dotc would make every Scala override
        // repeat it), so the class itself must expose `kindLike()` and route the real abstract
        // `getKindLike()` back to it.
        val abstractBodyLike = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("AbstractBody"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = [
                Scala3ValDef(
                    Name("kindLike"),
                    Scala3TypeRef.STRING,
                    isAbstract = true,
                    jvmGetterName = Name("getKindLike"),
                ),
            ],
        )
        val unit = Scala3SourceUnit(pkg, Name("AbstractBody"), abstractBodyLike, objectDef = null)
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.DirectBoxBridgeRoot::class.java,
                requireNotNull(RuntimeBackingSpec.of(unit)),
            )
        val bridge = spec.directBoxBridges.single()
        assertEquals(Name("kindLike") to Name("getKindLike"), bridge.name to bridge.hostName)
        assertEquals(Name("()Ljava/lang/String;"), bridge.descriptor)
        assertEquals(bridge.descriptor, bridge.hostDescriptor)
    }

    @Test
    fun `PLAIN_ACCESSORS spec render-parse round-trips`() {
        val spec = RuntimeBackingSpec.PlainAccessors(
            rootInternalName = Name("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = Name("Box"),
            accessors = [RuntimeBackingSpec.Accessor(Name("value"), Name("I"))],
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("kind plain"), "rendered was: $rendered")
        assertTrue(rendered.contains("accessor value I"), "rendered was: $rendered")
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    // ---- facadeForwarders builds the descriptor with context parameters leading -- tested by actually
    // emitting a forwarder rather than assumed. ----

    private val logger = Scala3TypeRef(pkg, Name("Logger"))
    private val box = Scala3TypeRef(pkg, Name("Box"))

    private fun facadeUnitFor(method: Scala3DefDef): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Ctx$package"),
            isSynthetic = true,
            methods = [method],
            jvmFacadeInternalName = Name("kettle/sample/CtxKt"),
        )
        return Scala3SourceUnit(pkg, Name($$"Ctx$package"), objectDef = objectDef)
    }

    @Test
    fun `a single context parameter is placed FIRST in the forwarder descriptor`() {
        val method = Scala3DefDef(
            name = Name("greet"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(Name("logger"), logger)],
            params = [Scala3Param(Name("name"), Scala3TypeRef.STRING)],
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitFor(method))),
            )
        val forwarder = spec.facade.forwarders.single()
        assertEquals(Name("greet"), forwarder.name)
        assertEquals(
            Name("(Lkettle/sample/Logger;Ljava/lang/String;)Ljava/lang/String;"),
            forwarder.descriptor,
        )
    }

    @Test
    fun `two context parameters are placed in order, both ahead of the regular parameter`() {
        val method = Scala3DefDef(
            name = Name("greetTwo"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(Name("logger"), logger), Scala3Param(Name("extra"), Scala3TypeRef.STRING)],
            params = [Scala3Param(Name("name"), Scala3TypeRef.STRING)],
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitFor(method))),
            )
        val forwarder = spec.facade.forwarders.single()
        assertEquals(
            Name("(Lkettle/sample/Logger;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"),
            forwarder.descriptor,
        )
    }

    @Test
    fun `context, then receiver, then regular -- matching the measured kotlinc erasure order`() {
        val method = Scala3DefDef(
            name = Name("described"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(Name("logger"), logger)],
            receiverParam = Scala3Param(Name("box"), box),
            params = [Scala3Param(Name("suffix"), Scala3TypeRef.STRING)],
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitFor(method))),
            )
        val forwarder = spec.facade.forwarders.single()
        assertEquals(
            Name("(Lkettle/sample/Logger;Lkettle/sample/Box;Ljava/lang/String;)Ljava/lang/String;"),
            forwarder.descriptor,
        )
    }

    @Test
    fun `a method with NO context parameters produces exactly the pre-CTXREC-01 descriptor -- regression`() {
        val method = Scala3DefDef(
            name = Name("greetPlain"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(Name("name"), Scala3TypeRef.STRING)],
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitFor(method))),
            )
        val forwarder = spec.facade.forwarders.single()
        assertEquals(Name("(Ljava/lang/String;)Ljava/lang/String;"), forwarder.descriptor)
    }

    @Test
    fun `a context parameter whose type has no JVM descriptor makes the forwarder SKIPPED, not wrongly emitted`() {
        // Scala3TypeRef.array requires exactly one type argument -- JvmDescriptorsTest's own "badArray"
        // idiom, reused here to force JvmDescriptors.methodDescriptor to throw, exercising the existing
        // runCatching safety contract for a context-parameter-typed forwarder specifically.
        val badArray = Scala3TypeRef(Name("scala"), Name("Array"), typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT])
        val method = Scala3DefDef(
            name = Name("brokenContext"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(Name("bad"), badArray)],
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitFor(method))),
            )
        assertTrue(spec.facade.forwarders.isEmpty(), "forwarders was: ${spec.facade.forwarders}")
    }

    // ---- Default-value half: trailing-default-suffix overload runtime backing ----

    @Test
    fun `a top-level function's trailing-default overload gets a MODULE_FACADE defaultForwarders entry`() {
        val primary = Scala3DefDef(
            name = Name("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(Name("name"), Scala3TypeRef.STRING),
                Scala3Param(Name("greeting"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = Name("kettle/sample/TopsKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("name"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("greeting"), Scala3TypeRef.STRING)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Tops$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = Name("kettle/sample/TopsKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Tops$package"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade.defaultForwarders.single()
        assertEquals(Name("greet"), forwarder.name)
        assertEquals(Name("(Ljava/lang/String;)Ljava/lang/String;"), forwarder.descriptor)
        assertEquals(Name("kettle/sample/TopsKt"), forwarder.hostInternalName)
        assertEquals(
            Name("(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(DefaultReceiverSource.NONE, forwarder.receiverSource)
        assertEquals(2, forwarder.mask)
        assertEquals(listOf("Ljava/lang/String;"), forwarder.droppedParamDescriptors)
    }

    private val tagConsumer = Scala3TypeRef(pkg, Name("TagConsumer"))

    @Test
    fun `a $default forwarder erases a bounded generic receiver to its bound, not Object`() {
        // kotlinc erases a bounded type parameter to its bound, so the real host's receiver slot is the bound's class.
        val cRef = Scala3TypeRef(null, Name("C"), isTypeParamRef = true)
        val tRef = Scala3TypeRef(null, Name("T"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = Name("body"),
            returnType = tRef,
            typeParams = listOf(Scala3TypeParam(Name("T")), Scala3TypeParam(Name("C"), upperBound = tagConsumer)),
            receiverParam = Scala3Param(Name("c"), cRef),
            params = listOf(Scala3Param(Name("classes"), Scala3TypeRef.STRING), Scala3Param(Name("block"), function1)),
            jvmOwnerInternalName = Name("kettle/sample/TagsKt"),
            jvmOwnerIsStatic = true,
        )
        val dropBlock = primary.copy(
            params = listOf(Scala3Param(Name("classes"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("block"), function1)],
                mask = 2,
            ),
        )
        val dropBoth = primary.copy(
            params = emptyList(),
            synthesis = Scala3DefaultForward(
                droppedParams = [
                    Scala3Param(Name("classes"), Scala3TypeRef.STRING),
                    Scala3Param(Name("block"), function1),
                ],
                mask = 3,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Tags$package"),
            isSynthetic = true,
            methods = listOf(primary, dropBlock, dropBoth),
            jvmFacadeInternalName = Name("kettle/sample/TagsKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Tags$package"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals(2, spec.facade.defaultForwarders.size, "defaultForwarders was: ${spec.facade.defaultForwarders}")
        val dropBlockForwarder = spec.facade.defaultForwarders.single { it.mask == 2 }
        val dropBothForwarder = spec.facade.defaultForwarders.single { it.mask == 3 }
        for (forwarder in listOf(dropBlockForwarder, dropBothForwarder)) {
            assertEquals(
                Name("(Lkettle/sample/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;"),
                forwarder.defaultMethodDescriptor,
            )
            assertEquals(DefaultReceiverSource.LOAD_LEADING_PARAM, forwarder.receiverSource)
        }
        assertEquals(Name("(Lkettle/sample/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;"), dropBlockForwarder.descriptor)
        assertEquals(Name("(Lkettle/sample/TagConsumer;)Ljava/lang/Object;"), dropBothForwarder.descriptor)
    }

    @Test
    fun `a $default forwarder erases a bounded type parameter on a dropped parameter and the return to its bound`() {
        // a bound reached through a dropped parameter or the return type erases the same way as a bound reached through the receiver.
        val kRef = Scala3TypeRef(null, Name("K"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = Name("relabel"),
            returnType = kRef,
            typeParams = listOf(Scala3TypeParam(Name("K"), upperBound = point)),
            params = listOf(Scala3Param(Name("key"), kRef), Scala3Param(Name("label"), Scala3TypeRef.STRING)),
            jvmOwnerInternalName = Name("kettle/sample/KeysKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("label"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("key"), kRef)],
                mask = 1,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Keys$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = Name("kettle/sample/KeysKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Keys$package"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade.defaultForwarders.single()
        assertEquals(
            Name("(Lkettle/sample/Point;Ljava/lang/String;ILjava/lang/Object;)Lkettle/sample/Point;"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(Name("(Ljava/lang/String;)Lkettle/sample/Point;"), forwarder.descriptor)
        assertEquals(listOf("Lkettle/sample/Point;"), forwarder.droppedParamDescriptors)
        assertEquals(DefaultReceiverSource.NONE, forwarder.receiverSource)
    }

    @Test
    fun `a $default forwarder keeps an unbounded generic receiver erased to Object`() {
        // an unbounded type parameter genuinely erases to Object under kotlinc, so this stays green across the fix.
        val tRef = Scala3TypeRef(null, Name("T"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = Name("tagged"),
            returnType = Scala3TypeRef.STRING,
            typeParams = listOf(Scala3TypeParam(Name("T"))),
            receiverParam = Scala3Param(Name("self"), tRef),
            params = listOf(
                Scala3Param(Name("label"), Scala3TypeRef.STRING),
                Scala3Param(Name("count"), Scala3TypeRef.INT),
            ),
            jvmOwnerInternalName = Name("kettle/sample/TaggedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("label"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("count"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Tagged$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = Name("kettle/sample/TaggedKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Tagged$package"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade.defaultForwarders.single()
        assertEquals(
            Name("(Ljava/lang/Object;Ljava/lang/String;IILjava/lang/Object;)Ljava/lang/String;"),
            forwarder.defaultMethodDescriptor,
        )
    }

    @Test
    fun `a plain object's own method with a trailing default gets GETSTATIC_INSTANCE receiver source`() {
        val primary = Scala3DefDef(
            name = Name("bar"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT), Scala3Param(Name("y"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = Name("kettle/sample/Foo"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("y"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Foo"), methods = [primary, overload])
        val unit = Scala3SourceUnit(pkg, Name("Foo"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade.defaultForwarders.single()
        assertEquals(DefaultReceiverSource.GETSTATIC_INSTANCE, forwarder.receiverSource)
        assertEquals(Name("(Lkettle/sample/Foo;IIILjava/lang/Object;)I"), forwarder.defaultMethodDescriptor)
        assertNull(forwarder.companionOuterInternalName)
    }

    @Test
    fun `an ordinary class member method's trailing-default overload gets its own DEFAULT_FORWARD spec targeting the root class directly`() {
        val primary = Scala3DefDef(
            name = Name("resize"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(Name("newW"), Scala3TypeRef.INT), Scala3Param(Name("newH"), Scala3TypeRef.INT)),
            jvmOwnerInternalName = Name("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("newW"), Scala3TypeRef.INT)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("newH"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Box"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3SourceUnit(pkg, Name("Box"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val defaultSpec = specs.filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        assertEquals("kettle/sample/Box", defaultSpec.rootInternalName.toString())
        val forwarder = defaultSpec.defaultForwarders.single()
        assertEquals(Name("resize"), forwarder.name)
        assertEquals(Name("(I)I"), forwarder.descriptor)
        assertEquals(Name("kettle/sample/Box"), forwarder.hostInternalName)
        assertEquals(Name("(Lkettle/sample/Box;IIILjava/lang/Object;)I"), forwarder.defaultMethodDescriptor)
        assertEquals(DefaultReceiverSource.ALOAD_THIS, forwarder.receiverSource)
        assertEquals(2, forwarder.mask)
    }

    @Test
    fun `a plain class with no ctor properties still gets a DEFAULT_FORWARD spec when a method has a trailing default -- closes the pre-existing null gap`() {
        val primary = Scala3DefDef(
            name = Name("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(Name("name"), Scala3TypeRef.STRING)),
            jvmOwnerInternalName = Name("kettle/sample/Widget"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = emptyList(),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("name"), Scala3TypeRef.STRING)],
                mask = 1,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Widget"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3SourceUnit(pkg, Name("Widget"), classDef)

        // Pre-existing behaviour (no defaultForward methods): allFor(unit) would be emptyList() here (this
        // is exactly the "plain class with no properties, no companion-worthy shape" null case). The
        // trailing-default overload must NOT be silently unbacked.
        assertEquals(1, RuntimeBackingSpec.allFor(unit).size)
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.DefaultForward::class.java,
                requireNotNull(RuntimeBackingSpec.allFor(unit).single()),
            )
    }

    private fun facadeDefaultForwarderFor(
        primary: Scala3DefDef,
        overload: Scala3DefDef
    ): RuntimeBackingSpec.DefaultForwarder {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Mixed$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = Name("kettle/sample/MixedKt"),
        )
        val unit = Scala3SourceUnit(pkg, Name($$"Mixed$package"), objectDef = objectDef)
        return assertInstanceOf(
            RuntimeBackingSpec.ModuleFacade::class.java,
            requireNotNull(RuntimeBackingSpec.of(unit)),
        ).facade.defaultForwarders.single()
    }

    @Test
    fun `a non-trailing drop of a leading parameter keeps the real declaration order when the kept parameter is a FunctionN`() {
        // Same-typed permutations are invisible in a descriptor -- this fixture mixes types on purpose.
        val cache = Scala3TypeRef(pkg, Name("Cache"))
        val primary = Scala3DefDef(
            name = Name("memo"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(Name("cache"), cache), Scala3Param(Name("block"), function3)),
            jvmOwnerInternalName = Name("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("block"), function3)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("cache"), cache)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        assertEquals(Name("(Lkotlin/jvm/functions/Function3;)Ljava/lang/String;"), forwarder.descriptor)
        assertEquals(
            Name("(Lkettle/sample/Cache;Lkotlin/jvm/functions/Function3;ILjava/lang/Object;)Ljava/lang/String;"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(listOf("Lkettle/sample/Cache;"), forwarder.droppedParamDescriptors)
        assertEquals(1, forwarder.mask)
    }

    @Test
    fun `a non-trailing drop of a leading FunctionN parameter keeps the real declaration order`() {
        val primary = Scala3DefDef(
            name = Name("scaled"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(Name("f"), function1), Scala3Param(Name("x"), Scala3TypeRef.INT)),
            jvmOwnerInternalName = Name("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("x"), Scala3TypeRef.INT)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("f"), function1)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        assertEquals(
            Name("(Lkotlin/jvm/functions/Function1;IILjava/lang/Object;)I"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(listOf("Lkotlin/jvm/functions/Function1;"), forwarder.droppedParamDescriptors)
        assertEquals(1, forwarder.mask)
    }

    @Test
    fun `a middle drop on a class member keeps the real declaration order after the receiver`() {
        val primary = Scala3DefDef(
            name = Name("describe"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(Name("count"), Scala3TypeRef.INT),
                Scala3Param(Name("sep"), Scala3TypeRef.STRING),
                Scala3Param(Name("render"), function1),
            ),
            jvmOwnerInternalName = Name("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("count"), Scala3TypeRef.INT), Scala3Param(Name("render"), function1)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("sep"), Scala3TypeRef.STRING)],
                mask = 2,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Box"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3SourceUnit(pkg, Name("Box"), classDef)

        val defaultSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        val forwarder = defaultSpec.defaultForwarders.single()
        assertEquals(
            Name("(Lkettle/sample/Box;ILjava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/String;"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(DefaultReceiverSource.ALOAD_THIS, forwarder.receiverSource)
        assertEquals(2, forwarder.mask)
    }

    @Test
    fun `a trailing mixed-type drop keeps its descriptor unchanged`() {
        val primary = Scala3DefDef(
            name = Name("pad"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(Name("s"), Scala3TypeRef.STRING),
                Scala3Param(Name("width"), Scala3TypeRef.INT),
                Scala3Param(Name("label"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = Name("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(Name("s"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [
                    Scala3Param(Name("width"), Scala3TypeRef.INT),
                    Scala3Param(Name("label"), Scala3TypeRef.STRING),
                ],
                mask = 6,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        assertEquals(
            Name("(Ljava/lang/String;ILjava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"),
            forwarder.defaultMethodDescriptor,
        )
        assertEquals(6, forwarder.mask)
    }

    @Test
    fun `render-parse round-trips a defaultforward line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.DefaultForwarder(
            name = Name("resize"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/Box"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf("I"),
        )
        val withCompanion = plain.copy(
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = Name("kettle/sample/Point"),
            companionFieldName = Name("Companion"),
        )
        val spec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = Name("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = Name("Box"),
            defaultForwarders = listOf(plain, withCompanion),
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    @Test
    fun `render-parse round-trips a defaultforward line carrying LOAD_LEADING_PARAM -- DEFAULTBRIDGE-01`() {
        val leadingParam = RuntimeBackingSpec.DefaultForwarder(
            name = Name("atStartOfDayIn"),
            descriptor = Name("(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;)Lkettle/sample/Instant;"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;ILjava/lang/Object;)Lkettle/sample/Instant;"),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 1,
            droppedParamDescriptors = listOf("Lkettle/sample/TimeZone;"),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/F"),
            moduleInternalName = Name("kettle/sample/F"),
            simpleName = Name("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(leadingParam),
            ),
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    @Test
    fun `a sidecar with no leading_param token anywhere still parses every other receiver-source case unchanged`() {
        val none = RuntimeBackingSpec.DefaultForwarder(
            name = Name("top"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(IILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = listOf("I"),
        )
        val aloadThis = RuntimeBackingSpec.DefaultForwarder(
            name = Name("resize"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/Box"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf("I"),
        )
        val getstaticInstance = RuntimeBackingSpec.DefaultForwarder(
            name = Name("greet"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/Origin"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Origin;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
            mask = 2,
            droppedParamDescriptors = listOf("I"),
        )
        val getstaticCompanion = RuntimeBackingSpec.DefaultForwarder(
            name = Name("make"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/Point"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Point;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            mask = 2,
            droppedParamDescriptors = listOf("I"),
            companionOuterInternalName = Name("kettle/sample/Point"),
            companionFieldName = Name("Companion"),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/F"),
            moduleInternalName = Name("kettle/sample/F"),
            simpleName = Name("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(none, aloadThis, getstaticInstance, getstaticCompanion),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertFalse(rendered.contains("leading_param"), "rendered unexpectedly contains leading_param: $rendered")
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `render-parse round-trips a copyoverload line, including the empty-list sentinel`() {
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = Name("kettle/sample/Point"),
            moduleInternalName = Name($$"kettle/sample/Point$"),
            simpleName = Name("Point"),
            accessors = listOf(RuntimeBackingSpec.Accessor(Name("x"), Name("I")), RuntimeBackingSpec.Accessor(Name("y"), Name("I"))),
            copyOverloads = listOf(
                RuntimeBackingSpec.CopyOverload(listOf(0)),
                RuntimeBackingSpec.CopyOverload(emptyList()),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("\ncopyoverload 0\n"), "rendered was: $rendered")
        assertTrue(rendered.contains("\ncopyoverload -\n"), "rendered was: $rendered")
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    // ---- Operator-alias forwarder runtime backing ----

    @Test
    fun `a plain object's own operator member function gets a MODULE_FACADE operatorAliases entry with GETSTATIC_INSTANCE receiver source`() {
        val vec = Scala3TypeRef(pkg, Name("Vec"))
        val plus = Scala3DefDef(
            name = Name("plus"),
            returnType = vec,
            params = [Scala3Param(Name("other"), vec)],
            jvmOwnerInternalName = Name("kettle/sample/Origin"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = Name("+"), synthesis = Scala3OperatorAlias(Name("plus")))
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Origin"), methods = [plus, alias])
        val unit = Scala3SourceUnit(pkg, Name("Origin"), objectDef = objectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val opAlias = spec.facade.operatorAliases.single()
        // NameTransformer-encoded, ground-truth measured against real scalac: the consumer's own compiled
        // `a + b` call site emits `INVOKEVIRTUAL Vec.$plus(...)`, never the bare TASTY name `+`.
        assertEquals(Name("\$plus"), opAlias.name)
        assertEquals(Name("(Lkettle/sample/Vec;)Lkettle/sample/Vec;"), opAlias.descriptor)
        assertEquals(Name("kettle/sample/Origin"), opAlias.hostInternalName)
        assertEquals(Name("plus"), opAlias.realMethodName)
        assertEquals(DefaultReceiverSource.GETSTATIC_INSTANCE, opAlias.receiverSource)
        assertNull(opAlias.companionOuterInternalName)
    }

    @Test
    fun `an ordinary class member operator function gets its own OPERATOR_ALIAS spec targeting the root class directly`() {
        val vec = Scala3TypeRef(pkg, Name("Vec"))
        val plus = Scala3DefDef(
            name = Name("plus"),
            returnType = vec,
            params = [Scala3Param(Name("other"), vec)],
            jvmOwnerInternalName = Name("kettle/sample/Vec"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = Name("+"), synthesis = Scala3OperatorAlias(Name("plus")))
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Vec"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [plus, alias],
        )
        val unit = Scala3SourceUnit(pkg, Name("Vec"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val opSpec = specs.filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        assertEquals("kettle/sample/Vec", opSpec.rootInternalName.toString())
        assertNull(opSpec.moduleInternalName?.toString())
        val opAlias = opSpec.operatorAliases.single()
        assertEquals(
            Name("\$plus"),
            opAlias.name,
            "NameTransformer-encoded -- see the sibling MODULE_FACADE test's own comment",
        )
        assertEquals(Name("(Lkettle/sample/Vec;)Lkettle/sample/Vec;"), opAlias.descriptor)
        assertEquals(Name("kettle/sample/Vec"), opAlias.hostInternalName)
        assertEquals(Name("plus"), opAlias.realMethodName)
        assertEquals(DefaultReceiverSource.ALOAD_THIS, opAlias.receiverSource)
    }

    @Test
    fun `a companion's own operator member function gets GETSTATIC_COMPANION_FIELD receiver source`() {
        // Point(x, y) with a Kotlin companion declaring `operator fun invoke(x: Int): Point`, merged into
        // this unit's objectDef exactly the way KotlinToScala3Mapper.mapDataClassCompanion does -- mirrors
        // the companion-forwarder test above.
        val invoke = Scala3DefDef(
            name = Name("invoke"),
            returnType = point,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
        )
        val alias = invoke.copy(name = Name("apply"), synthesis = Scala3OperatorAlias(Name("invoke")))
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = [invoke, alias],
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithInvoke)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        assertEquals(Name("apply"), opAlias.name)
        assertEquals(Name("invoke"), opAlias.realMethodName)
        assertEquals(Name($$"kettle/sample/Point$Companion"), opAlias.hostInternalName)
        assertEquals(DefaultReceiverSource.GETSTATIC_COMPANION_FIELD, opAlias.receiverSource)
        assertEquals(Name("kettle/sample/Point"), opAlias.companionOuterInternalName)
        assertEquals(Name("Companion"), opAlias.companionFieldName)
    }

    @Test
    fun `a mixed alphanumeric-plus-symbolic alias name is encoded per character, the alphanumeric prefix left untouched`() {
        // unaryMinus -> "unary_-": only the trailing "-" is symbolic -- NameTransformer.encode's own
        // per-character behaviour, ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest)
        // to compile `-a` down to an INVOKEVIRTUAL of `unary_$minus`, not `unary_-`.
        val vec = Scala3TypeRef(pkg, Name("Vec"))
        val unaryMinus = Scala3DefDef(
            name = Name("unaryMinus"),
            returnType = vec,
            jvmOwnerInternalName = Name("kettle/sample/Vec"),
            jvmOwnerIsStatic = false,
        )
        val alias = unaryMinus.copy(name = Name("unary_-"), synthesis = Scala3OperatorAlias(Name("unaryMinus")))
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Vec"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [unaryMinus, alias],
        )
        val unit = Scala3SourceUnit(pkg, Name("Vec"), classDef)

        val opSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        assertEquals(Name("unary_\$minus"), opSpec.operatorAliases.single().name)
    }

    @Test
    fun `render-parse round-trips an operatoralias line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.OperatorAlias(
            name = Name("\$plus"),
            descriptor = Name("(Lkettle/sample/Vec;)Lkettle/sample/Vec;"),
            hostInternalName = Name("kettle/sample/Vec"),
            realMethodName = Name("plus"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val withCompanion = RuntimeBackingSpec.OperatorAlias(
            name = Name("apply"),
            descriptor = Name("(I)Lkettle/sample/Point;"),
            hostInternalName = Name($$"kettle/sample/Point$Companion"),
            realMethodName = Name("invoke"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = Name("kettle/sample/Point"),
            companionFieldName = Name("Companion"),
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = Name("kettle/sample/Vec"),
            moduleInternalName = null,
            simpleName = Name("Vec"),
            operatorAliases = [plain, withCompanion],
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    // ---- Sidecar-collision bug: two DIFFERENT specs for the
    // SAME unit that share a rootInternalName must each get their OWN sidecar file, not silently overwrite
    // each other on disk. ----

    @Test
    fun `writeTo a class combining constructor properties and a defaulted member method writes TWO DISTINCT sidecars, not one overwriting the other`(
        @TempDir tmp: Path,
    ) {
        // class Box(val width: Int, val height: Int) { fun handle(n: Int, x: Int = 5): String } -- Box's
        // own PLAIN_ACCESSORS spec (width/height) and its own DEFAULT_FORWARD spec (handle's reduced-arity
        // overload) both carry rootInternalName == "kettle/sample/Box". Before the fix, `writeTo` named
        // every sidecar solely after its rootInternalName, so only the LAST-written spec's file survived --
        // `width()`/`height()` silently lost their runtime backing (measured via javap on the real emitted
        // class: `handle(int)` present, `width()`/`height()` entirely absent).
        val primary = Scala3DefDef(
            name = Name("handle"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(Name("n"), Scala3TypeRef.INT), Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = Name("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = [Scala3Param(Name("n"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val boxClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = Name("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = [Scala3ValDef(Name("width"), Scala3TypeRef.INT), Scala3ValDef(Name("height"), Scala3TypeRef.INT)],
            methods = [primary, overload],
        )
        val unit = Scala3SourceUnit(pkg, Name("Box"), boxClassDef, objectDef = null)

        // Confirms the fixture actually exercises both specs, independent of writeTo's own file naming.
        val specs = RuntimeBackingSpec.allFor(unit)
        assertEquals(2, specs.size, "specs was: $specs")
        assertTrue(specs.any { it is RuntimeBackingSpec.PlainAccessors })
        assertTrue(specs.any { it is RuntimeBackingSpec.DefaultForward })

        val written = Scala3TastyEmitter().writeTo(unit, tmp, createRootClassFile = false)

        val accessorsSidecar = tmp.resolve("kettle/sample/Box.plain_accessors.kettle-backing")
        val defaultForwardSidecar = tmp.resolve("kettle/sample/Box.default_forward.kettle-backing")
        assertTrue(Files.exists(accessorsSidecar), "written was: $written")
        assertTrue(Files.exists(defaultForwardSidecar), "written was: $written")
        assertTrue(written.contains(accessorsSidecar))
        assertTrue(written.contains(defaultForwardSidecar))

        val accessorsSpec =
            assertInstanceOf(
                RuntimeBackingSpec.PlainAccessors::class.java,
                requireNotNull(RuntimeBackingSpec.parse(Files.readString(accessorsSidecar))),
            )
        assertEquals(
            listOf(RuntimeBackingSpec.Accessor(Name("width"), Name("I")), RuntimeBackingSpec.Accessor(Name("height"), Name("I"))),
            accessorsSpec.accessors,
        )

        val defaultForwardSpecParsed =
            assertInstanceOf(
                RuntimeBackingSpec.DefaultForward::class.java,
                requireNotNull(RuntimeBackingSpec.parse(Files.readString(defaultForwardSidecar))),
            )
        assertEquals(Name("handle"), defaultForwardSpecParsed.defaultForwarders.single().name)
    }

    // ---- fieldForwarders (a getter-less, @JvmField-hoisted companion val) ----

    @Test
    fun `render-parse round-trips a spec carrying a fieldForwarders entry -- COMPANION-01`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/companion/Signal"),
            moduleInternalName = Name($$"kettle/companion/Signal$Companion$"),
            simpleName = Name("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [
                    RuntimeBackingSpec.FieldForwarder(
                        name = Name("READY"),
                        descriptor = Name("()Lkettle/companion/Signal;"),
                        fieldOwnerInternalName = Name("kettle/companion/Signal"),
                        fieldName = Name("READY"),
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertEquals(spec, RuntimeBackingSpec.parse(rendered))
    }

    @Test
    fun `a sidecar with no fieldforwarder line parses to an empty fieldForwarders list -- backward compatibility`() {
        // twoForwarderFacadeSpec predates fieldForwarders entirely -- every earlier sidecar must still parse.
        val rendered = RuntimeBackingSpec.render(twoForwarderFacadeSpec)
        assertTrue(!rendered.contains("fieldforwarder"), "rendered was: $rendered")
        val parsed = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, RuntimeBackingSpec.parse(rendered))
        assertTrue(parsed.facade.fieldForwarders.isEmpty(), "fieldForwarders was: ${parsed.facade.fieldForwarders}")
    }

    @Test
    fun `allFor routes a getter-less, JvmField-hoisted companion val to fieldForwarders on the OUTER class -- COMPANION-01`() {
        val signalRef = Scala3TypeRef(Name("kettle.companion"), Name("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = Name("kettle.companion"),
            simpleName = Name("Signal"),
            values = [
                Scala3ValDef(
                    Name("READY"),
                    signalRef,
                    jvmOwnerInternalName = Name($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = null,
                    jvmFieldName = Name("READY"),
                ),
            ],
            jvmFacadeInternalName = Name($$"kettle/companion/Signal$Companion"),
        )
        val classDef =
            Scala3ClassDef(
                packageName = Name("kettle.companion"),
                simpleName = Name("Signal"),
                classParent = Scala3TypeRef.OBJECT,
            )
        val unit = Scala3SourceUnit(Name("kettle.companion"), Name("Signal"), classDef, companionObjectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertEquals(1, spec.facade.fieldForwarders.size, "fieldForwarders was: ${spec.facade.fieldForwarders}")
        val field = spec.facade.fieldForwarders.single()
        assertEquals(Name("READY"), field.name)
        assertEquals(
            Name("kettle/companion/Signal"),
            field.fieldOwnerInternalName,
            "must be the OUTER class, never the companion",
        )
        assertEquals(Name("READY"), field.fieldName)
        assertTrue(spec.facade.forwarders.none { it.name == Name("READY") }, "forwarders was: ${spec.facade.forwarders}")
    }

    @Test
    fun `allFor -- negative control, an ordinary getter-backed companion val stays on the unchanged FIDELITY-10 path`() {
        val signalRef = Scala3TypeRef(Name("kettle.companion"), Name("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = Name("kettle.companion"),
            simpleName = Name("Signal"),
            values = [
                Scala3ValDef(
                    Name("PLAIN"),
                    signalRef,
                    jvmOwnerInternalName = Name($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = Name("getPLAIN"),
                    jvmFieldName = Name("PLAIN"),
                ),
            ],
            jvmFacadeInternalName = Name($$"kettle/companion/Signal$Companion"),
        )
        val classDef =
            Scala3ClassDef(
                packageName = Name("kettle.companion"),
                simpleName = Name("Signal"),
                classParent = Scala3TypeRef.OBJECT,
            )
        val unit = Scala3SourceUnit(Name("kettle.companion"), Name("Signal"), classDef, companionObjectDef)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        assertTrue(spec.facade.fieldForwarders.isEmpty(), "fieldForwarders was: ${spec.facade.fieldForwarders}")
        assertEquals(1, spec.facade.forwarders.size, "forwarders was: ${spec.facade.forwarders}")
        val forwarder = spec.facade.forwarders.single()
        assertEquals(Name("PLAIN"), forwarder.name)
        assertEquals(Name("getPLAIN"), forwarder.hostName)
    }

    // An `@JvmName`-renamed companion factory's forwarders must target the real compiled
    // method name, not the Kotlin source name -- both the ordinary-forwarder path (this def and its
    // alternate-name sibling) and the operator-alias path.

    @Test
    fun `COMPANION-02 -- the primary invoke member's forwarder targets its real JvmName host method`() {
        val invoke = Scala3DefDef(
            name = Name("invoke"),
            returnType = point,
            jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = Name("create"),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = listOf(invoke),
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithInvoke)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == Name("invoke") }
        assertEquals(Name("create"), forwarder.hostName)
    }

    @Test
    fun `COMPANION-02 -- the NEW alternate-name member's own forwarder ALSO targets the real JvmName host method`() {
        val create = Scala3DefDef(
            name = Name("create"),
            returnType = point,
            jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = Name("create"),
        )
        val companionWithCreate = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = [create],
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithCreate)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == Name("create") }
        assertEquals(Name("create"), forwarder.hostName)
    }

    @Test
    fun `COMPANION-02 -- the apply operator alias targets the real JvmName host method, not the Kotlin operator name`() {
        val invoke = Scala3DefDef(
            name = Name("invoke"),
            returnType = point,
            jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = Name("create"),
        )
        val alias = invoke.copy(
            name = Name("apply"),
            synthesis = Scala3OperatorAlias(Name("invoke")),
            jvmMethodName = Name("create"),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = [invoke, alias],
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithInvoke)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        assertEquals(
            Name("create"),
            opAlias.realMethodName,
            "must target the real JvmName, NOT the Kotlin operator name 'invoke'",
        )
    }

    @Test
    fun `COMPANION-02 -- NEGATIVE CONTROL, a plain factory with no JvmName divergence keeps its own name as hostName`() {
        val plainFactory = Scala3DefDef(
            name = Name("plainFactory"),
            returnType = point,
            jvmOwnerInternalName = Name($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = null,
        )
        val companionWithPlainFactory = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name("Point"),
            methods = [plainFactory],
            jvmFacadeInternalName = Name($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, companionWithPlainFactory)

        val spec =
            assertInstanceOf(RuntimeBackingSpec.CaseClass::class.java, requireNotNull(RuntimeBackingSpec.of(unit)))
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == Name("plainFactory") }
        assertEquals(Name("plainFactory"), forwarder.hostName, "the pre-Phase-38 default -- unchanged")
    }

    // ---- Plan 40-05: the Seq-shaped facade descriptor vs. the real array-shaped host descriptor ----

    private fun facadeUnitForAll(methods: List<Scala3DefDef>): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Vararg$package"),
            isSynthetic = true,
            methods = methods,
            jvmFacadeInternalName = Name("kettle/sample/VarargKt"),
        )
        return Scala3SourceUnit(pkg, Name($$"Vararg$package"), objectDef = objectDef)
    }

    @Test
    fun `a trailing vararg forwarder gets a Seq-shaped facade descriptor and the real array-shaped hostDescriptor`() {
        val echo = Scala3DefDef(
            name = Name("echo"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(Name("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
            ],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([echo]))),
            )
        val forwarder = spec.facade.forwarders.single()
        assertEquals(
            Name("(Lscala/collection/immutable/Seq;)I"),
            forwarder.descriptor,
            "the FACADE must declare the Seq shape dotc's own erasure calls with",
        )
        assertEquals(
            Name("([Ljava/lang/String;)I"),
            forwarder.hostDescriptor,
            "the REAL kotlinc host keeps its array shape",
        )
        assertEquals(Name("java/lang/String"), forwarder.varargElementInternalName)
        assertTrue(spec.facade.varargCollisionDiagnostics.isEmpty())
    }

    @Test
    fun `a def with no params, or whose last param is not vararg, keeps hostDescriptor equal to descriptor`() {
        val noParams = Scala3DefDef(
            name = Name("plain"),
            returnType = Scala3TypeRef.STRING,
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val nonVararg = Scala3DefDef(
            name = Name("countArray"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING))],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([noParams, nonVararg]))),
            )
        for (forwarder in spec.facade.forwarders) {
            assertEquals(forwarder.descriptor, forwarder.hostDescriptor, "forwarder was: $forwarder")
            assertNull(forwarder.varargElementInternalName, "forwarder was: $forwarder")
        }
    }

    @Test
    fun `a vararg whose host array descriptor is not a reference array produces NO forwarder at all`() {
        val primitiveVararg = Scala3DefDef(
            name = Name("sumInts"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(Name("values"), Scala3TypeRef.array(Scala3TypeRef.INT), isVararg = true),
            ],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([primitiveVararg]))),
            )
        assertTrue(spec.facade.forwarders.isEmpty(), "forwarders was: ${spec.facade.forwarders}")
    }

    @Test
    fun `two same-named vararg overloads whose Seq-shaped descriptors collide, but whose elements differ, get renamed to distinct JVM names with no diagnostic`() {
        // Mirrors http4k's real routes(vararg RoutingHttpHandler) / routes(vararg Pair) shape -- both
        // Seq-shape to the SAME facade descriptor since only the repeated-parameter position differs.
        // VarargOverloadDisambiguation.targetNames can safely tell them apart (distinct element simple
        // names), so both keep T*-callable Seq descriptors under distinct real JVM names.
        val handlerType = Scala3TypeRef(pkg, Name("RoutingHttpHandler"))
        val pairType = Scala3TypeRef(Name("kotlin"), Name("Pair"))
        val routesByHandler = Scala3DefDef(
            name = Name("routes"),
            returnType = handlerType,
            params = [Scala3Param(Name("handlers"), Scala3TypeRef.array(handlerType), isVararg = true)],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val routesByPair = Scala3DefDef(
            name = Name("routes"),
            returnType = handlerType,
            params = [Scala3Param(Name("pairs"), Scala3TypeRef.array(pairType), isVararg = true)],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([routesByHandler, routesByPair]))),
            )
        assertEquals(2, spec.facade.forwarders.size, "forwarders was: ${spec.facade.forwarders}")
        assertEquals(
            setOf(Name("routes\$vararg\$RoutingHttpHandler"), Name("routes\$vararg\$Pair")),
            spec.facade.forwarders
                .map { it.name }
                .toSet(),
        )
        for (forwarder in spec.facade.forwarders) {
            assertEquals(
                Name("(Lscala/collection/immutable/Seq;)Lkettle/sample/RoutingHttpHandler;"),
                forwarder.descriptor,
                "a disambiguated overload keeps its Seq-shaped facade descriptor -- forwarder was: $forwarder",
            )
            assertTrue(forwarder.varargElementInternalName != null, "forwarder was: $forwarder")
        }
        assertEquals(
            setOf(
                Name("([Lkettle/sample/RoutingHttpHandler;)Lkettle/sample/RoutingHttpHandler;"),
                Name("([Lkotlin/Pair;)Lkettle/sample/RoutingHttpHandler;"),
            ),
            spec.facade.forwarders
                .map { it.hostDescriptor }
                .toSet(),
        )
        assertTrue(
            spec.facade.varargCollisionDiagnostics.isEmpty(),
            "varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}",
        )
    }

    @Test
    fun `two same-named vararg overloads whose elements share a simple name decline disambiguation and both revert to their array descriptors, with a diagnostic`() {
        // a.Box and b.Box collapse to the same proposed name ("routes$vararg$Box") -- the disambiguation
        // declines rather than emit a genuinely ambiguous pair, leaving the pre-existing revert fallback
        // to fire, exactly as it did for every colliding pair before this plan.
        val handlerType = Scala3TypeRef(pkg, Name("RoutingHttpHandler"))
        val boxA = Scala3TypeRef(Name("a"), Name("Box"))
        val boxB = Scala3TypeRef(Name("b"), Name("Box"))
        val routesByBoxA = Scala3DefDef(
            name = Name("routes"),
            returnType = handlerType,
            params = [Scala3Param(Name("boxesA"), Scala3TypeRef.array(boxA), isVararg = true)],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val routesByBoxB = Scala3DefDef(
            name = Name("routes"),
            returnType = handlerType,
            params = [Scala3Param(Name("boxesB"), Scala3TypeRef.array(boxB), isVararg = true)],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            assertInstanceOf(
                RuntimeBackingSpec.ModuleFacade::class.java,
                requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([routesByBoxA, routesByBoxB]))),
            )
        assertEquals(2, spec.facade.forwarders.size, "forwarders was: ${spec.facade.forwarders}")
        for (forwarder in spec.facade.forwarders) {
            assertEquals(
                Name("routes"),
                forwarder.name,
                "disambiguation declined -- the facade-visible name must stay unchanged -- forwarder was: $forwarder",
            )
            assertEquals(
                forwarder.hostDescriptor,
                forwarder.descriptor,
                "both must revert to their own array descriptor -- forwarder was: $forwarder",
            )
            assertNull(forwarder.varargElementInternalName, "forwarder was: $forwarder")
        }
        assertEquals(
            setOf(Name("([La/Box;)Lkettle/sample/RoutingHttpHandler;"), Name("([Lb/Box;)Lkettle/sample/RoutingHttpHandler;")),
            spec.facade.forwarders
                .map { it.hostDescriptor }
                .toSet(),
        )
        val diagnostic = spec.facade.varargCollisionDiagnostics.singleOrNull()
        assertNotNull(diagnostic, "varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}")
        assertTrue(diagnostic!!.contains("routes"), "diagnostic was: $diagnostic")
        assertTrue(diagnostic.contains("could not be given"), "diagnostic was: $diagnostic")
    }

    @Test
    fun `an @JvmName-renamed vararg forwarder gets a disambiguated facade name while hostName still targets the real @JvmName host method`() {
        val stringType = Scala3TypeRef.STRING
        val pairType = Scala3TypeRef(Name("kotlin"), Name("Pair"))

        fun mergeDef(elementType: Scala3TypeRef) = Scala3DefDef(
            name = Name("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("xs"), Scala3TypeRef.array(elementType), isVararg = true)],
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
            jvmMethodName = Name("mergeImpl"),
        )
        val spec = assertInstanceOf(
            RuntimeBackingSpec.ModuleFacade::class.java,
            requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll([mergeDef(stringType), mergeDef(pairType)]))),
        )
        assertEquals(2, spec.facade.forwarders.size, "forwarders was: ${spec.facade.forwarders}")
        assertEquals(
            setOf(Name("merge\$vararg\$String"), Name("merge\$vararg\$Pair")),
            spec.facade.forwarders
                .map { it.name }
                .toSet(),
        )
        for (forwarder in spec.facade.forwarders) {
            assertEquals(
                Name("mergeImpl"),
                forwarder.hostName,
                "disambiguation renames only the facade-visible name, never hostName -- forwarder was: $forwarder",
            )
        }
        assertTrue(
            spec.facade.varargCollisionDiagnostics.isEmpty(),
            "varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}",
        )
    }

    @Test
    fun `vararg-collision renaming applies only to ordinary forwarders, never to an operator-alias's own name`() {
        val stringType = Scala3TypeRef.STRING
        val pairType = Scala3TypeRef(Name("kotlin"), Name("Pair"))

        fun aliasDef(elementType: Scala3TypeRef) = Scala3DefDef(
            name = Name("+"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(Name("xs"), Scala3TypeRef.array(elementType), isVararg = true)),
            jvmOwnerInternalName = Name("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
            synthesis = Scala3OperatorAlias(Name("plus")),
        )
        val spec = assertInstanceOf(
            RuntimeBackingSpec.ModuleFacade::class.java,
            requireNotNull(RuntimeBackingSpec.of(facadeUnitForAll(listOf(aliasDef(stringType), aliasDef(pairType))))),
        )
        assertEquals(2, spec.facade.operatorAliases.size, "operatorAliases was: ${spec.facade.operatorAliases}")
        for (alias in spec.facade.operatorAliases) {
            assertEquals(
                Name("\$plus"),
                alias.name,
                "an operator alias's own name is never rewritten by vararg disambiguation -- alias was: $alias",
            )
        }
    }

    @Test
    fun `render-parse round-trips a vararg forwarder's hostDescriptor and varargElementInternalName`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/Vararg"),
            moduleInternalName = Name($$"kettle/sample/Vararg$package$"),
            simpleName = Name("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = Name("echo"),
                        descriptor = Name("(Lscala/collection/immutable/Seq;)I"),
                        hostInternalName = Name("kettle/sample/VarargKt"),
                        hostIsStatic = true,
                        hostDescriptor = Name("([Ljava/lang/String;)I"),
                        varargElementInternalName = Name("java/lang/String"),
                    ),
                ),
                defaultForwarders = emptyList(),
                varargCollisionDiagnostics = listOf("kettle: Vararg.routes has 2 overloads ..."),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("vararg ([Ljava/lang/String;)I java/lang/String"), "rendered was: $rendered")
        assertTrue(rendered.contains("collision kettle: Vararg.routes"), "rendered was: $rendered")
        val parsed = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, RuntimeBackingSpec.parse(rendered))
        assertEquals(spec, parsed)
        val parsedForwarder = parsed.facade.forwarders.single()
        assertEquals(Name("([Ljava/lang/String;)I"), parsedForwarder.hostDescriptor)
        assertEquals(Name("java/lang/String"), parsedForwarder.varargElementInternalName)
    }

    // A forwarder whose hostDescriptor diverges from its facade descriptor ONLY on a Nothing/Void erasure
    // split (no vararg, no suspend direct-bridge) has no "vararg"/"directbridge" suffix to carry its
    // hostDescriptor through -- parse must still recover it, not silently fall back to the facade shape.
    @Test
    fun `render-parse round-trips a Nothing-Void-only forwarder's hostDescriptor with no vararg or directbridge suffix`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/nothing/NothingShapes$package"),
            moduleInternalName = Name($$"kettle/nothing/NothingShapes$package$"),
            simpleName = Name($$"NothingShapes$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = Name("boom"),
                        descriptor = Name("(Ljava/lang/String;)Lscala/runtime/Nothing\$;"),
                        hostInternalName = Name("kettle/nothing/NothingShapesKt"),
                        hostIsStatic = true,
                        hostDescriptor = Name("(Ljava/lang/String;)Ljava/lang/Void;"),
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(
            rendered.contains("hostdesc (Ljava/lang/String;)Ljava/lang/Void;"),
            "rendered was: $rendered",
        )
        val parsed = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, RuntimeBackingSpec.parse(rendered))
        assertEquals(spec, parsed)
        assertEquals(
            Name("(Ljava/lang/String;)Ljava/lang/Void;"),
            parsed.facade.forwarders
                .single()
                .hostDescriptor,
        )
    }

    @Test
    fun `parse still accepts a pre-existing 8-part mangled forwarder line unchanged, with no vararg fields`() {
        val line = "forwarder scale scale-abc123 (D)D kettle/sample/Money static companion " +
            "kettle/sample/Money Companion mangled"
        val text = listOf(
            "kettle-backing 1",
            "kind facade",
            "root kettle/sample/Money",
            $$"module kettle/sample/Money$",
            "simple Money",
            line,
        ).joinToString("\n", postfix = "\n")
        val parsed = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, RuntimeBackingSpec.parse(text))
        val forwarder = parsed.facade.forwarders.single()
        assertEquals(Name("scale"), forwarder.name)
        assertEquals(Name("scale-abc123"), forwarder.hostName)
        assertEquals(Name("(D)D"), forwarder.descriptor)
        assertEquals(Name("(D)D"), forwarder.hostDescriptor, "no vararg suffix -- hostDescriptor stays equal to descriptor")
        assertNull(forwarder.varargElementInternalName)
        assertEquals(
            RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
            forwarder.hostNameResolution,
        )
        assertEquals(Name("kettle/sample/Money"), forwarder.companionOuterInternalName)
        assertEquals(Name("Companion"), forwarder.companionFieldName)
    }
}
