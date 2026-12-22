package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.classfile.of
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.support.shouldHaveNames
import halotukozak.kettle.emitter.support.shouldHaveNoVarargElement
import halotukozak.kettle.emitter.support.shouldHaveRootAndModule
import halotukozak.kettle.emitter.support.shouldHaveVarargElement
import halotukozak.kettle.emitter.testing.shouldExistAfterWrite
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3EnumRoot
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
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
    private val pkg = NES("kettle.sample")
    private val point = Scala3TypeRef(pkg, NES("Point"))
    private val color = Scala3TypeRef(pkg, NES("Color"))
    private val function1 = Scala3TypeRef(NES("kotlin.jvm.functions"), NES("Function1"))
    private val function3 = Scala3TypeRef(NES("kotlin.jvm.functions"), NES("Function3"))

    private val caseClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Point"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(
            caseAccessors = [
                Scala3ValDef(
                    NES("x"),
                    Scala3TypeRef.INT,
                ),
                Scala3ValDef(NES("y"), Scala3TypeRef.INT),
            ],
        ),
        ctorParams = [
            Scala3Param(
                NES("x"),
                Scala3TypeRef.INT,
            ),
            Scala3Param(NES("y"), Scala3TypeRef.INT),
        ],
    )

    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Point"))

    private val caseUnit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, caseObjectDef)

    private val enumClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Color"),
        classParent = Scala3TypeRef.OBJECT,
        traitParents = [Scala3TypeRef.REFLECT_ENUM],
        kind = Scala3EnumRoot,
        isSealed = true,
        isAbstract = true,
    )

    private val enumObjectDef = Scala3ObjectDef(
        packageName = pkg,
        simpleName = NES("Color"),
        enumCases = ["RED", "GREEN", "BLUE"].mapIndexed { i, n -> Scala3EnumCase(NES(n), i, color) },
    )

    private val enumUnit = Scala3ClassAndObjectUnit(pkg, NES("Color"), enumClassDef, enumObjectDef)

    private val plainClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = NES("Widget"), classParent = Scala3TypeRef.OBJECT)
    private val plainObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Widget"))
    private val plainClassUnit = Scala3ClassAndObjectUnit(pkg, NES("Widget"), plainClassDef, plainObjectDef)

    private val plainObjectOnlyUnit = Scala3ObjectUnit(
        pkg,
        NES("Solo"),
        objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Solo")),
    )

    private val facadeUnit = Scala3ObjectUnit(
        pkg,
        NES($$"Tops$package"),
        objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
        ),
    )

    // 08-05: a two-forwarder MODULE_FACADE spec -- one static (a file-facade member), one instance (a
    // plain object's own INSTANCE-reached member) -- for the render/parse round-trip below.
    private val twoForwarderFacadeSpec = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = JvmInternalName("kettle/sample/Solo"),
        moduleInternalName = JvmInternalName("kettle/sample/Solo$"),
        simpleName = NES("Solo"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = NES("greet"),
                    descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                    hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                    hostIsStatic = true,
                ),
                RuntimeBackingSpec.Forwarder(
                    name = NES("hi"),
                    descriptor = Descriptor("()Ljava/lang/String;"),
                    hostInternalName = JvmInternalName("kettle/sample/Solo"),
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
        "module kettle/sample/Point$",
        "simple Point",
        "accessor x I",
        "accessor y I",
    ].joinToString("\n", postfix = "\n")

    private val expectedEnumText = [
        "kettle-backing 1",
        "kind enum",
        "root kettle/sample/Color",
        "module kettle/sample/Color$",
        "simple Color",
        "entry RED",
        "entry GREEN",
        "entry BLUE",
    ].joinToString("\n", postfix = "\n")

    @Test
    fun `of returns a CASE spec listing accessors in constructor order`() {
        val spec = RuntimeBackingSpec.of(caseUnit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        spec.shouldHaveNames("kettle/sample/Point", "kettle/sample/Point$", "Point")
        spec.accessors shouldEqual
            listOf(
                RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(NES("y"), Descriptor("I")),
            )
    }

    @Test
    fun `of returns an ENUM spec listing entries in ordinal order`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldBeInstanceOf<RuntimeBackingSpec.EnumClass>()
        spec.shouldHaveNames("kettle/sample/Color", "kettle/sample/Color$", "Color")
        spec.entryNames shouldEqual listOf(NES("RED"), NES("GREEN"), NES("BLUE"))
    }

    @Test
    fun `of returns a MODULE_FACADE spec for a plain class's own companion -- neither case nor enum semantics`() {
        // Fixed: a plain class + companion pair previously
        // built NO spec at all for the companion, a real, reproduced NoSuchFieldError: MODULE$ at the
        // consumer's runtime the moment ANY companion member was called. `allFor` now builds a
        // companionFacadeSpec independent of ownSpec (which stays null here -- the fixture's plain class
        // has no properties of its own, only a companion).
        val spec = RuntimeBackingSpec.of(plainClassUnit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.shouldHaveRootAndModule("kettle/sample/Widget", "kettle/sample/Widget$")
        withClue("the fixture companion declares no methods") {
            spec.facade.forwarders.shouldBeEmpty()
        }
    }

    @Test
    fun `of returns a MODULE_FACADE spec for a plain object and for the package facade -- 08-05 closes the null gap`() {
        val soloSpec = RuntimeBackingSpec.of(plainObjectOnlyUnit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        soloSpec.shouldHaveRootAndModule("kettle/sample/Solo", "kettle/sample/Solo$")
        withClue("the fixture object declares no methods") {
            soloSpec.facade.forwarders.shouldBeEmpty()
        }

        val facadeSpec = RuntimeBackingSpec.of(facadeUnit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        withClue("the fixture facade declares no methods") {
            facadeSpec.facade.forwarders.shouldBeEmpty()
        }
    }

    @Test
    fun `render produces the exact case-class sidecar text`() {
        val spec = RuntimeBackingSpec.of(caseUnit).shouldNotBeNull()
        RuntimeBackingSpec.render(spec) shouldEqual expectedCaseText
    }

    @Test
    fun `render produces the exact enum sidecar text`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldNotBeNull()
        RuntimeBackingSpec.render(spec) shouldEqual expectedEnumText
    }

    @Test
    fun `parse of a rendered case-class spec round-trips`() {
        val spec = RuntimeBackingSpec.of(caseUnit).shouldNotBeNull()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `parse of a rendered enum spec round-trips`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldNotBeNull()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `parse of a rendered AnyVal value-class spec round-trips and renders the accessor line`() {
        val spec = RuntimeBackingSpec.ValueClass(
            rootInternalName = JvmInternalName("kettle/sample/Percent"),
            moduleInternalName = JvmInternalName("kettle/sample/Percent\$"),
            simpleName = NES("Percent"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("()I"))],
            anyValAccessor = NES("kettle\$sample\$Percent\$\$value"),
        )
        val text = RuntimeBackingSpec.render(spec)
        text shouldContain "anyval kettle\$sample\$Percent\$\$value"
        RuntimeBackingSpec.parse(text) shouldEqual spec
    }

    @Test
    fun `parse of a rendered AnyVal value-class spec with members round-trips`() {
        val spec = RuntimeBackingSpec.ValueClass(
            rootInternalName = JvmInternalName("kettle/sample/Percent"),
            moduleInternalName = JvmInternalName("kettle/sample/Percent\$"),
            simpleName = NES("Percent"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("()I"))],
            anyValAccessor = NES("value"),
            anyValMembers = [
                RuntimeBackingSpec.ValueClassMemberBridge(
                    name = NES("plus"),
                    descriptor = Descriptor("(I)I"),
                    hostInternalName = JvmInternalName("kettle/sample/Percent"),
                    hostName = NES("plus"),
                    underlyingFieldName = NES("value"),
                ),
            ],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `parse of a rendered AnyVal value-class spec with default-argument root forwards round-trips`() {
        val spec = RuntimeBackingSpec.ValueClass(
            rootInternalName = JvmInternalName("kettle/sample/Percent"),
            moduleInternalName = JvmInternalName("kettle/sample/Percent\$"),
            simpleName = NES("Percent"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("()I"))],
            anyValAccessor = NES("value"),
            anyValRootForwards = [
                RuntimeBackingSpec.AnyValRootForward(NES("plus"), Descriptor("(I)Ljava/lang/String;")),
            ],
        )
        val text = RuntimeBackingSpec.render(spec)
        text shouldContain "anyvalrootforward plus (I)Ljava/lang/String;"
        RuntimeBackingSpec.parse(text) shouldEqual spec
    }

    @Test
    fun `a value-class spec without an AnyVal accessor renders no anyval line`() {
        val spec = RuntimeBackingSpec.ValueClass(
            rootInternalName = JvmInternalName("kettle/sample/Percent"),
            moduleInternalName = JvmInternalName("kettle/sample/Percent\$"),
            simpleName = NES("Percent"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("()I"))],
        )
        RuntimeBackingSpec.render(spec) shouldNotContain "anyval"
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `parse of a rendered companion-creators spec round-trips`() {
        val spec = RuntimeBackingSpec.CompanionCreators(
            rootInternalName = JvmInternalName("kettle/sample/Counter\$Companion"),
            moduleInternalName = null,
            simpleName = NES("Companion"),
            ownerInternalName = JvmInternalName("kettle/sample/Counter"),
            constructorDescriptors = [Descriptor("(I)V"), Descriptor("(Ljava/lang/String;I)V")],
        )
        RuntimeBackingSpec.render(spec) shouldEqual
            listOf(
                "kettle-backing 1",
                "kind companion_creators",
                "root kettle/sample/Counter\$Companion",
                "module ",
                "simple Companion",
                "owner kettle/sample/Counter",
                "creator (I)V",
                "creator (Ljava/lang/String;I)V",
            ).joinToString("\n", postfix = "\n")
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `render produces one forwarder line per member, static and instance both readable, and parse round-trips it`() {
        val rendered = RuntimeBackingSpec.render(twoForwarderFacadeSpec)
        rendered shouldEqual
            listOf(
                "kettle-backing 1",
                "kind facade",
                "root kettle/sample/Solo",
                "module kettle/sample/Solo$",
                "simple Solo",
                "forwarder greet greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/TopsKt static",
                "forwarder hi hi ()Ljava/lang/String; kettle/sample/Solo instance",
            ).joinToString("\n", postfix = "\n")
        RuntimeBackingSpec.parse(rendered) shouldEqual twoForwarderFacadeSpec
    }

    @Test
    fun `render uses the forwarder's hostName, not its name, when the two differ`() {
        // A property-derived forwarder (defaultOrigin -> getDefaultOrigin): the module's own forwarding
        // method must still be named `defaultOrigin` (the Scala-visible identity), but the sidecar's
        // forwarder line must carry BOTH names so the real host lookup targets `getDefaultOrigin`.
        val propertyForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES($$"Tops$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("defaultOrigin"),
                        descriptor = Descriptor("()Lkettle/sample/Point;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                        hostName = NES("getDefaultOrigin"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(propertyForwarderSpec)
        rendered shouldContain
            "forwarder defaultOrigin getDefaultOrigin ()Lkettle/sample/Point; kettle/sample/TopsKt static"
        RuntimeBackingSpec.parse(rendered) shouldEqual propertyForwarderSpec
    }

    @Test
    fun `render carries the optional mangled token, and parse round-trips it`() {
        val mangledForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Meters$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Meters$package$"),
            simpleName = NES("Meters"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("stretch"),
                        descriptor = Descriptor("(D)D"),
                        hostInternalName = JvmInternalName("kettle/sample/MetersKt"),
                        hostIsStatic = true,
                        hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(mangledForwarderSpec)
        rendered shouldContain "forwarder stretch stretch (D)D kettle/sample/MetersKt static mangled"
        RuntimeBackingSpec.parse(rendered) shouldEqual mangledForwarderSpec
        // A pre-17-02 line with no trailing token still parses as EXACT.
        val legacy =
            RuntimeBackingSpec
                .parse(rendered.replace(" static mangled", " static"))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        legacy.facade.forwarders
            .single()
            .hostNameResolution shouldEqual RuntimeBackingSpec.HostNameResolution.EXACT
    }

    @Test
    fun `render carries the optional companion suffix, and parse round-trips it`() {
        val companionForwarderSpec = RuntimeBackingSpec.CaseClass(
            rootInternalName = JvmInternalName("kettle/sample/Point"),
            moduleInternalName = JvmInternalName("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = [RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I"))],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("origin"),
                        descriptor = Descriptor("()Lkettle/sample/Point;"),
                        hostInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
                        hostIsStatic = false,
                        companionOuterInternalName = JvmInternalName("kettle/sample/Point"),
                        companionFieldName = NES("Companion"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(companionForwarderSpec)
        rendered shouldContain
            $$"forwarder origin origin ()Lkettle/sample/Point; kettle/sample/Point$Companion instance " +
            "companion kettle/sample/Point Companion"
        RuntimeBackingSpec.parse(rendered) shouldEqual companionForwarderSpec
    }

    @Test
    fun `a relocated companion apply's default forwarder targets the real host name, not apply`() {
        // A top-level `fun Cfg(from: Cfg = ..., width: Int)` re-homed onto Cfg's own companion as `apply`:
        // the full-arity overload's forwarder already targets its real host (jvmMethodName = Name("Cfg")) via the
        // pre-existing Forwarder.hostName path -- the reduced-arity overload's DefaultForwarder must target
        // that SAME real host for its `$default` call, not the Scala-visible method name `apply`.
        val cfg = Scala3TypeRef(pkg, NES("Cfg"))
        val full = Scala3DefDef(
            name = NES("apply"),
            returnType = cfg,
            params = [
                Scala3Param(
                    NES("from"),
                    cfg,
                ),
                Scala3Param(NES("width"), Scala3TypeRef.INT),
            ],
            jvmMethodName = NES("Cfg"),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced])
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Cfg"), classDef, objectDef)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()

        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldEqual NES("apply")
        defaultForwarder.hostName shouldEqual NES("Cfg")
        defaultForwarder.hostInternalName shouldEqual JvmInternalName("kettle/sample/CfgFactoryKt")
        defaultForwarder.receiverSource shouldEqual DefaultReceiverSource.NONE
        defaultForwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;")

        // Pins the already-working full-arity path as the reference this new field must match.
        val fullArityForwarder = spec.facade.forwarders.single { it.name == NES("apply") }
        fullArityForwarder.hostName shouldEqual NES("Cfg")
        fullArityForwarder.hostIsStatic.shouldBeTrue()
    }

    @Test
    fun `a default forwarder whose host name equals its name renders byte-identically to before`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Greet$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Greet$package$"),
            simpleName = NES("Greet"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/GreetKt"),
                        defaultMethodDescriptor = Descriptor(
                            "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;",
                        ),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = [Descriptor("Ljava/lang/String;")],
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        val line = rendered.lines().single { it.startsWith("defaultforward ") }
        line shouldEqual
            "defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
            "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    @Test
    fun `a default forwarder over a bridged Duration passes its underlying long to the default host`() {
        val duration = Scala3TypeRef(NES("kotlin.time"), NES("Duration"))
        val period = Scala3Param(NES("period"), duration)
        val full = Scala3DefDef(
            name = NES("stretched"),
            returnType = duration,
            receiverParam = Scala3Param(NES("base"), duration),
            params = [Scala3Param(NES("label"), Scala3TypeRef.STRING), period],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/StretchKt"),
            jvmOwnerIsStatic = true,
            valueClassMangledHost = true,
            directBridgeReturn = true,
            directBridgeReceiver = true,
            directBridgeParamIndices = setOf(1),
            directBridgeUnderlying = mapOf(
                Scala3DefDef.BRIDGE_RETURN to Scala3TypeRef.LONG,
                Scala3DefDef.BRIDGE_RECEIVER to Scala3TypeRef.LONG,
                1 to Scala3TypeRef.LONG,
            ),
        )
        val dropPeriod = full.copy(
            params = [Scala3Param(NES("label"), Scala3TypeRef.STRING)],
            directBridgeParamIndices = [],
            synthesis = Scala3DefaultForward(droppedParams = [period], mask = 2, droppedDirectResultIndices = setOf(1)),
        )
        val unit =
            Scala3ObjectUnit(pkg, NES("Stretch"), Scala3ObjectDef(pkg, NES("Stretch"), methods = [full, dropPeriod]))

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.descriptor shouldEqual Descriptor("(Lkotlin/time/Duration;Ljava/lang/String;)Lkotlin/time/Duration;")
        forwarder.defaultMethodDescriptor shouldEqual Descriptor("(JLjava/lang/String;JILjava/lang/Object;)J")
        forwarder.droppedParamDescriptors shouldEqual [Descriptor("J")]
        forwarder.valueClassArgIndices shouldEqual setOf(0)
        forwarder.valueClassReturn.shouldBeTrue()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `a diverging default-forwarder host name survives render and parse`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Cfg$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Cfg$package$"),
            simpleName = NES("Cfg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("apply"),
                        hostName = NES("Cfg"),
                        descriptor = Descriptor("(I)Lkettle/sample/Cfg;"),
                        hostInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
                        defaultMethodDescriptor = Descriptor(
                            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
                        ),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = [Descriptor("Lkettle/sample/Cfg;")],
                    ),
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("apply"),
                        hostName = NES("make"),
                        descriptor = Descriptor("()Lkettle/sample/Widget;"),
                        hostInternalName = JvmInternalName($$"kettle/sample/Widget$Companion"),
                        defaultMethodDescriptor = Descriptor(
                            $$"(Lkettle/sample/Widget$Companion;ILjava/lang/Object;)Lkettle/sample/Widget;",
                        ),
                        receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
                        mask = 1,
                        droppedParamDescriptors = [Descriptor("I")],
                        companionOuterInternalName = JvmInternalName("kettle/sample/Widget"),
                        companionFieldName = NES("Companion"),
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        val lines = rendered.lines().filter { it.startsWith("defaultforward ") }
        lines shouldHaveSize 2
        lines[0] shouldEndWith " host Cfg"
        lines[1] shouldEndWith " host make"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    @Test
    fun `a legacy defaultforward line without a host token parses with hostName equal to name`() {
        // A sidecar written before this field existed never carried a host token -- the diverging-name
        // shape above (the `Json`-relocation fix) is precisely what the token was added for.
        val legacyText = [
            "kettle-backing 1",
            "kind facade",
            "root kettle/sample/Greet",
            "module kettle/sample/Greet$",
            "simple Greet",
            "defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
                "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;",
        ].joinToString("\n", postfix = "\n")
        val parsed = RuntimeBackingSpec.parse(legacyText).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = parsed.facade.defaultForwarders.single()
        forwarder.name shouldEqual NES("greet")
        forwarder.hostName shouldEqual NES("greet")
    }

    @Test
    fun `a value-class-mangled default forwarder keeps targeting its Kotlin name`() {
        val cfg = Scala3TypeRef(pkg, NES("Cfg"))
        val full = Scala3DefDef(
            name = NES("apply"),
            returnType = cfg,
            params = [
                Scala3Param(
                    NES("from"),
                    cfg,
                ),
                Scala3Param(NES("width"), Scala3TypeRef.INT),
            ],
            jvmMethodName = NES("Cfg-abc123"),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
            valueClassMangledHost = true,
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced])
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Cfg"), classDef, objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldEqual NES("apply")
        defaultForwarder.hostName shouldEqual NES("apply")
    }

    @Test
    fun `a re-homed value-class-mangled factory forwards to its Kotlin source name prefix`() {
        val cfg = Scala3TypeRef(pkg, NES("Cfg"))
        val full = Scala3DefDef(
            name = NES("apply"),
            returnType = cfg,
            params = [Scala3Param(NES("from"), cfg), Scala3Param(NES("width"), Scala3TypeRef.INT)],
            jvmMethodName = NES("Cfg"),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
            valueClassMangledHost = true,
            hostSourceName = NES("Cfg"),
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val unit =
            Scala3ClassAndObjectUnit(
                pkg,
                NES("Cfg"),
                classDef,
                Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced]),
            )

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.defaultForwarders
            .single()
            .hostName shouldEqual NES("Cfg")
        spec.facade.forwarders
            .single { it.name == NES("apply") }
            .hostName shouldEqual NES("Cfg")
    }

    @Test
    fun `an @JvmName-renamed top-level function's default forwarder targets the JVM name`() {
        val reduced = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.UNIT,
            jvmMethodName = NES("hello"),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("title"), Scala3TypeRef.STRING)],
                mask = 1,
            ),
        )
        val facade = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TopsKt"),
            methods = listOf(reduced),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), objectDef = facade)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldEqual NES("greet")
        defaultForwarder.hostName shouldEqual NES("hello")
    }

    @Test
    fun `parse rejects text whose first line is not the format header`() {
        val ex = shouldThrow<IllegalArgumentException> {
            RuntimeBackingSpec.parse("not-a-header\nkind case\n")
        }
        ex.message.shouldNotBeNull() shouldContain "kettle-backing 1"
    }

    // scalac keeps Lscala/runtime/Nothing$; on the facade side while kotlinc's real host erases Nothing to
    // java.lang.Void -- the SAME shape of divergence a vararg or a suspend direct-bridge already explains.
    @Test
    fun `a Forwarder whose facade and host differ only by Nothing versus Void is accepted`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("boom"),
            descriptor = Descriptor("(Ljava/lang/String;)Lscala/runtime/Nothing$;"),
            hostInternalName = JvmInternalName("p/BoomKt"),
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/Void;"),
        )
        forwarder.hostDescriptor shouldEqual Descriptor("(Ljava/lang/String;)Ljava/lang/Void;")
    }

    @Test
    fun `a Forwarder with an unexplained facade and host divergence is still rejected`() {
        shouldThrow<IllegalArgumentException> {
            RuntimeBackingSpec.Forwarder(
                name = NES("bad"),
                descriptor = Descriptor("(I)V"),
                hostInternalName = JvmInternalName("p/BadKt"),
                hostIsStatic = true,
                hostDescriptor = Descriptor("(J)V"),
            )
        }
    }

    @Test
    fun `writeTo a case-class unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Point.case_class.kettle-backing")
        sidecarPath.shouldExist()
        written shouldContain sidecarPath
        Files.readString(sidecarPath) shouldEqual expectedCaseText
    }

    @Test
    fun `writeTo an enum unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(enumUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Color.enum.kettle-backing")
        sidecarPath.shouldExist()
        written shouldContain sidecarPath
        Files.readString(sidecarPath) shouldEqual expectedEnumText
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
        sidecarPath shouldExistAfterWrite written
        written shouldContain sidecarPath
        Files.readString(sidecarPath) shouldContain "kind facade"
    }

    @Test
    fun `writeTo a plain object-only unit now writes a MODULE_FACADE sidecar -- 08-05 closes the null gap`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(plainObjectOnlyUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Solo.module_facade.kettle-backing")
        sidecarPath.shouldExist()
        written shouldContain sidecarPath
        Files.readString(sidecarPath) shouldContain "kind facade"
    }

    // ---- 08-07: nested case classes ----

    private val nestedLeft = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Left"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.INT)]),
        ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.INT)],
        owner = Scala3TypeRef(pkg, NES("Either")),
    )
    private val nestedLeftCompanion = Scala3ObjectDef(packageName = pkg, simpleName = NES("Left"))
    private val eitherObjectDef = Scala3ObjectDef(
        packageName = pkg,
        simpleName = NES("Either"),
        nestedClasses = [nestedLeft],
        nestedObjects = [nestedLeftCompanion],
    )
    private val eitherClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Either"),
        classParent = Scala3TypeRef.OBJECT,
        isSealed = false,
    )
    private val eitherUnit = Scala3ClassAndObjectUnit(pkg, NES("Either"), eitherClassDef, eitherObjectDef)

    @Test
    fun `allFor returns one CASE spec per nested case class, dollar-joined JVM names, plus the outer companion's own MODULE_FACADE spec`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)

        // eitherClassDef is neither case nor enum, so it contributes no ownSpec of its own -- but it DOES
        // have a companion (eitherObjectDef), so `allFor` now also builds that companion's own
        // MODULE_FACADE spec (companion-facade gap closed 2026-08-29), listed BEFORE the nested one.
        specs shouldHaveSize 2
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Either$Left", $$"kettle/sample/Either$Left$", "Left")
        nestedSpec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I")))

        val companionSpec = specs.filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        companionSpec.rootInternalName.toString() shouldEqual "kettle/sample/Either"
    }

    @Test
    fun `of now returns the unit's OWN companion facade spec, never a nested one -- companion-facade gap closed 2026-08-29`() {
        // Before the companion-facade fix, eitherUnit's own classDef (neither case nor enum, no properties)
        // contributed no spec at all, so of() (allFor().firstOrNull()) fell through to the FIRST NESTED
        // spec instead. Now `allFor` lists the unit's OWN companion facade spec first, so of() returns
        // THAT -- matching its own documented contract ("for unit's OWN root/companion pair only -- never
        // a nested one"), a genuine improvement, not a regression to explain away.
        val spec = RuntimeBackingSpec.of(eitherUnit).shouldNotBeNull()
        spec.simpleName.toString() shouldEqual "Either"
        spec.shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
    }

    @Test
    fun `writeTo an outer unit with a nested case class writes one disambiguated sidecar per spec`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(eitherUnit, tmp, createRootClassFile = false)

        val nestedSidecarPath = tmp.resolve($$"kettle/sample/Either$Left.case_class.kettle-backing")
        nestedSidecarPath shouldExistAfterWrite written
        written shouldContain nestedSidecarPath
        Files.readString(nestedSidecarPath) shouldContain $$"root kettle/sample/Either$Left"

        // The outer Either itself is neither case nor enum, but it DOES have a companion (eitherObjectDef)
        // -- companion-facade gap closed 2026-08-29 -- so it now ALSO gets its own sidecar.
        val outerSidecarPath = tmp.resolve("kettle/sample/Either.module_facade.kettle-backing")
        outerSidecarPath shouldExistAfterWrite written
        written shouldContain outerSidecarPath
        Files.readString(outerSidecarPath) shouldContain "root kettle/sample/Either"
    }

    // ---- Nested plain (non-case) classes ----

    private val nestedInner = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Inner"),
        classParent = Scala3TypeRef.OBJECT,
        values = [
            Scala3ValDef(NES("count"), Scala3TypeRef.INT),
            Scala3ValDef(NES("label"), Scala3TypeRef.STRING, isMutable = true),
        ],
        owner = Scala3TypeRef(pkg, NES("Outer")),
    )
    private val outerObjectDefWithPlainInner = Scala3ObjectDef(
        packageName = pkg,
        simpleName = NES("Outer"),
        nestedClasses = [nestedInner],
    )
    private val outerClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = NES("Outer"), classParent = Scala3TypeRef.OBJECT)
    private val outerUnit = Scala3ClassAndObjectUnit(pkg, NES("Outer"), outerClassDef, outerObjectDefWithPlainInner)

    @Test
    fun `allFor gives a nested plain class a PLAIN_ACCESSORS spec, dollar-joined JVM name`() {
        val specs = RuntimeBackingSpec.allFor(outerUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.PlainAccessors>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Outer$Inner", null, "Inner")
        nestedSpec.accessors shouldEqual
            listOf(
                RuntimeBackingSpec.Accessor(NES("count"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(
                    NES("label"),
                    Descriptor("Ljava/lang/String;"),
                    isMutable = true,
                ),
            )
    }

    @Test
    fun `allFor gives a nested plain class with no properties no spec at all`() {
        val emptyInner = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Empty"),
            classParent = Scala3TypeRef.OBJECT,
            owner = Scala3TypeRef(pkg, NES("Outer")),
        )
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Outer"), nestedClasses = [emptyInner])
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Outer"), outerClassDef, objectDef)
        RuntimeBackingSpec.allFor(unit).filter { it is RuntimeBackingSpec.PlainAccessors }.shouldBeEmpty()
    }

    @Test
    fun `allFor gives a nested trait with values no PLAIN_ACCESSORS spec`() {
        val traitWithValues = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Traity"),
            kind = Scala3Trait,
            values = [Scala3ValDef(NES("x"), Scala3TypeRef.INT)],
            owner = Scala3TypeRef(pkg, NES("Outer")),
        )
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Outer"), nestedClasses = [traitWithValues])
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Outer"), outerClassDef, objectDef)
        RuntimeBackingSpec.allFor(unit).filter { it is RuntimeBackingSpec.PlainAccessors }.shouldBeEmpty()
    }

    @Test
    fun `the pre-existing nested case class still gets the same CASE spec after generalizing to plain classes`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Either$Left", $$"kettle/sample/Either$Left$", "Left")
        nestedSpec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I")))
    }

    // ---- forwarders/accessors this project's own example project surfaced as missing ----

    @Test
    fun `a facade's val property gets a forwarder whose hostName is the getter convention name`() {
        // A top-level `val defaultOrigin: Point`, mapped exactly the way KotlinToScala3Mapper.mapFile does:
        // Scala3ObjectDef.values carries it, jvmOwnerInternalName pointing at the real file-facade host.
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
            values = listOf(
                Scala3ValDef(
                    NES("defaultOrigin"),
                    point,
                    jvmOwnerInternalName = JvmInternalName("kettle/sample/TopsKt"),
                ),
            ),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TopsKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 1
        val forwarder = spec.facade.forwarders.single()
        forwarder.name shouldEqual NES("defaultOrigin")
        forwarder.hostName shouldEqual NES("getDefaultOrigin")
        forwarder.descriptor shouldEqual Descriptor("()Lkettle/sample/Point;")
        forwarder.hostInternalName shouldEqual JvmInternalName("kettle/sample/TopsKt")
        forwarder.hostIsStatic.shouldBeTrue()
    }

    @Test
    fun `a data class's own companion method beyond apply-unapply gets a CASE_CLASS forwarder`() {
        // Point(x, y) with a Kotlin companion declaring `fun origin(): Point`, merged into this unit's
        // objectDef exactly the way KotlinToScala3Mapper.mapDataClassCompanion does.
        val companionWithOrigin = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = listOf(
                halotukozak.kettle.model.scala3.Scala3DefDef(
                    name = NES("origin"),
                    returnType = point,
                    jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
                    jvmOwnerIsStatic = false,
                ),
            ),
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithOrigin)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        spec.accessors shouldEqual
            listOf(
                RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(NES("y"), Descriptor("I")),
            )
        spec.facade?.forwarders.orEmpty() shouldHaveSize 1
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single()
        forwarder.name shouldEqual NES("origin")
        withClue("a Kotlin fun's host name equals its own name, unlike a val's") {
            forwarder.hostName shouldEqual NES("origin")
        }
        forwarder.hostInternalName shouldEqual JvmInternalName($$"kettle/sample/Point$Companion")
        withClue("a companion method is reached through an instance, not statically") {
            forwarder.hostIsStatic.shouldBeFalse()
        }
        // A companion's singleton is NOT an INSTANCE field on itself -- it's a named static field
        // ("Companion", Kotlin's own measured convention) on the OUTER class.
        forwarder.companionOuterInternalName shouldEqual JvmInternalName("kettle/sample/Point")
        forwarder.companionFieldName shouldEqual NES("Companion")
    }

    @Test
    fun `a data class with a companion declaring nothing beyond apply-unapply gets no forwarders`() {
        // caseUnit's own companion (caseObjectDef) declares no extra methods -- regression guard that the
        // forwarders field stays genuinely empty, not silently populated from nothing.
        val spec = RuntimeBackingSpec.of(caseUnit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        spec.facade
            ?.forwarders
            .orEmpty()
            .shouldBeEmpty()
    }

    @Test
    fun `a plain class's own constructor property gets a PLAIN_ACCESSORS spec with no companion needed`() {
        // class Box<out T>(val value: T) -- no Kotlin companion object at all, exactly KotlinToScala3Mapper's
        // own shape for a plain class with no source companion (objectDef stays null).
        val boxClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = listOf(Scala3ValDef(NES("value"), Scala3TypeRef.INT)),
        )
        val unit = Scala3ClassUnit(pkg, NES("Box"), boxClassDef)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
        spec.rootInternalName.toString() shouldEqual "kettle/sample/Box"
        spec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I")))
    }

    @Test
    fun `a case class's body properties and constructor var setter get a PLAIN_ACCESSORS spec of their own`() {
        val counter = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Counter"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
            values = listOf(
                Scala3ValDef(NES("n"), Scala3TypeRef.INT, isMutable = true),
                Scala3ValDef(NES("total"), Scala3TypeRef.LONG, isMutable = true),
            ),
            kind = Scala3CaseClass([Scala3ValDef(NES("n"), Scala3TypeRef.INT)]),
        )
        val unit = Scala3ClassUnit(pkg, NES("Counter"), counter)

        val plain = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.PlainAccessors>().single()
        plain.accessors shouldEqual listOf(
            RuntimeBackingSpec.Accessor(NES("n"), Descriptor("I"), isMutable = true),
            RuntimeBackingSpec.Accessor(NES("total"), Descriptor("J"), isMutable = true),
        )
    }

    @Test
    fun `a case class with only constructor vals gets no PLAIN_ACCESSORS spec`() {
        val unit = Scala3ClassUnit(pkg, NES("Point"), caseClassDef)
        RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.PlainAccessors>().shouldBeEmpty()
    }

    @Test
    fun `a plain class with no properties at all still returns null, not a PLAIN_ACCESSORS spec`() {
        val emptyPlainClassDef =
            Scala3ClassDef(packageName = pkg, simpleName = NES("Empty"), classParent = Scala3TypeRef.OBJECT)
        val unit = Scala3ClassUnit(pkg, NES("Empty"), emptyPlainClassDef)
        RuntimeBackingSpec.of(unit).shouldBeNull()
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
            simpleName = NES("AbstractList"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(Scala3ValDef(NES("size"), Scala3TypeRef.INT, isAbstract = true)),
        )
        val unit = Scala3ClassUnit(pkg, NES("AbstractList"), abstractListClassDef)
        RuntimeBackingSpec.of(unit).shouldBeNull()
    }

    @Test
    fun `a mix of abstract and concrete properties backs only the concrete one`() {
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Mixed"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(
                Scala3ValDef(NES("size"), Scala3TypeRef.INT, isAbstract = true),
                Scala3ValDef(NES("value"), Scala3TypeRef.INT),
            ),
        )
        val unit = Scala3ClassUnit(pkg, NES("Mixed"), classDef)
        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
        spec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I")))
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
            simpleName = NES("Continuation"),
            kind = Scala3Trait,
            values = listOf(
                Scala3ValDef(
                    NES("context"),
                    Scala3TypeRef.OBJECT,
                    isAbstract = true,
                    jvmGetterName = NES("getContext"),
                ),
            ),
        )
        val unit = Scala3ClassUnit(pkg, NES("Continuation"), continuationLike)
        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.DirectBoxBridgeRoot>()
        spec.directBoxBridges shouldHaveSize 1
        val bridge = spec.directBoxBridges.single()
        bridge.name shouldEqual NES("context")
        bridge.hostName shouldEqual NES("getContext")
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
            simpleName = NES("AbstractList"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = listOf(
                Scala3ValDef(
                    NES("size"),
                    Scala3TypeRef.INT,
                    isAbstract = true,
                    jvmGetterName = NES("getSize"),
                    targetName = NES("getSize"),
                ),
            ),
        )
        val unit = Scala3ClassUnit(pkg, NES("AbstractList"), abstractListLike)
        RuntimeBackingSpec.of(unit).shouldBeNull()
    }

    @Test
    fun `propertyNameBridges backs an abstract CLASS's fresh abstract property -- AbstractBody-kindLike shape`() {
        // A fresh abstract property of a class carries no `targetName` (dotc would make every Scala override
        // repeat it), so the class itself must expose `kindLike()` and route the real abstract
        // `getKindLike()` back to it.
        val abstractBodyLike = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("AbstractBody"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = [
                Scala3ValDef(
                    NES("kindLike"),
                    Scala3TypeRef.STRING,
                    isAbstract = true,
                    jvmGetterName = NES("getKindLike"),
                ),
            ],
        )
        val unit = Scala3ClassUnit(pkg, NES("AbstractBody"), abstractBodyLike)
        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.DirectBoxBridgeRoot>()
        val bridge = spec.directBoxBridges.single()
        (bridge.name to bridge.hostName) shouldEqual (NES("kindLike") to NES("getKindLike"))
        bridge.descriptor shouldEqual Descriptor("()Ljava/lang/String;")
        bridge.hostDescriptor shouldEqual bridge.descriptor
    }

    @Test
    fun `PLAIN_ACCESSORS spec render-parse round-trips`() {
        val spec = RuntimeBackingSpec.PlainAccessors(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I"))],
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "kind plain"
        rendered shouldContain "accessor value I"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    // ---- facadeForwarders builds the descriptor with context parameters leading -- tested by actually
    // emitting a forwarder rather than assumed. ----

    private val logger = Scala3TypeRef(pkg, NES("Logger"))
    private val box = Scala3TypeRef(pkg, NES("Box"))

    private fun facadeUnitFor(method: Scala3DefDef): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Ctx$package"),
            isSynthetic = true,
            methods = [method],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CtxKt"),
        )
        return Scala3ObjectUnit(pkg, NES($$"Ctx$package"), objectDef = objectDef)
    }

    @Test
    fun `a single context parameter is placed FIRST in the forwarder descriptor`() {
        val method = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(NES("logger"), logger)],
            params = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.name shouldEqual NES("greet")
        forwarder.descriptor shouldEqual Descriptor("(Lkettle/sample/Logger;Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `two context parameters are placed in order, both ahead of the regular parameter`() {
        val method = Scala3DefDef(
            name = NES("greetTwo"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [
                Scala3Param(
                    NES("logger"),
                    logger,
                ),
                Scala3Param(NES("extra"), Scala3TypeRef.STRING),
            ],
            params = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldEqual
            Descriptor("(Lkettle/sample/Logger;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `context, then receiver, then regular -- matching the measured kotlinc erasure order`() {
        val method = Scala3DefDef(
            name = NES("described"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(NES("logger"), logger)],
            receiverParam = Scala3Param(NES("box"), box),
            params = [Scala3Param(NES("suffix"), Scala3TypeRef.STRING)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldEqual
            Descriptor("(Lkettle/sample/Logger;Lkettle/sample/Box;Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `a method with NO context parameters produces exactly the previous descriptor -- regression`() {
        val method = Scala3DefDef(
            name = NES("greetPlain"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldEqual Descriptor("(Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `a context parameter whose type has no JVM descriptor makes the forwarder SKIPPED, not wrongly emitted`() {
        // Scala3TypeRef.array requires exactly one type argument -- JvmDescriptorsTest's own "badArray"
        // idiom, reused here to force JvmDescriptors.methodDescriptor to throw, exercising the existing
        // runCatching safety contract for a context-parameter-typed forwarder specifically.
        val badArray = Scala3TypeRef(
            NES("scala"),
            NES("Array"),
            typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT],
        )
        val method = Scala3DefDef(
            name = NES("brokenContext"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(NES("bad"), badArray)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders.shouldBeEmpty()
    }

    // ---- Default-value half: trailing-default-suffix overload runtime backing ----

    @Test
    fun `a top-level function's trailing-default overload gets a MODULE_FACADE defaultForwarders entry`() {
        val primary = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("name"), Scala3TypeRef.STRING),
                Scala3Param(NES("greeting"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/TopsKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("greeting"), Scala3TypeRef.STRING)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TopsKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.name shouldEqual NES("greet")
        forwarder.descriptor shouldEqual Descriptor("(Ljava/lang/String;)Ljava/lang/String;")
        forwarder.hostInternalName shouldEqual JvmInternalName("kettle/sample/TopsKt")
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;")
        forwarder.receiverSource shouldEqual DefaultReceiverSource.NONE
        forwarder.mask shouldEqual 2
        forwarder.droppedParamDescriptors shouldEqual listOf(Descriptor("Ljava/lang/String;"))
    }

    private fun suspendDefaultFacadeSpec(): RuntimeBackingSpec.ModuleFacade {
        val primary = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("name"), Scala3TypeRef.STRING),
                Scala3Param(NES("greeting"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/TopsKt"),
            suspendClause = SuspendClause(
                Scala3Param(NES($$"$completion"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
            ),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("greeting"), Scala3TypeRef.STRING)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TopsKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)
        return RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
    }

    @Test
    fun `a suspend function's trailing-default overload forwards to a default method that takes the Continuation before the mask`() {
        val spec = suspendDefaultFacadeSpec()

        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.isSuspend.shouldBeTrue()
        forwarder.descriptor shouldEqual
            Descriptor("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.defaultMethodDescriptor shouldEqual Descriptor(
            "(Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;",
        )
        forwarder.mask shouldEqual 2
        forwarder.droppedParamDescriptors shouldEqual listOf(Descriptor("Ljava/lang/String;"))
    }

    @Test
    fun `a synthesized suspend default overload is not also backed as an ordinary suspend forwarder`() {
        val spec = suspendDefaultFacadeSpec()

        spec.facade.suspendForwarders
            .single()
            .descriptor shouldEqual
            Descriptor("(Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
    }

    @Test
    fun `a suspend default forwarder survives render and parse`() {
        val spec = suspendDefaultFacadeSpec()

        val rendered = RuntimeBackingSpec.render(spec)
        rendered.lines().single { it.startsWith("defaultforward ") } shouldEndWith " suspend"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    private val tagConsumer = Scala3TypeRef(pkg, NES("TagConsumer"))

    @Test
    fun `a $default forwarder erases a bounded generic receiver to its bound, not Object`() {
        // kotlinc erases a bounded type parameter to its bound, so the real host's receiver slot is the bound's class.
        val cRef = Scala3TypeRef(null, NES("C"), isTypeParamRef = true)
        val tRef = Scala3TypeRef(null, NES("T"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = NES("body"),
            returnType = tRef,
            typeParams = listOf(
                Scala3TypeParam(NES("T")),
                Scala3TypeParam(NES("C"), upperBound = tagConsumer),
            ),
            receiverParam = Scala3Param(NES("c"), cRef),
            params = listOf(
                Scala3Param(NES("classes"), Scala3TypeRef.STRING),
                Scala3Param(NES("block"), function1),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/TagsKt"),
        )
        val dropBlock = primary.copy(
            params = listOf(Scala3Param(NES("classes"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("block"), function1)],
                mask = 2,
            ),
        )
        val dropBoth = primary.copy(
            params = emptyList(),
            synthesis = Scala3DefaultForward(
                droppedParams = [
                    Scala3Param(NES("classes"), Scala3TypeRef.STRING),
                    Scala3Param(NES("block"), function1),
                ],
                mask = 3,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tags$package"),
            isSynthetic = true,
            methods = listOf(primary, dropBlock, dropBoth),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TagsKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tags$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.defaultForwarders shouldHaveSize 2
        val dropBlockForwarder = spec.facade.defaultForwarders.single { it.mask == 2 }
        val dropBothForwarder = spec.facade.defaultForwarders.single { it.mask == 3 }
        listOf(dropBlockForwarder, dropBothForwarder).forAll { forwarder ->
            forwarder.defaultMethodDescriptor shouldEqual
                Descriptor(
                    "(Lkettle/sample/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;",
                )
            forwarder.receiverSource shouldEqual DefaultReceiverSource.LOAD_LEADING_PARAM
        }
        dropBlockForwarder.descriptor shouldEqual
            Descriptor("(Lkettle/sample/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;")
        dropBothForwarder.descriptor shouldEqual Descriptor("(Lkettle/sample/TagConsumer;)Ljava/lang/Object;")
    }

    @Test
    fun `a $default forwarder erases a bounded type parameter on a dropped parameter and the return to its bound`() {
        // a bound reached through a dropped parameter or the return type erases the same way as a bound reached through the receiver.
        val kRef = Scala3TypeRef(null, NES("K"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = NES("relabel"),
            returnType = kRef,
            typeParams = listOf(Scala3TypeParam(NES("K"), upperBound = point)),
            params = listOf(
                Scala3Param(NES("key"), kRef),
                Scala3Param(NES("label"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/KeysKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("label"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("key"), kRef)],
                mask = 1,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Keys$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/KeysKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Keys$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Lkettle/sample/Point;Ljava/lang/String;ILjava/lang/Object;)Lkettle/sample/Point;")
        forwarder.descriptor shouldEqual Descriptor("(Ljava/lang/String;)Lkettle/sample/Point;")
        forwarder.droppedParamDescriptors shouldEqual listOf(Descriptor("Lkettle/sample/Point;"))
        forwarder.receiverSource shouldEqual DefaultReceiverSource.NONE
    }

    @Test
    fun `a $default forwarder keeps an unbounded generic receiver erased to Object`() {
        // an unbounded type parameter genuinely erases to Object under kotlinc, so this stays green across the fix.
        val tRef = Scala3TypeRef(null, NES("T"), isTypeParamRef = true)
        val primary = Scala3DefDef(
            name = NES("tagged"),
            returnType = Scala3TypeRef.STRING,
            typeParams = listOf(Scala3TypeParam(NES("T"))),
            receiverParam = Scala3Param(NES("self"), tRef),
            params = listOf(
                Scala3Param(NES("label"), Scala3TypeRef.STRING),
                Scala3Param(NES("count"), Scala3TypeRef.INT),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/TaggedKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("label"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("count"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tagged$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TaggedKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tagged$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Ljava/lang/Object;Ljava/lang/String;IILjava/lang/Object;)Ljava/lang/String;")
    }

    @Test
    fun `a plain object's own method with a trailing default gets GETSTATIC_INSTANCE receiver source`() {
        val primary = Scala3DefDef(
            name = NES("bar"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(
                    NES("x"),
                    Scala3TypeRef.INT,
                ),
                Scala3Param(NES("y"), Scala3TypeRef.INT),
            ],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Foo"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("y"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Foo"), methods = [primary, overload])
        val unit = Scala3ObjectUnit(pkg, NES("Foo"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.receiverSource shouldEqual DefaultReceiverSource.GETSTATIC_INSTANCE
        forwarder.defaultMethodDescriptor shouldEqual Descriptor("(Lkettle/sample/Foo;IIILjava/lang/Object;)I")
        forwarder.companionOuterInternalName.shouldBeNull()
    }

    @Test
    fun `an ordinary class member method's trailing-default overload gets its own DEFAULT_FORWARD spec targeting the root class directly`() {
        val primary = Scala3DefDef(
            name = NES("resize"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("newW"), Scala3TypeRef.INT),
                Scala3Param(NES("newH"), Scala3TypeRef.INT),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("newW"), Scala3TypeRef.INT)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("newH"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3ClassUnit(pkg, NES("Box"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val defaultSpec = specs.filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        defaultSpec.rootInternalName.toString() shouldEqual "kettle/sample/Box"
        val forwarder = defaultSpec.defaultForwarders.single()
        forwarder.name shouldEqual NES("resize")
        forwarder.descriptor shouldEqual Descriptor("(I)I")
        forwarder.hostInternalName shouldEqual JvmInternalName("kettle/sample/Box")
        forwarder.defaultMethodDescriptor shouldEqual Descriptor("(Lkettle/sample/Box;IIILjava/lang/Object;)I")
        forwarder.receiverSource shouldEqual DefaultReceiverSource.ALOAD_THIS
        forwarder.mask shouldEqual 2
    }

    @Test
    fun `a plain class with no ctor properties still gets a DEFAULT_FORWARD spec when a method has a trailing default -- closes the pre-existing null gap`() {
        val primary = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Widget"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = emptyList(),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
                mask = 1,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Widget"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3ClassUnit(pkg, NES("Widget"), classDef)

        // Pre-existing behaviour (no defaultForward methods): allFor(unit) would be emptyList() here (this
        // is exactly the "plain class with no properties, no companion-worthy shape" null case). The
        // trailing-default overload must NOT be silently unbacked.
        RuntimeBackingSpec.allFor(unit) shouldHaveSize 1
        RuntimeBackingSpec.allFor(unit).single().shouldBeInstanceOf<RuntimeBackingSpec.DefaultForward>()
    }

    private fun facadeDefaultForwarderFor(
        primary: Scala3DefDef,
        overload: Scala3DefDef,
    ): RuntimeBackingSpec.DefaultForwarder {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Mixed$package"),
            isSynthetic = true,
            methods = listOf(primary, overload),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/MixedKt"),
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Mixed$package"), objectDef = objectDef)
        return RuntimeBackingSpec
            .of(unit)
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
            .facade.defaultForwarders
            .single()
    }

    @Test
    fun `a non-trailing drop of a leading parameter keeps the real declaration order when the kept parameter is a FunctionN`() {
        // Same-typed permutations are invisible in a descriptor -- this fixture mixes types on purpose.
        val cache = Scala3TypeRef(pkg, NES("Cache"))
        val primary = Scala3DefDef(
            name = NES("memo"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("cache"), cache),
                Scala3Param(NES("block"), function3),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/MixedKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("block"), function3)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("cache"), cache)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        forwarder.descriptor shouldEqual Descriptor("(Lkotlin/jvm/functions/Function3;)Ljava/lang/String;")
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor(
                "(Lkettle/sample/Cache;Lkotlin/jvm/functions/Function3;ILjava/lang/Object;)Ljava/lang/String;",
            )
        forwarder.droppedParamDescriptors shouldEqual listOf(Descriptor("Lkettle/sample/Cache;"))
        forwarder.mask shouldEqual 1
    }

    @Test
    fun `a non-trailing drop of a leading FunctionN parameter keeps the real declaration order`() {
        val primary = Scala3DefDef(
            name = NES("scaled"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("f"), function1),
                Scala3Param(NES("x"), Scala3TypeRef.INT),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/MixedKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("x"), Scala3TypeRef.INT)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("f"), function1)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Lkotlin/jvm/functions/Function1;IILjava/lang/Object;)I")
        forwarder.droppedParamDescriptors shouldEqual listOf(Descriptor("Lkotlin/jvm/functions/Function1;"))
        forwarder.mask shouldEqual 1
    }

    @Test
    fun `a middle drop on a class member keeps the real declaration order after the receiver`() {
        val primary = Scala3DefDef(
            name = NES("describe"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("count"), Scala3TypeRef.INT),
                Scala3Param(NES("sep"), Scala3TypeRef.STRING),
                Scala3Param(NES("render"), function1),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = listOf(
                Scala3Param(NES("count"), Scala3TypeRef.INT),
                Scala3Param(NES("render"), function1),
            ),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("sep"), Scala3TypeRef.STRING)],
                mask = 2,
            ),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(primary, overload),
        )
        val unit = Scala3ClassUnit(pkg, NES("Box"), classDef)

        val defaultSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        val forwarder = defaultSpec.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor(
                "(Lkettle/sample/Box;ILjava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/String;",
            )
        forwarder.receiverSource shouldEqual DefaultReceiverSource.ALOAD_THIS
        forwarder.mask shouldEqual 2
    }

    @Test
    fun `a trailing mixed-type drop keeps its descriptor unchanged`() {
        val primary = Scala3DefDef(
            name = NES("pad"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("s"), Scala3TypeRef.STRING),
                Scala3Param(NES("width"), Scala3TypeRef.INT),
                Scala3Param(NES("label"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/MixedKt"),
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("s"), Scala3TypeRef.STRING)),
            synthesis = Scala3DefaultForward(
                droppedParams = [
                    Scala3Param(NES("width"), Scala3TypeRef.INT),
                    Scala3Param(NES("label"), Scala3TypeRef.STRING),
                ],
                mask = 6,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        forwarder.defaultMethodDescriptor shouldEqual
            Descriptor("(Ljava/lang/String;ILjava/lang/String;ILjava/lang/Object;)Ljava/lang/String;")
        forwarder.mask shouldEqual 6
    }

    @Test
    fun `render-parse round-trips a defaultforward line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.DefaultForwarder(
            name = NES("resize"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        val withCompanion = plain.copy(
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = JvmInternalName("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            defaultForwarders = listOf(plain, withCompanion),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `render-parse round-trips a defaultforward line carrying LOAD_LEADING_PARAM`() {
        val leadingParam = RuntimeBackingSpec.DefaultForwarder(
            name = NES("atStartOfDayIn"),
            descriptor = Descriptor("(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;)Lkettle/sample/Instant;"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor(
                "(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;ILjava/lang/Object;)Lkettle/sample/Instant;",
            ),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 1,
            droppedParamDescriptors = listOf(Descriptor("Lkettle/sample/TimeZone;")),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/F"),
            moduleInternalName = JvmInternalName("kettle/sample/F"),
            simpleName = NES("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(leadingParam),
            ),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `a sidecar with no leading_param token anywhere still parses every other receiver-source case unchanged`() {
        val none = RuntimeBackingSpec.DefaultForwarder(
            name = NES("top"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(IILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        val aloadThis = RuntimeBackingSpec.DefaultForwarder(
            name = NES("resize"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        val getstaticInstance = RuntimeBackingSpec.DefaultForwarder(
            name = NES("greet"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Origin"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Origin;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        val getstaticCompanion = RuntimeBackingSpec.DefaultForwarder(
            name = NES("make"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Point"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Point;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
            companionOuterInternalName = JvmInternalName("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/F"),
            moduleInternalName = JvmInternalName("kettle/sample/F"),
            simpleName = NES("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(none, aloadThis, getstaticInstance, getstaticCompanion),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldNotContain "leading_param"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    @Test
    fun `render-parse round-trips a copyoverload line, including the empty-list sentinel`() {
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = JvmInternalName("kettle/sample/Point"),
            moduleInternalName = JvmInternalName("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = listOf(
                RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(NES("y"), Descriptor("I")),
            ),
            copyOverloads = listOf(
                RuntimeBackingSpec.CopyOverload(listOf(0)),
                RuntimeBackingSpec.CopyOverload(emptyList()),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "\ncopyoverload 0\n"
        rendered shouldContain "\ncopyoverload -\n"
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    // ---- Operator-alias forwarder runtime backing ----

    @Test
    fun `a plain object's own operator member function gets a MODULE_FACADE operatorAliases entry with GETSTATIC_INSTANCE receiver source`() {
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val plus = Scala3DefDef(
            name = NES("plus"),
            returnType = vec,
            params = [Scala3Param(NES("other"), vec)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Origin"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = NES("+"), synthesis = Scala3OperatorAlias(NES("plus")))
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Origin"), methods = [plus, alias])
        val unit = Scala3ObjectUnit(pkg, NES("Origin"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val opAlias = spec.facade.operatorAliases.single()
        // NameTransformer-encoded, ground-truth measured against real scalac: the consumer's own compiled
        // `a + b` call site emits `INVOKEVIRTUAL Vec.$plus(...)`, never the bare TASTY name `+`.
        opAlias.name shouldEqual NES($$"$plus")
        opAlias.descriptor shouldEqual Descriptor("(Lkettle/sample/Vec;)Lkettle/sample/Vec;")
        opAlias.hostInternalName shouldEqual JvmInternalName("kettle/sample/Origin")
        opAlias.realMethodName shouldEqual NES("plus")
        opAlias.receiverSource shouldEqual DefaultReceiverSource.GETSTATIC_INSTANCE
        opAlias.companionOuterInternalName.shouldBeNull()
    }

    @Test
    fun `an ordinary class member operator function gets its own OPERATOR_ALIAS spec targeting the root class directly`() {
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val plus = Scala3DefDef(
            name = NES("plus"),
            returnType = vec,
            params = [Scala3Param(NES("other"), vec)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Vec"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = NES("+"), synthesis = Scala3OperatorAlias(NES("plus")))
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Vec"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [plus, alias],
        )
        val unit = Scala3ClassUnit(pkg, NES("Vec"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val opSpec = specs.filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        opSpec.shouldHaveRootAndModule("kettle/sample/Vec", null)
        val opAlias = opSpec.operatorAliases.single()
        withClue("NameTransformer-encoded -- see the sibling MODULE_FACADE test's own comment") {
            opAlias.name shouldEqual NES($$"$plus")
        }
        opAlias.descriptor shouldEqual Descriptor("(Lkettle/sample/Vec;)Lkettle/sample/Vec;")
        opAlias.hostInternalName shouldEqual JvmInternalName("kettle/sample/Vec")
        opAlias.realMethodName shouldEqual NES("plus")
        opAlias.receiverSource shouldEqual DefaultReceiverSource.ALOAD_THIS
    }

    @Test
    fun `a companion's own operator member function gets GETSTATIC_COMPANION_FIELD receiver source`() {
        // Point(x, y) with a Kotlin companion declaring `operator fun invoke(x: Int): Point`, merged into
        // this unit's objectDef exactly the way KotlinToScala3Mapper.mapDataClassCompanion does -- mirrors
        // the companion-forwarder test above.
        val invoke = Scala3DefDef(
            name = NES("invoke"),
            returnType = point,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
        )
        val alias = invoke.copy(
            name = NES("apply"),
            synthesis = Scala3OperatorAlias(NES("invoke")),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [invoke, alias],
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        opAlias.name shouldEqual NES("apply")
        opAlias.realMethodName shouldEqual NES("invoke")
        opAlias.hostInternalName shouldEqual JvmInternalName($$"kettle/sample/Point$Companion")
        opAlias.receiverSource shouldEqual DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
        opAlias.companionOuterInternalName shouldEqual JvmInternalName("kettle/sample/Point")
        opAlias.companionFieldName shouldEqual NES("Companion")
    }

    @Test
    fun `a generic get operator is aliased under the bound descriptor kotlinc compiles it to`() {
        val element = Scala3TypeRef(pkg, NES("Element"))
        val eRef = Scala3TypeRef(null, NES("E"), isTypeParamRef = true)
        val key = Scala3TypeRef(pkg, NES("Key"), listOf(eRef))
        val get = Scala3DefDef(
            name = NES("get"),
            returnType = eRef,
            typeParams = listOf(Scala3TypeParam(NES("E"), upperBound = element)),
            params = [Scala3Param(NES("key"), key)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Element"),
            jvmOwnerIsStatic = false,
        )
        val alias = get.copy(name = NES("apply"), synthesis = Scala3OperatorAlias(NES("get")))
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Element"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [get, alias],
        )

        val opSpec = RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Element"), classDef))
            .filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>()
            .single()

        opSpec.operatorAliases.single().descriptor shouldEqual
            Descriptor("(Lkettle/sample/Key;)Lkettle/sample/Element;")
    }

    @Test
    fun `a mixed alphanumeric-plus-symbolic alias name is encoded per character, the alphanumeric prefix left untouched`() {
        // unaryMinus -> "unary_-": only the trailing "-" is symbolic -- NameTransformer.encode's own
        // per-character behaviour, ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest)
        // to compile `-a` down to an INVOKEVIRTUAL of `unary_$minus`, not `unary_-`.
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val unaryMinus = Scala3DefDef(
            name = NES("unaryMinus"),
            returnType = vec,
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Vec"),
            jvmOwnerIsStatic = false,
        )
        val alias = unaryMinus.copy(
            name = NES("unary_-"),
            synthesis = Scala3OperatorAlias(NES("unaryMinus")),
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Vec"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [unaryMinus, alias],
        )
        val unit = Scala3ClassUnit(pkg, NES("Vec"), classDef)

        val opSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        opSpec.operatorAliases.single().name shouldEqual NES($$"unary_$minus")
    }

    @Test
    fun `render-parse round-trips an operatoralias line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.OperatorAlias(
            name = NES($$"$plus"),
            descriptor = Descriptor("(Lkettle/sample/Vec;)Lkettle/sample/Vec;"),
            hostInternalName = JvmInternalName("kettle/sample/Vec"),
            realMethodName = NES("plus"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val withCompanion = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)Lkettle/sample/Point;"),
            hostInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = JvmInternalName("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = JvmInternalName("kettle/sample/Vec"),
            moduleInternalName = null,
            simpleName = NES("Vec"),
            operatorAliases = [plain, withCompanion],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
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
            name = NES("handle"),
            returnType = Scala3TypeRef.STRING,
            params = [
                Scala3Param(
                    NES("n"),
                    Scala3TypeRef.INT,
                ),
                Scala3Param(NES("x"), Scala3TypeRef.INT),
            ],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Box"),
            jvmOwnerIsStatic = false,
        )
        val overload = primary.copy(
            params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
                mask = 2,
            ),
        )
        val boxClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = [
                Scala3ValDef(
                    NES("width"),
                    Scala3TypeRef.INT,
                ),
                Scala3ValDef(NES("height"), Scala3TypeRef.INT),
            ],
            methods = [primary, overload],
        )
        val unit = Scala3ClassUnit(pkg, NES("Box"), boxClassDef)

        // Confirms the fixture actually exercises both specs, independent of writeTo's own file naming.
        val specs = RuntimeBackingSpec.allFor(unit)
        specs shouldHaveSize 2
        specs.shouldExist { it is RuntimeBackingSpec.PlainAccessors }
        specs.shouldExist { it is RuntimeBackingSpec.DefaultForward }

        val written = Scala3TastyEmitter().writeTo(unit, tmp, createRootClassFile = false)

        val accessorsSidecar = tmp.resolve("kettle/sample/Box.plain_accessors.kettle-backing")
        val defaultForwardSidecar = tmp.resolve("kettle/sample/Box.default_forward.kettle-backing")
        accessorsSidecar shouldExistAfterWrite written
        defaultForwardSidecar shouldExistAfterWrite written
        written shouldContain accessorsSidecar
        written shouldContain defaultForwardSidecar

        val accessorsSpec =
            RuntimeBackingSpec
                .parse(Files.readString(accessorsSidecar))
                .shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
        accessorsSpec.accessors shouldEqual
            listOf(
                RuntimeBackingSpec.Accessor(NES("width"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(NES("height"), Descriptor("I")),
            )

        val defaultForwardSpecParsed =
            RuntimeBackingSpec
                .parse(Files.readString(defaultForwardSidecar))
                .shouldBeInstanceOf<RuntimeBackingSpec.DefaultForward>()
        defaultForwardSpecParsed.defaultForwarders.single().name shouldEqual NES("handle")
    }

    // ---- fieldForwarders (a getter-less, @JvmField-hoisted companion val) ----

    @Test
    fun `render-parse round-trips a spec carrying a fieldForwarders entry`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/companion/Signal"),
            moduleInternalName = JvmInternalName($$"kettle/companion/Signal$Companion$"),
            simpleName = NES("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [
                    RuntimeBackingSpec.FieldForwarder(
                        name = NES("READY"),
                        descriptor = Descriptor("()Lkettle/companion/Signal;"),
                        fieldOwnerInternalName = JvmInternalName("kettle/companion/Signal"),
                        fieldName = NES("READY"),
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        RuntimeBackingSpec.parse(rendered) shouldEqual spec
    }

    @Test
    fun `a sidecar with no fieldforwarder line parses to an empty fieldForwarders list -- backward compatibility`() {
        // twoForwarderFacadeSpec predates fieldForwarders entirely -- every earlier sidecar must still parse.
        val rendered = RuntimeBackingSpec.render(twoForwarderFacadeSpec)
        rendered shouldNotContain "fieldforwarder"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.fieldForwarders.shouldBeEmpty()
    }

    @Test
    fun `allFor routes a getter-less, JvmField-hoisted companion val to fieldForwarders on the OUTER class`() {
        val signalRef = Scala3TypeRef(NES("kettle.companion"), NES("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            values = [
                Scala3ValDef(
                    NES("READY"),
                    signalRef,
                    jvmOwnerInternalName = JvmInternalName($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = null,
                    jvmFieldName = NES("READY"),
                ),
            ],
            jvmFacadeInternalName = JvmInternalName($$"kettle/companion/Signal$Companion"),
        )
        val classDef = Scala3ClassDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3ClassAndObjectUnit(NES("kettle.companion"), NES("Signal"), classDef, companionObjectDef)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.fieldForwarders shouldHaveSize 1
        val field = spec.facade.fieldForwarders.single()
        field.name shouldEqual NES("READY")
        field.fieldOwnerInternalName shouldEqual JvmInternalName("kettle/companion/Signal")
        field.fieldName shouldEqual NES("READY")
        spec.facade.forwarders
            .filter { it.name == NES("READY") }
            .shouldBeEmpty()
    }

    @Test
    fun `a getter-less JvmField top-level val carrying a targetName gets its field forwarder under that name`() {
        val facade = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Tops$package"),
            isSynthetic = true,
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TopsKt"),
            values = [
                Scala3ValDef(
                    NES("tag"),
                    Scala3TypeRef.INT,
                    jvmOwnerInternalName = JvmInternalName("kettle/sample/AlphaKt"),
                    jvmGetterName = null,
                    jvmFieldName = NES("tag"),
                    targetName = NES("getTag"),
                ),
            ],
        )
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), objectDef = facade)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val field = spec.facade.fieldForwarders.single()
        field.name shouldEqual NES("getTag")
        field.fieldName shouldEqual NES("tag")
        field.fieldOwnerInternalName shouldEqual JvmInternalName("kettle/sample/AlphaKt")
    }

    @Test
    fun `allFor -- negative control, an ordinary getter-backed companion val stays on the unchanged path`() {
        val signalRef = Scala3TypeRef(NES("kettle.companion"), NES("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            values = [
                Scala3ValDef(
                    NES("PLAIN"),
                    signalRef,
                    jvmOwnerInternalName = JvmInternalName($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = NES("getPLAIN"),
                    jvmFieldName = NES("PLAIN"),
                ),
            ],
            jvmFacadeInternalName = JvmInternalName($$"kettle/companion/Signal$Companion"),
        )
        val classDef = Scala3ClassDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3ClassAndObjectUnit(NES("kettle.companion"), NES("Signal"), classDef, companionObjectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.fieldForwarders.shouldBeEmpty()
        spec.facade.forwarders shouldHaveSize 1
        val forwarder = spec.facade.forwarders.single()
        forwarder.name shouldEqual NES("PLAIN")
        forwarder.hostName shouldEqual NES("getPLAIN")
    }

    // An `@JvmName`-renamed companion factory's forwarders must target the real compiled
    // method name, not the Kotlin source name -- both the ordinary-forwarder path (this def and its
    // alternate-name sibling) and the operator-alias path.

    @Test
    fun `the primary invoke member's forwarder targets its real JvmName host method`() {
        val invoke = Scala3DefDef(
            name = NES("invoke"),
            returnType = point,
            jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = NES("create"),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = listOf(invoke),
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("invoke") }
        forwarder.hostName shouldEqual NES("create")
    }

    @Test
    fun `the NEW alternate-name member's own forwarder ALSO targets the real JvmName host method`() {
        val create = Scala3DefDef(
            name = NES("create"),
            returnType = point,
            jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = NES("create"),
        )
        val companionWithCreate = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [create],
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithCreate)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("create") }
        forwarder.hostName shouldEqual NES("create")
    }

    @Test
    fun `the apply operator alias targets the real JvmName host method, not the Kotlin operator name`() {
        val invoke = Scala3DefDef(
            name = NES("invoke"),
            returnType = point,
            jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = NES("create"),
        )
        val alias = invoke.copy(
            name = NES("apply"),
            synthesis = Scala3OperatorAlias(NES("invoke")),
            jvmMethodName = NES("create"),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [invoke, alias],
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        opAlias.realMethodName shouldEqual NES("create")
    }

    @Test
    fun `NEGATIVE CONTROL, a plain factory with no JvmName divergence keeps its own name as hostName`() {
        val plainFactory = Scala3DefDef(
            name = NES("plainFactory"),
            returnType = point,
            jvmOwnerInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = null,
        )
        val companionWithPlainFactory = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [plainFactory],
            jvmFacadeInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, companionWithPlainFactory)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("plainFactory") }
        forwarder.hostName shouldEqual NES("plainFactory")
    }

    // ---- The Seq-shaped facade descriptor vs. the real array-shaped host descriptor ----

    private fun facadeUnitForAll(methods: List<Scala3DefDef>): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Vararg$package"),
            isSynthetic = true,
            methods = methods,
            jvmFacadeInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        return Scala3ObjectUnit(pkg, NES($$"Vararg$package"), objectDef = objectDef)
    }

    @Test
    fun `a trailing vararg forwarder gets a Seq-shaped facade descriptor and the real array-shaped hostDescriptor`() {
        val echo = Scala3DefDef(
            name = NES("echo"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
            ],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val spec = RuntimeBackingSpec.of(facadeUnitForAll([echo])).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        withClue("the FACADE must declare the Seq shape dotc's own erasure calls with") {
            forwarder.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        }
        forwarder.hostDescriptor shouldEqual Descriptor("([Ljava/lang/String;)I")
        forwarder.varargElementInternalName shouldEqual JvmInternalName("java/lang/String")
        spec.facade.varargCollisionDiagnostics.shouldBeEmpty()
    }

    @Test
    fun `a def with no params, or whose last param is not vararg, keeps hostDescriptor equal to descriptor`() {
        val noParams = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.STRING,
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val nonVararg = Scala3DefDef(
            name = NES("countArray"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING))],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([noParams, nonVararg]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders.forAll { forwarder ->
            forwarder.hostDescriptor shouldEqual forwarder.descriptor
            forwarder.shouldHaveNoVarargElement()
        }
    }

    @Test
    fun `a primitive-element vararg produces a Seq-shaped forwarder carrying the primitive array descriptor`() {
        val primitiveVararg = Scala3DefDef(
            name = NES("sumInts"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(NES("values"), Scala3TypeRef.array(Scala3TypeRef.INT), isVararg = true),
            ],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([primitiveVararg]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        forwarder.hostDescriptor shouldEqual Descriptor("([I)I")
        forwarder.varargElementInternalName shouldEqual JvmInternalName("[I")
    }

    @Test
    fun `two same-named vararg overloads whose Seq-shaped descriptors collide, but whose elements differ, get renamed to distinct JVM names with no diagnostic`() {
        // Mirrors http4k's real routes(vararg RoutingHttpHandler) / routes(vararg Pair) shape -- both
        // Seq-shape to the SAME facade descriptor since only the repeated-parameter position differs.
        // VarargOverloadDisambiguation.targetNames can safely tell them apart (distinct element simple
        // names), so both keep T*-callable Seq descriptors under distinct real JVM names.
        val handlerType = Scala3TypeRef(pkg, NES("RoutingHttpHandler"))
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))
        val routesByHandler = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("handlers"), Scala3TypeRef.array(handlerType), isVararg = true)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val routesByPair = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("pairs"), Scala3TypeRef.array(pairType), isVararg = true)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([routesByHandler, routesByPair]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders
            .map { it.name }
            .toSet() shouldEqual
            setOf(NES($$"routes$vararg$RoutingHttpHandler"), NES($$"routes$vararg$Pair"))
        spec.facade.forwarders.forAll { forwarder ->
            withClue("a disambiguated overload keeps its Seq-shaped facade descriptor") {
                forwarder.descriptor shouldEqual
                    Descriptor("(Lscala/collection/immutable/Seq;)Lkettle/sample/RoutingHttpHandler;")
            }
            forwarder.shouldHaveVarargElement()
        }
        spec.facade.forwarders
            .map { it.hostDescriptor }
            .toSet() shouldEqual
            setOf(
                Descriptor("([Lkettle/sample/RoutingHttpHandler;)Lkettle/sample/RoutingHttpHandler;"),
                Descriptor("([Lkotlin/Pair;)Lkettle/sample/RoutingHttpHandler;"),
            )
        spec.facade.varargCollisionDiagnostics.shouldBeEmpty()
    }

    @Test
    fun `two same-named vararg overloads whose elements share a simple name decline disambiguation and both revert to their array descriptors, with a diagnostic`() {
        // a.Box and b.Box collapse to the same proposed name ("routes$vararg$Box") -- the disambiguation
        // declines rather than emit a genuinely ambiguous pair, leaving the pre-existing revert fallback
        // to fire, exactly as it did for every colliding pair before this plan.
        val handlerType = Scala3TypeRef(pkg, NES("RoutingHttpHandler"))
        val boxA = Scala3TypeRef(NES("a"), NES("Box"))
        val boxB = Scala3TypeRef(NES("b"), NES("Box"))
        val routesByBoxA = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("boxesA"), Scala3TypeRef.array(boxA), isVararg = true)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val routesByBoxB = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("boxesB"), Scala3TypeRef.array(boxB), isVararg = true)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([routesByBoxA, routesByBoxB]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders.forAll { forwarder ->
            withClue("disambiguation declined -- the facade-visible name must stay unchanged") {
                forwarder.name shouldEqual NES("routes")
            }
            withClue("both must revert to their own array descriptor") {
                forwarder.descriptor shouldEqual forwarder.hostDescriptor
            }
            forwarder.shouldHaveNoVarargElement()
        }
        spec.facade.forwarders
            .map { it.hostDescriptor }
            .toSet() shouldEqual
            setOf(
                Descriptor("([La/Box;)Lkettle/sample/RoutingHttpHandler;"),
                Descriptor("([Lb/Box;)Lkettle/sample/RoutingHttpHandler;"),
            )
        val diagnostic = spec.facade.varargCollisionDiagnostics.singleOrNull()
        withClue("varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}") {
            diagnostic.shouldNotBeNull()
        }
        diagnostic.shouldNotBeNull() shouldContain "routes"
        diagnostic shouldContain "could not be given"
    }

    @Test
    fun `an @JvmName-renamed vararg forwarder gets a disambiguated facade name while hostName still targets the real @JvmName host method`() {
        val stringType = Scala3TypeRef.STRING
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))

        fun mergeDef(elementType: Scala3TypeRef) = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(elementType), isVararg = true)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
            jvmMethodName = NES("mergeImpl"),
        )

        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([mergeDef(stringType), mergeDef(pairType)]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders
            .map { it.name }
            .toSet() shouldEqual
            setOf(NES($$"merge$vararg$String"), NES($$"merge$vararg$Pair"))
        spec.facade.forwarders.forAll { forwarder ->
            withClue("disambiguation renames only the facade-visible name, never hostName") {
                forwarder.hostName shouldEqual NES("mergeImpl")
            }
        }
        spec.facade.varargCollisionDiagnostics.shouldBeEmpty()
    }

    @Test
    fun `vararg-collision renaming applies only to ordinary forwarders, never to an operator-alias's own name`() {
        val stringType = Scala3TypeRef.STRING
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))

        fun aliasDef(elementType: Scala3TypeRef) = Scala3DefDef(
            name = NES("+"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("xs"), Scala3TypeRef.array(elementType), isVararg = true)),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
            synthesis = Scala3OperatorAlias(NES("plus")),
        )

        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll(listOf(aliasDef(stringType), aliasDef(pairType))))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.operatorAliases shouldHaveSize 2
        spec.facade.operatorAliases.forAll { alias ->
            withClue("an operator alias's own name is never rewritten by vararg disambiguation") {
                alias.name shouldEqual NES($$"$plus")
            }
        }
    }

    @Test
    fun `render-parse round-trips a vararg forwarder's hostDescriptor and varargElementInternalName`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Vararg"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Vararg$package$"),
            simpleName = NES("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = NES("echo"),
                        descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
                        hostInternalName = JvmInternalName("kettle/sample/VarargKt"),
                        hostIsStatic = true,
                        hostDescriptor = Descriptor("([Ljava/lang/String;)I"),
                        varargElementInternalName = JvmInternalName("java/lang/String"),
                    ),
                ),
                defaultForwarders = emptyList(),
                varargCollisionDiagnostics = listOf("kettle: Vararg.routes has 2 overloads ..."),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "vararg ([Ljava/lang/String;)I java/lang/String"
        rendered shouldContain "collision kettle: Vararg.routes"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed shouldEqual spec
        val parsedForwarder = parsed.facade.forwarders.single()
        parsedForwarder.hostDescriptor shouldEqual Descriptor("([Ljava/lang/String;)I")
        parsedForwarder.varargElementInternalName shouldEqual JvmInternalName("java/lang/String")
    }

    // A forwarder whose hostDescriptor diverges from its facade descriptor ONLY on a Nothing/Void erasure
    // split (no vararg, no suspend direct-bridge) has no "vararg"/"directbridge" suffix to carry its
    // hostDescriptor through -- parse must still recover it, not silently fall back to the facade shape.
    @Test
    fun `render-parse round-trips a Nothing-Void-only forwarder's hostDescriptor with no vararg or directbridge suffix`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/nothing/NothingShapes$package"),
            moduleInternalName = JvmInternalName($$"kettle/nothing/NothingShapes$package$"),
            simpleName = NES($$"NothingShapes$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = NES("boom"),
                        descriptor = Descriptor("(Ljava/lang/String;)Lscala/runtime/Nothing$;"),
                        hostInternalName = JvmInternalName("kettle/nothing/NothingShapesKt"),
                        hostIsStatic = true,
                        hostDescriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/Void;"),
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "hostdesc (Ljava/lang/String;)Ljava/lang/Void;"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed shouldEqual spec
        parsed.facade.forwarders
            .single()
            .hostDescriptor shouldEqual Descriptor("(Ljava/lang/String;)Ljava/lang/Void;")
    }

    @Test
    fun `parse still accepts a pre-existing 8-part mangled forwarder line unchanged, with no vararg fields`() {
        val line =
            "forwarder scale scale-abc123 (D)D kettle/sample/Money static companion " +
                "kettle/sample/Money Companion mangled"
        val text = listOf(
            "kettle-backing 1",
            "kind facade",
            "root kettle/sample/Money",
            "module kettle/sample/Money$",
            "simple Money",
            line,
        ).joinToString("\n", postfix = "\n")
        val parsed = RuntimeBackingSpec.parse(text).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = parsed.facade.forwarders.single()
        forwarder.name shouldEqual NES("scale")
        forwarder.hostName shouldEqual NES("scale-abc123")
        forwarder.descriptor shouldEqual Descriptor("(D)D")
        forwarder.hostDescriptor shouldEqual Descriptor("(D)D")
        forwarder.shouldHaveNoVarargElement()
        forwarder.hostNameResolution shouldEqual RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
        forwarder.companionOuterInternalName shouldEqual JvmInternalName("kettle/sample/Money")
        forwarder.companionFieldName shouldEqual NES("Companion")
    }

    @Test
    fun `a suspend class member taking a value class gets an erasure forwarder with the Continuation descriptor`() {
        val lookup = Scala3DefDef(
            name = NES("lookup"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(NES("id"), Scala3TypeRef.STRING)],
            jvmMethodName = NES("lookup-abc123"),
            valueClassMangledHost = true,
            suspendClause = SuspendClause(
                Scala3Param(NES($$"$completion"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
            ),
        )
        val classDef = Scala3ClassDef(pkg, NES("Directory"), classParent = Scala3TypeRef.OBJECT, methods = [lookup])
        val unit = Scala3ClassUnit(pkg, NES("Directory"), classDef)

        val spec = RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()

        val forwarder = spec.valueClassErasureForwarders.single()
        forwarder.name shouldEqual NES("lookup")
        forwarder.descriptor shouldEqual
            Descriptor("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
    }
}
