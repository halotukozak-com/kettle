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
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3EnumRoot
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.SuspendClause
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
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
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

    private val caseUnit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, caseObjectDef)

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

    private val enumUnit = Scala3SourceUnit(pkg, NES("Color"), enumClassDef, enumObjectDef)

    private val plainClassDef =
        Scala3ClassDef(packageName = pkg, simpleName = NES("Widget"), classParent = Scala3TypeRef.OBJECT)
    private val plainObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Widget"))
    private val plainClassUnit = Scala3SourceUnit(pkg, NES("Widget"), plainClassDef, plainObjectDef)

    private val plainObjectOnlyUnit = Scala3SourceUnit(
        pkg,
        NES("Solo"),
        objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Solo")),
    )

    private val facadeUnit = Scala3SourceUnit(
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
        rootInternalName = NES("kettle/sample/Solo"),
        moduleInternalName = NES("kettle/sample/Solo$"),
        simpleName = NES("Solo"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = NES("greet"),
                    descriptor = NES("(Ljava/lang/String;)Ljava/lang/String;"),
                    hostInternalName = NES("kettle/sample/TopsKt"),
                    hostIsStatic = true,
                ),
                RuntimeBackingSpec.Forwarder(
                    name = NES("hi"),
                    descriptor = NES("()Ljava/lang/String;"),
                    hostInternalName = NES("kettle/sample/Solo"),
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
        spec.accessors shouldBe
            listOf(
                RuntimeBackingSpec.Accessor(NES("x"), NES("I")),
                RuntimeBackingSpec.Accessor(NES("y"), NES("I")),
            )
    }

    @Test
    fun `of returns an ENUM spec listing entries in ordinal order`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldBeInstanceOf<RuntimeBackingSpec.EnumClass>()
        spec.shouldHaveNames("kettle/sample/Color", "kettle/sample/Color$", "Color")
        spec.entryNames shouldBe listOf(NES("RED"), NES("GREEN"), NES("BLUE"))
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
        RuntimeBackingSpec.render(spec) shouldBe expectedCaseText
    }

    @Test
    fun `render produces the exact enum sidecar text`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldNotBeNull()
        RuntimeBackingSpec.render(spec) shouldBe expectedEnumText
    }

    @Test
    fun `parse of a rendered case-class spec round-trips`() {
        val spec = RuntimeBackingSpec.of(caseUnit).shouldNotBeNull()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldBe spec
    }

    @Test
    fun `parse of a rendered enum spec round-trips`() {
        val spec = RuntimeBackingSpec.of(enumUnit).shouldNotBeNull()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldBe spec
    }

    @Test
    fun `render produces one forwarder line per member, static and instance both readable, and parse round-trips it`() {
        val rendered = RuntimeBackingSpec.render(twoForwarderFacadeSpec)
        rendered shouldBe
            listOf(
                "kettle-backing 1",
                "kind facade",
                "root kettle/sample/Solo",
                "module kettle/sample/Solo$",
                "simple Solo",
                "forwarder greet greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/TopsKt static",
                "forwarder hi hi ()Ljava/lang/String; kettle/sample/Solo instance",
            ).joinToString("\n", postfix = "\n")
        RuntimeBackingSpec.parse(rendered) shouldBe twoForwarderFacadeSpec
    }

    @Test
    fun `render uses the forwarder's hostName, not its name, when the two differ -- FIDELITY-10`() {
        // A property-derived forwarder (defaultOrigin -> getDefaultOrigin): the module's own forwarding
        // method must still be named `defaultOrigin` (the Scala-visible identity), but the sidecar's
        // forwarder line must carry BOTH names so the real host lookup targets `getDefaultOrigin`.
        val propertyForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES($$"kettle/sample/Tops$package"),
            moduleInternalName = NES($$"kettle/sample/Tops$package$"),
            simpleName = NES($$"Tops$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("defaultOrigin"),
                        descriptor = NES("()Lkettle/sample/Point;"),
                        hostInternalName = NES("kettle/sample/TopsKt"),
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
        RuntimeBackingSpec.parse(rendered) shouldBe propertyForwarderSpec
    }

    @Test
    fun `render carries the optional mangled token, and parse round-trips it -- VALCLASS-01`() {
        val mangledForwarderSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES($$"kettle/sample/Meters$package"),
            moduleInternalName = NES($$"kettle/sample/Meters$package$"),
            simpleName = NES("Meters"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("stretch"),
                        descriptor = NES("(D)D"),
                        hostInternalName = NES("kettle/sample/MetersKt"),
                        hostIsStatic = true,
                        hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val rendered = RuntimeBackingSpec.render(mangledForwarderSpec)
        rendered shouldContain "forwarder stretch stretch (D)D kettle/sample/MetersKt static mangled"
        RuntimeBackingSpec.parse(rendered) shouldBe mangledForwarderSpec
        // A pre-17-02 line with no trailing token still parses as EXACT.
        val legacy =
            RuntimeBackingSpec
                .parse(rendered.replace(" static mangled", " static"))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        legacy.facade.forwarders
            .single()
            .hostNameResolution shouldBe RuntimeBackingSpec.HostNameResolution.EXACT
    }

    @Test
    fun `render carries the optional companion suffix, and parse round-trips it -- FIDELITY-09`() {
        val companionForwarderSpec = RuntimeBackingSpec.CaseClass(
            rootInternalName = NES("kettle/sample/Point"),
            moduleInternalName = NES("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = [RuntimeBackingSpec.Accessor(NES("x"), NES("I"))],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("origin"),
                        descriptor = NES("()Lkettle/sample/Point;"),
                        hostInternalName = NES($$"kettle/sample/Point$Companion"),
                        hostIsStatic = false,
                        companionOuterInternalName = NES("kettle/sample/Point"),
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
        RuntimeBackingSpec.parse(rendered) shouldBe companionForwarderSpec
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
            jvmOwnerInternalName = NES("kettle/sample/CfgFactoryKt"),
            jvmOwnerIsStatic = true,
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced])
        val unit = Scala3SourceUnit(pkg, NES("Cfg"), classDef, objectDef)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()

        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldBe NES("apply")
        defaultForwarder.hostName shouldBe NES("Cfg")
        defaultForwarder.hostInternalName shouldBe NES("kettle/sample/CfgFactoryKt")
        defaultForwarder.receiverSource shouldBe DefaultReceiverSource.NONE
        defaultForwarder.defaultMethodDescriptor shouldBe
            NES("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;")

        // Pins the already-working full-arity path as the reference this new field must match.
        val fullArityForwarder = spec.facade.forwarders.single { it.name == NES("apply") }
        fullArityForwarder.hostName shouldBe NES("Cfg")
        fullArityForwarder.hostIsStatic.shouldBeTrue()
    }

    @Test
    fun `a default forwarder whose host name equals its name renders byte-identically to before`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES($$"kettle/sample/Greet$package"),
            moduleInternalName = NES($$"kettle/sample/Greet$package$"),
            simpleName = NES("Greet"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("greet"),
                        descriptor = NES("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = NES("kettle/sample/GreetKt"),
                        defaultMethodDescriptor = NES(
                            "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;",
                        ),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = [NES("Ljava/lang/String;")],
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        val line = rendered.lines().single { it.startsWith("defaultforward ") }
        line shouldBe
            "defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
            "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;"
        RuntimeBackingSpec.parse(rendered) shouldBe spec
    }

    @Test
    fun `a diverging default-forwarder host name survives render and parse`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES($$"kettle/sample/Cfg$package"),
            moduleInternalName = NES($$"kettle/sample/Cfg$package$"),
            simpleName = NES("Cfg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("apply"),
                        hostName = NES("Cfg"),
                        descriptor = NES("(I)Lkettle/sample/Cfg;"),
                        hostInternalName = NES("kettle/sample/CfgFactoryKt"),
                        defaultMethodDescriptor = NES(
                            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
                        ),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 1,
                        droppedParamDescriptors = [NES("Lkettle/sample/Cfg;")],
                    ),
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("apply"),
                        hostName = NES("make"),
                        descriptor = NES("()Lkettle/sample/Widget;"),
                        hostInternalName = NES($$"kettle/sample/Widget$Companion"),
                        defaultMethodDescriptor = NES(
                            $$"(Lkettle/sample/Widget$Companion;ILjava/lang/Object;)Lkettle/sample/Widget;",
                        ),
                        receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
                        mask = 1,
                        droppedParamDescriptors = [NES("I")],
                        companionOuterInternalName = NES("kettle/sample/Widget"),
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
        RuntimeBackingSpec.parse(rendered) shouldBe spec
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
        forwarder.name shouldBe NES("greet")
        forwarder.hostName shouldBe NES("greet")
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
            jvmOwnerInternalName = NES("kettle/sample/CfgFactoryKt"),
            jvmOwnerIsStatic = true,
            valueClassMangledHost = true,
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val objectDef = Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced])
        val unit = Scala3SourceUnit(pkg, NES("Cfg"), classDef, objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldBe NES("apply")
        defaultForwarder.hostName shouldBe NES("apply")
    }

    @Test
    fun `a re-homed value-class-mangled factory forwards to its Kotlin source name prefix`() {
        val cfg = Scala3TypeRef(pkg, NES("Cfg"))
        val full = Scala3DefDef(
            name = NES("apply"),
            returnType = cfg,
            params = [Scala3Param(NES("from"), cfg), Scala3Param(NES("width"), Scala3TypeRef.INT)],
            jvmMethodName = NES("Cfg"),
            jvmOwnerInternalName = NES("kettle/sample/CfgFactoryKt"),
            jvmOwnerIsStatic = true,
            valueClassMangledHost = true,
            hostSourceName = NES("Cfg"),
        )
        val reduced = full.copy(
            params = [Scala3Param(NES("width"), Scala3TypeRef.INT)],
            synthesis = Scala3DefaultForward(droppedParams = [Scala3Param(NES("from"), cfg)], mask = 1),
        )
        val classDef = Scala3ClassDef(pkg, NES("Cfg"), classParent = Scala3TypeRef.OBJECT, isAbstract = true)
        val unit =
            Scala3SourceUnit(pkg, NES("Cfg"), classDef, Scala3ObjectDef(pkg, NES("Cfg"), methods = [full, reduced]))

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.defaultForwarders
            .single()
            .hostName shouldBe NES("Cfg")
        spec.facade.forwarders
            .single { it.name == NES("apply") }
            .hostName shouldBe NES("Cfg")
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
            jvmFacadeInternalName = NES("kettle/sample/TopsKt"),
            methods = listOf(reduced),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), objectDef = facade)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val defaultForwarder = spec.facade.defaultForwarders.single()
        defaultForwarder.name shouldBe NES("greet")
        defaultForwarder.hostName shouldBe NES("hello")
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
            descriptor = NES("(Ljava/lang/String;)Lscala/runtime/Nothing$;"),
            hostInternalName = NES("p/BoomKt"),
            hostIsStatic = true,
            hostDescriptor = NES("(Ljava/lang/String;)Ljava/lang/Void;"),
        )
        forwarder.hostDescriptor shouldBe NES("(Ljava/lang/String;)Ljava/lang/Void;")
    }

    @Test
    fun `a Forwarder with an unexplained facade and host divergence is still rejected`() {
        shouldThrow<IllegalArgumentException> {
            RuntimeBackingSpec.Forwarder(
                name = NES("bad"),
                descriptor = NES("(I)V"),
                hostInternalName = NES("p/BadKt"),
                hostIsStatic = true,
                hostDescriptor = NES("(J)V"),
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
        Files.readString(sidecarPath) shouldBe expectedCaseText
    }

    @Test
    fun `writeTo an enum unit writes a kettle-backing sidecar and returns its path`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(enumUnit, tmp, createRootClassFile = false)

        val sidecarPath = tmp.resolve("kettle/sample/Color.enum.kettle-backing")
        sidecarPath.shouldExist()
        written shouldContain sidecarPath
        Files.readString(sidecarPath) shouldBe expectedEnumText
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
    private val eitherUnit = Scala3SourceUnit(pkg, NES("Either"), eitherClassDef, eitherObjectDef)

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `allFor returns one CASE spec per nested case class, dollar-joined JVM names, plus the outer companion's own MODULE_FACADE spec`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)

        // eitherClassDef is neither case nor enum, so it contributes no ownSpec of its own -- but it DOES
        // have a companion (eitherObjectDef), so `allFor` now also builds that companion's own
        // MODULE_FACADE spec (companion-facade gap closed 2026-08-29), listed BEFORE the nested one.
        specs shouldHaveSize 2
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Either$Left", $$"kettle/sample/Either$Left$", "Left")
        nestedSpec.accessors shouldBe listOf(RuntimeBackingSpec.Accessor(NES("value"), NES("I")))

        val companionSpec = specs.filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        companionSpec.rootInternalName.toString() shouldBe "kettle/sample/Either"
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `of now returns the unit's OWN companion facade spec, never a nested one -- companion-facade gap closed 2026-08-29`() {
        // Before the companion-facade fix, eitherUnit's own classDef (neither case nor enum, no properties)
        // contributed no spec at all, so of() (allFor().firstOrNull()) fell through to the FIRST NESTED
        // spec instead. Now `allFor` lists the unit's OWN companion facade spec first, so of() returns
        // THAT -- matching its own documented contract ("for unit's OWN root/companion pair only -- never
        // a nested one"), a genuine improvement, not a regression to explain away.
        val spec = RuntimeBackingSpec.of(eitherUnit).shouldNotBeNull()
        spec.simpleName.toString() shouldBe "Either"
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
    private val outerUnit = Scala3SourceUnit(pkg, NES("Outer"), outerClassDef, outerObjectDefWithPlainInner)

    @Test
    fun `allFor gives a nested plain class a PLAIN_ACCESSORS spec, dollar-joined JVM name`() {
        val specs = RuntimeBackingSpec.allFor(outerUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.PlainAccessors>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Outer$Inner", null, "Inner")
        nestedSpec.accessors shouldBe
            listOf(
                RuntimeBackingSpec.Accessor(NES("count"), NES("I")),
                RuntimeBackingSpec.Accessor(
                    NES("label"),
                    NES("Ljava/lang/String;"),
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
        val unit = Scala3SourceUnit(pkg, NES("Outer"), outerClassDef, objectDef)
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
        val unit = Scala3SourceUnit(pkg, NES("Outer"), outerClassDef, objectDef)
        RuntimeBackingSpec.allFor(unit).filter { it is RuntimeBackingSpec.PlainAccessors }.shouldBeEmpty()
    }

    @Test
    fun `the pre-existing nested case class still gets the same CASE spec after generalizing to plain classes`() {
        val specs = RuntimeBackingSpec.allFor(eitherUnit)
        val nestedSpec = specs.filterIsInstance<RuntimeBackingSpec.CaseClass>().single()
        nestedSpec.shouldHaveNames($$"kettle/sample/Either$Left", $$"kettle/sample/Either$Left$", "Left")
        nestedSpec.accessors shouldBe listOf(RuntimeBackingSpec.Accessor(NES("value"), NES("I")))
    }

    // ---- forwarders/accessors this project's own example project surfaced as missing ----

    @Test
    fun `FIDELITY-10 -- a facade's val property gets a forwarder whose hostName is the getter convention name`() {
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
                    jvmOwnerInternalName = NES("kettle/sample/TopsKt"),
                    jvmOwnerIsStatic = true,
                ),
            ),
            jvmFacadeInternalName = NES("kettle/sample/TopsKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 1
        val forwarder = spec.facade.forwarders.single()
        forwarder.name shouldBe NES("defaultOrigin")
        forwarder.hostName shouldBe NES("getDefaultOrigin")
        forwarder.descriptor shouldBe NES("()Lkettle/sample/Point;")
        forwarder.hostInternalName shouldBe NES("kettle/sample/TopsKt")
        forwarder.hostIsStatic.shouldBeTrue()
    }

    @Test
    fun `FIDELITY-09 -- a data class's own companion method beyond apply-unapply gets a CASE_CLASS forwarder`() {
        // Point(x, y) with a Kotlin companion declaring `fun origin(): Point`, merged into this unit's
        // objectDef exactly the way KotlinToScala3Mapper.mapDataClassCompanion does.
        val companionWithOrigin = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = listOf(
                halotukozak.kettle.model.scala3.Scala3DefDef(
                    name = NES("origin"),
                    returnType = point,
                    jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
                    jvmOwnerIsStatic = false,
                ),
            ),
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithOrigin)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        spec.accessors shouldBe
            listOf(
                RuntimeBackingSpec.Accessor(NES("x"), NES("I")),
                RuntimeBackingSpec.Accessor(NES("y"), NES("I")),
            )
        spec.facade?.forwarders.orEmpty() shouldHaveSize 1
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single()
        forwarder.name shouldBe NES("origin")
        withClue("a Kotlin fun's host name equals its own name, unlike a val's") {
            forwarder.hostName shouldBe NES("origin")
        }
        forwarder.hostInternalName shouldBe NES($$"kettle/sample/Point$Companion")
        withClue("a companion method is reached through an instance, not statically") {
            forwarder.hostIsStatic.shouldBeFalse()
        }
        // A companion's singleton is NOT an INSTANCE field on itself -- it's a named static field
        // ("Companion", Kotlin's own measured convention) on the OUTER class.
        forwarder.companionOuterInternalName shouldBe NES("kettle/sample/Point")
        forwarder.companionFieldName shouldBe NES("Companion")
    }

    @Test
    fun `FIDELITY-09 -- a data class with a companion declaring nothing beyond apply-unapply gets no forwarders`() {
        // caseUnit's own companion (caseObjectDef) declares no extra methods -- regression guard that the
        // forwarders field stays genuinely empty, not silently populated from nothing.
        val spec = RuntimeBackingSpec.of(caseUnit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        spec.facade
            ?.forwarders
            .orEmpty()
            .shouldBeEmpty()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `FIDELITY-11 -- a plain class's own constructor property gets a PLAIN_ACCESSORS spec with no companion needed`() {
        // class Box<out T>(val value: T) -- no Kotlin companion object at all, exactly KotlinToScala3Mapper's
        // own shape for a plain class with no source companion (objectDef stays null).
        val boxClassDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = listOf(Scala3ValDef(NES("value"), Scala3TypeRef.INT)),
        )
        val unit = Scala3SourceUnit(pkg, NES("Box"), boxClassDef, objectDef = null)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
        spec.rootInternalName.toString() shouldBe "kettle/sample/Box"
        spec.accessors shouldBe listOf(RuntimeBackingSpec.Accessor(NES("value"), NES("I")))
    }

    @Test
    fun `FIDELITY-11 -- a plain class with no properties at all still returns null, not a PLAIN_ACCESSORS spec`() {
        val emptyPlainClassDef =
            Scala3ClassDef(packageName = pkg, simpleName = NES("Empty"), classParent = Scala3TypeRef.OBJECT)
        val unit = Scala3SourceUnit(pkg, NES("Empty"), emptyPlainClassDef, objectDef = null)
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
        val unit = Scala3SourceUnit(pkg, NES("AbstractList"), abstractListClassDef, objectDef = null)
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
        val unit = Scala3SourceUnit(pkg, NES("Mixed"), classDef, objectDef = null)
        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
        spec.accessors shouldBe listOf(RuntimeBackingSpec.Accessor(NES("value"), NES("I")))
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
        val unit = Scala3SourceUnit(pkg, NES("Continuation"), continuationLike, objectDef = null)
        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.DirectBoxBridgeRoot>()
        spec.directBoxBridges shouldHaveSize 1
        val bridge = spec.directBoxBridges.single()
        bridge.name shouldBe NES("context")
        bridge.hostName shouldBe NES("getContext")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
        val unit = Scala3SourceUnit(pkg, NES("AbstractList"), abstractListLike, objectDef = null)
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
        val unit = Scala3SourceUnit(pkg, NES("AbstractBody"), abstractBodyLike, objectDef = null)
        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.DirectBoxBridgeRoot>()
        val bridge = spec.directBoxBridges.single()
        (bridge.name to bridge.hostName) shouldBe (NES("kindLike") to NES("getKindLike"))
        bridge.descriptor shouldBe NES("()Ljava/lang/String;")
        bridge.hostDescriptor shouldBe bridge.descriptor
    }

    @Test
    fun `PLAIN_ACCESSORS spec render-parse round-trips`() {
        val spec = RuntimeBackingSpec.PlainAccessors(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            accessors = [RuntimeBackingSpec.Accessor(NES("value"), NES("I"))],
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "kind plain"
        rendered shouldContain "accessor value I"
        RuntimeBackingSpec.parse(rendered) shouldBe spec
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
            jvmFacadeInternalName = NES("kettle/sample/CtxKt"),
        )
        return Scala3SourceUnit(pkg, NES($$"Ctx$package"), objectDef = objectDef)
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
        forwarder.name shouldBe NES("greet")
        forwarder.descriptor shouldBe NES("(Lkettle/sample/Logger;Ljava/lang/String;)Ljava/lang/String;")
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
        forwarder.descriptor shouldBe
            NES("(Lkettle/sample/Logger;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")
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
        forwarder.descriptor shouldBe
            NES("(Lkettle/sample/Logger;Lkettle/sample/Box;Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `a method with NO context parameters produces exactly the pre-CTXREC-01 descriptor -- regression`() {
        val method = Scala3DefDef(
            name = NES("greetPlain"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
        )
        val spec = RuntimeBackingSpec.of(facadeUnitFor(method)).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldBe NES("(Ljava/lang/String;)Ljava/lang/String;")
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
            jvmOwnerInternalName = NES("kettle/sample/TopsKt"),
            jvmOwnerIsStatic = true,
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
            jvmFacadeInternalName = NES("kettle/sample/TopsKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.name shouldBe NES("greet")
        forwarder.descriptor shouldBe NES("(Ljava/lang/String;)Ljava/lang/String;")
        forwarder.hostInternalName shouldBe NES("kettle/sample/TopsKt")
        forwarder.defaultMethodDescriptor shouldBe
            NES("(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;")
        forwarder.receiverSource shouldBe DefaultReceiverSource.NONE
        forwarder.mask shouldBe 2
        forwarder.droppedParamDescriptors shouldBe listOf(NES("Ljava/lang/String;"))
    }

    private fun suspendDefaultFacadeSpec(): RuntimeBackingSpec.ModuleFacade {
        val primary = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(
                Scala3Param(NES("name"), Scala3TypeRef.STRING),
                Scala3Param(NES("greeting"), Scala3TypeRef.STRING),
            ),
            jvmOwnerInternalName = NES("kettle/sample/TopsKt"),
            jvmOwnerIsStatic = true,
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
            jvmFacadeInternalName = NES("kettle/sample/TopsKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), objectDef = objectDef)
        return RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a suspend function's trailing-default overload forwards to a default method that takes the Continuation before the mask`() {
        val spec = suspendDefaultFacadeSpec()

        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.isSuspend.shouldBeTrue()
        forwarder.descriptor shouldBe NES("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.defaultMethodDescriptor shouldBe NES(
            "(Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;",
        )
        forwarder.mask shouldBe 2
        forwarder.droppedParamDescriptors shouldBe listOf(NES("Ljava/lang/String;"))
    }

    @Test
    fun `a synthesized suspend default overload is not also backed as an ordinary suspend forwarder`() {
        val spec = suspendDefaultFacadeSpec()

        spec.facade.suspendForwarders
            .single()
            .descriptor shouldBe
            NES("(Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
    }

    @Test
    fun `a suspend default forwarder survives render and parse`() {
        val spec = suspendDefaultFacadeSpec()

        val rendered = RuntimeBackingSpec.render(spec)
        rendered.lines().single { it.startsWith("defaultforward ") } shouldEndWith " suspend"
        RuntimeBackingSpec.parse(rendered) shouldBe spec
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
            jvmOwnerInternalName = NES("kettle/sample/TagsKt"),
            jvmOwnerIsStatic = true,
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
            jvmFacadeInternalName = NES("kettle/sample/TagsKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tags$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.defaultForwarders shouldHaveSize 2
        val dropBlockForwarder = spec.facade.defaultForwarders.single { it.mask == 2 }
        val dropBothForwarder = spec.facade.defaultForwarders.single { it.mask == 3 }
        listOf(dropBlockForwarder, dropBothForwarder).forAll { forwarder ->
            forwarder.defaultMethodDescriptor shouldBe
                NES(
                    "(Lkettle/sample/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;",
                )
            forwarder.receiverSource shouldBe DefaultReceiverSource.LOAD_LEADING_PARAM
        }
        dropBlockForwarder.descriptor shouldBe NES("(Lkettle/sample/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;")
        dropBothForwarder.descriptor shouldBe NES("(Lkettle/sample/TagConsumer;)Ljava/lang/Object;")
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
            jvmOwnerInternalName = NES("kettle/sample/KeysKt"),
            jvmOwnerIsStatic = true,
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
            jvmFacadeInternalName = NES("kettle/sample/KeysKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Keys$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldBe
            NES("(Lkettle/sample/Point;Ljava/lang/String;ILjava/lang/Object;)Lkettle/sample/Point;")
        forwarder.descriptor shouldBe NES("(Ljava/lang/String;)Lkettle/sample/Point;")
        forwarder.droppedParamDescriptors shouldBe listOf(NES("Lkettle/sample/Point;"))
        forwarder.receiverSource shouldBe DefaultReceiverSource.NONE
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
            jvmOwnerInternalName = NES("kettle/sample/TaggedKt"),
            jvmOwnerIsStatic = true,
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
            jvmFacadeInternalName = NES("kettle/sample/TaggedKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tagged$package"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldBe
            NES("(Ljava/lang/Object;Ljava/lang/String;IILjava/lang/Object;)Ljava/lang/String;")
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
            jvmOwnerInternalName = NES("kettle/sample/Foo"),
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
        val unit = Scala3SourceUnit(pkg, NES("Foo"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.defaultForwarders.single()
        forwarder.receiverSource shouldBe DefaultReceiverSource.GETSTATIC_INSTANCE
        forwarder.defaultMethodDescriptor shouldBe NES("(Lkettle/sample/Foo;IIILjava/lang/Object;)I")
        forwarder.companionOuterInternalName.shouldBeNull()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `an ordinary class member method's trailing-default overload gets its own DEFAULT_FORWARD spec targeting the root class directly`() {
        val primary = Scala3DefDef(
            name = NES("resize"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("newW"), Scala3TypeRef.INT),
                Scala3Param(NES("newH"), Scala3TypeRef.INT),
            ),
            jvmOwnerInternalName = NES("kettle/sample/Box"),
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
        val unit = Scala3SourceUnit(pkg, NES("Box"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val defaultSpec = specs.filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        defaultSpec.rootInternalName.toString() shouldBe "kettle/sample/Box"
        val forwarder = defaultSpec.defaultForwarders.single()
        forwarder.name shouldBe NES("resize")
        forwarder.descriptor shouldBe NES("(I)I")
        forwarder.hostInternalName shouldBe NES("kettle/sample/Box")
        forwarder.defaultMethodDescriptor shouldBe NES("(Lkettle/sample/Box;IIILjava/lang/Object;)I")
        forwarder.receiverSource shouldBe DefaultReceiverSource.ALOAD_THIS
        forwarder.mask shouldBe 2
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a plain class with no ctor properties still gets a DEFAULT_FORWARD spec when a method has a trailing default -- closes the pre-existing null gap`() {
        val primary = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
            jvmOwnerInternalName = NES("kettle/sample/Widget"),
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
        val unit = Scala3SourceUnit(pkg, NES("Widget"), classDef)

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
            jvmFacadeInternalName = NES("kettle/sample/MixedKt"),
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Mixed$package"), objectDef = objectDef)
        return RuntimeBackingSpec
            .of(unit)
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
            .facade.defaultForwarders
            .single()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
            jvmOwnerInternalName = NES("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("block"), function3)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("cache"), cache)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        forwarder.descriptor shouldBe NES("(Lkotlin/jvm/functions/Function3;)Ljava/lang/String;")
        forwarder.defaultMethodDescriptor shouldBe
            NES(
                "(Lkettle/sample/Cache;Lkotlin/jvm/functions/Function3;ILjava/lang/Object;)Ljava/lang/String;",
            )
        forwarder.droppedParamDescriptors shouldBe listOf(NES("Lkettle/sample/Cache;"))
        forwarder.mask shouldBe 1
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
            jvmOwnerInternalName = NES("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
        )
        val overload = primary.copy(
            params = listOf(Scala3Param(NES("x"), Scala3TypeRef.INT)),
            synthesis = Scala3DefaultForward(
                droppedParams = [Scala3Param(NES("f"), function1)],
                mask = 1,
            ),
        )
        val forwarder = facadeDefaultForwarderFor(primary, overload)
        forwarder.defaultMethodDescriptor shouldBe NES("(Lkotlin/jvm/functions/Function1;IILjava/lang/Object;)I")
        forwarder.droppedParamDescriptors shouldBe listOf(NES("Lkotlin/jvm/functions/Function1;"))
        forwarder.mask shouldBe 1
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
            jvmOwnerInternalName = NES("kettle/sample/Box"),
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
        val unit = Scala3SourceUnit(pkg, NES("Box"), classDef)

        val defaultSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.DefaultForward>().single()
        val forwarder = defaultSpec.defaultForwarders.single()
        forwarder.defaultMethodDescriptor shouldBe
            NES(
                "(Lkettle/sample/Box;ILjava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/String;",
            )
        forwarder.receiverSource shouldBe DefaultReceiverSource.ALOAD_THIS
        forwarder.mask shouldBe 2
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
            jvmOwnerInternalName = NES("kettle/sample/MixedKt"),
            jvmOwnerIsStatic = true,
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
        forwarder.defaultMethodDescriptor shouldBe
            NES("(Ljava/lang/String;ILjava/lang/String;ILjava/lang/Object;)Ljava/lang/String;")
        forwarder.mask shouldBe 6
    }

    @Test
    fun `render-parse round-trips a defaultforward line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.DefaultForwarder(
            name = NES("resize"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            defaultMethodDescriptor = NES("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf(NES("I")),
        )
        val withCompanion = plain.copy(
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = NES("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            defaultForwarders = listOf(plain, withCompanion),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldBe spec
    }

    @Test
    fun `render-parse round-trips a defaultforward line carrying LOAD_LEADING_PARAM -- DEFAULTBRIDGE-01`() {
        val leadingParam = RuntimeBackingSpec.DefaultForwarder(
            name = NES("atStartOfDayIn"),
            descriptor = NES("(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;)Lkettle/sample/Instant;"),
            hostInternalName = NES("kettle/sample/F"),
            defaultMethodDescriptor = NES(
                "(Lkettle/sample/LocalDate;Lkettle/sample/TimeZone;ILjava/lang/Object;)Lkettle/sample/Instant;",
            ),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 1,
            droppedParamDescriptors = listOf(NES("Lkettle/sample/TimeZone;")),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES("kettle/sample/F"),
            moduleInternalName = NES("kettle/sample/F"),
            simpleName = NES("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(leadingParam),
            ),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldBe spec
    }

    @Test
    fun `a sidecar with no leading_param token anywhere still parses every other receiver-source case unchanged`() {
        val none = RuntimeBackingSpec.DefaultForwarder(
            name = NES("top"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/F"),
            defaultMethodDescriptor = NES("(IILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = listOf(NES("I")),
        )
        val aloadThis = RuntimeBackingSpec.DefaultForwarder(
            name = NES("resize"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            defaultMethodDescriptor = NES("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = listOf(NES("I")),
        )
        val getstaticInstance = RuntimeBackingSpec.DefaultForwarder(
            name = NES("greet"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Origin"),
            defaultMethodDescriptor = NES("(Lkettle/sample/Origin;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
            mask = 2,
            droppedParamDescriptors = listOf(NES("I")),
        )
        val getstaticCompanion = RuntimeBackingSpec.DefaultForwarder(
            name = NES("make"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Point"),
            defaultMethodDescriptor = NES("(Lkettle/sample/Point;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            mask = 2,
            droppedParamDescriptors = listOf(NES("I")),
            companionOuterInternalName = NES("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES("kettle/sample/F"),
            moduleInternalName = NES("kettle/sample/F"),
            simpleName = NES("F"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = listOf(none, aloadThis, getstaticInstance, getstaticCompanion),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldNotContain "leading_param"
        RuntimeBackingSpec.parse(rendered) shouldBe spec
    }

    @Test
    fun `render-parse round-trips a copyoverload line, including the empty-list sentinel`() {
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = NES("kettle/sample/Point"),
            moduleInternalName = NES("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = listOf(
                RuntimeBackingSpec.Accessor(NES("x"), NES("I")),
                RuntimeBackingSpec.Accessor(NES("y"), NES("I")),
            ),
            copyOverloads = listOf(
                RuntimeBackingSpec.CopyOverload(listOf(0)),
                RuntimeBackingSpec.CopyOverload(emptyList()),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "\ncopyoverload 0\n"
        rendered shouldContain "\ncopyoverload -\n"
        RuntimeBackingSpec.parse(rendered) shouldBe spec
    }

    // ---- Operator-alias forwarder runtime backing ----

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a plain object's own operator member function gets a MODULE_FACADE operatorAliases entry with GETSTATIC_INSTANCE receiver source`() {
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val plus = Scala3DefDef(
            name = NES("plus"),
            returnType = vec,
            params = [Scala3Param(NES("other"), vec)],
            jvmOwnerInternalName = NES("kettle/sample/Origin"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = NES("+"), synthesis = Scala3OperatorAlias(NES("plus")))
        val objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Origin"), methods = [plus, alias])
        val unit = Scala3SourceUnit(pkg, NES("Origin"), objectDef = objectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val opAlias = spec.facade.operatorAliases.single()
        // NameTransformer-encoded, ground-truth measured against real scalac: the consumer's own compiled
        // `a + b` call site emits `INVOKEVIRTUAL Vec.$plus(...)`, never the bare TASTY name `+`.
        opAlias.name shouldBe NES($$"$plus")
        opAlias.descriptor shouldBe NES("(Lkettle/sample/Vec;)Lkettle/sample/Vec;")
        opAlias.hostInternalName shouldBe NES("kettle/sample/Origin")
        opAlias.realMethodName shouldBe NES("plus")
        opAlias.receiverSource shouldBe DefaultReceiverSource.GETSTATIC_INSTANCE
        opAlias.companionOuterInternalName.shouldBeNull()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `an ordinary class member operator function gets its own OPERATOR_ALIAS spec targeting the root class directly`() {
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val plus = Scala3DefDef(
            name = NES("plus"),
            returnType = vec,
            params = [Scala3Param(NES("other"), vec)],
            jvmOwnerInternalName = NES("kettle/sample/Vec"),
            jvmOwnerIsStatic = false,
        )
        val alias = plus.copy(name = NES("+"), synthesis = Scala3OperatorAlias(NES("plus")))
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Vec"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [plus, alias],
        )
        val unit = Scala3SourceUnit(pkg, NES("Vec"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val opSpec = specs.filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        opSpec.shouldHaveRootAndModule("kettle/sample/Vec", null)
        val opAlias = opSpec.operatorAliases.single()
        withClue("NameTransformer-encoded -- see the sibling MODULE_FACADE test's own comment") {
            opAlias.name shouldBe NES($$"$plus")
        }
        opAlias.descriptor shouldBe NES("(Lkettle/sample/Vec;)Lkettle/sample/Vec;")
        opAlias.hostInternalName shouldBe NES("kettle/sample/Vec")
        opAlias.realMethodName shouldBe NES("plus")
        opAlias.receiverSource shouldBe DefaultReceiverSource.ALOAD_THIS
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
            jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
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
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        opAlias.name shouldBe NES("apply")
        opAlias.realMethodName shouldBe NES("invoke")
        opAlias.hostInternalName shouldBe NES($$"kettle/sample/Point$Companion")
        opAlias.receiverSource shouldBe DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
        opAlias.companionOuterInternalName shouldBe NES("kettle/sample/Point")
        opAlias.companionFieldName shouldBe NES("Companion")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a mixed alphanumeric-plus-symbolic alias name is encoded per character, the alphanumeric prefix left untouched`() {
        // unaryMinus -> "unary_-": only the trailing "-" is symbolic -- NameTransformer.encode's own
        // per-character behaviour, ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest)
        // to compile `-a` down to an INVOKEVIRTUAL of `unary_$minus`, not `unary_-`.
        val vec = Scala3TypeRef(pkg, NES("Vec"))
        val unaryMinus = Scala3DefDef(
            name = NES("unaryMinus"),
            returnType = vec,
            jvmOwnerInternalName = NES("kettle/sample/Vec"),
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
        val unit = Scala3SourceUnit(pkg, NES("Vec"), classDef)

        val opSpec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().single()
        opSpec.operatorAliases.single().name shouldBe NES($$"unary_$minus")
    }

    @Test
    fun `render-parse round-trips an operatoralias line, with and without the companion suffix`() {
        val plain = RuntimeBackingSpec.OperatorAlias(
            name = NES($$"$plus"),
            descriptor = NES("(Lkettle/sample/Vec;)Lkettle/sample/Vec;"),
            hostInternalName = NES("kettle/sample/Vec"),
            realMethodName = NES("plus"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val withCompanion = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)Lkettle/sample/Point;"),
            hostInternalName = NES($$"kettle/sample/Point$Companion"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = NES("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = NES("kettle/sample/Vec"),
            moduleInternalName = null,
            simpleName = NES("Vec"),
            operatorAliases = [plain, withCompanion],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldBe spec
    }

    // ---- Sidecar-collision bug: two DIFFERENT specs for the
    // SAME unit that share a rootInternalName must each get their OWN sidecar file, not silently overwrite
    // each other on disk. ----

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
            jvmOwnerInternalName = NES("kettle/sample/Box"),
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
        val unit = Scala3SourceUnit(pkg, NES("Box"), boxClassDef, objectDef = null)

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
        accessorsSpec.accessors shouldBe
            listOf(
                RuntimeBackingSpec.Accessor(NES("width"), NES("I")),
                RuntimeBackingSpec.Accessor(NES("height"), NES("I")),
            )

        val defaultForwardSpecParsed =
            RuntimeBackingSpec
                .parse(Files.readString(defaultForwardSidecar))
                .shouldBeInstanceOf<RuntimeBackingSpec.DefaultForward>()
        defaultForwardSpecParsed.defaultForwarders.single().name shouldBe NES("handle")
    }

    // ---- fieldForwarders (a getter-less, @JvmField-hoisted companion val) ----

    @Test
    fun `render-parse round-trips a spec carrying a fieldForwarders entry -- COMPANION-01`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES("kettle/companion/Signal"),
            moduleInternalName = NES($$"kettle/companion/Signal$Companion$"),
            simpleName = NES("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [
                    RuntimeBackingSpec.FieldForwarder(
                        name = NES("READY"),
                        descriptor = NES("()Lkettle/companion/Signal;"),
                        fieldOwnerInternalName = NES("kettle/companion/Signal"),
                        fieldName = NES("READY"),
                    ),
                ],
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        RuntimeBackingSpec.parse(rendered) shouldBe spec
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
    @Suppress("ktlint:standard:max-line-length")
    fun `allFor routes a getter-less, JvmField-hoisted companion val to fieldForwarders on the OUTER class -- COMPANION-01`() {
        val signalRef = Scala3TypeRef(NES("kettle.companion"), NES("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            values = [
                Scala3ValDef(
                    NES("READY"),
                    signalRef,
                    jvmOwnerInternalName = NES($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = null,
                    jvmFieldName = NES("READY"),
                ),
            ],
            jvmFacadeInternalName = NES($$"kettle/companion/Signal$Companion"),
        )
        val classDef = Scala3ClassDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3SourceUnit(NES("kettle.companion"), NES("Signal"), classDef, companionObjectDef)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.fieldForwarders shouldHaveSize 1
        val field = spec.facade.fieldForwarders.single()
        field.name shouldBe NES("READY")
        field.fieldOwnerInternalName shouldBe NES("kettle/companion/Signal")
        field.fieldName shouldBe NES("READY")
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
            jvmFacadeInternalName = NES("kettle/sample/TopsKt"),
            values = [
                Scala3ValDef(
                    NES("tag"),
                    Scala3TypeRef.INT,
                    jvmOwnerInternalName = NES("kettle/sample/AlphaKt"),
                    jvmGetterName = null,
                    jvmFieldName = NES("tag"),
                    targetName = NES("getTag"),
                ),
            ],
        )
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), objectDef = facade)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val field = spec.facade.fieldForwarders.single()
        field.name shouldBe NES("getTag")
        field.fieldName shouldBe NES("tag")
        field.fieldOwnerInternalName shouldBe NES("kettle/sample/AlphaKt")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `allFor -- negative control, an ordinary getter-backed companion val stays on the unchanged FIDELITY-10 path`() {
        val signalRef = Scala3TypeRef(NES("kettle.companion"), NES("Signal"))
        val companionObjectDef = Scala3ObjectDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            values = [
                Scala3ValDef(
                    NES("PLAIN"),
                    signalRef,
                    jvmOwnerInternalName = NES($$"kettle/companion/Signal$Companion"),
                    jvmOwnerIsStatic = false,
                    jvmGetterName = NES("getPLAIN"),
                    jvmFieldName = NES("PLAIN"),
                ),
            ],
            jvmFacadeInternalName = NES($$"kettle/companion/Signal$Companion"),
        )
        val classDef = Scala3ClassDef(
            packageName = NES("kettle.companion"),
            simpleName = NES("Signal"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3SourceUnit(NES("kettle.companion"), NES("Signal"), classDef, companionObjectDef)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.fieldForwarders.shouldBeEmpty()
        spec.facade.forwarders shouldHaveSize 1
        val forwarder = spec.facade.forwarders.single()
        forwarder.name shouldBe NES("PLAIN")
        forwarder.hostName shouldBe NES("getPLAIN")
    }

    // An `@JvmName`-renamed companion factory's forwarders must target the real compiled
    // method name, not the Kotlin source name -- both the ordinary-forwarder path (this def and its
    // alternate-name sibling) and the operator-alias path.

    @Test
    fun `COMPANION-02 -- the primary invoke member's forwarder targets its real JvmName host method`() {
        val invoke = Scala3DefDef(
            name = NES("invoke"),
            returnType = point,
            jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = NES("create"),
        )
        val companionWithInvoke = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = listOf(invoke),
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("invoke") }
        forwarder.hostName shouldBe NES("create")
    }

    @Test
    fun `COMPANION-02 -- the NEW alternate-name member's own forwarder ALSO targets the real JvmName host method`() {
        val create = Scala3DefDef(
            name = NES("create"),
            returnType = point,
            jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = NES("create"),
        )
        val companionWithCreate = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [create],
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithCreate)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("create") }
        forwarder.hostName shouldBe NES("create")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `COMPANION-02 -- the apply operator alias targets the real JvmName host method, not the Kotlin operator name`() {
        val invoke = Scala3DefDef(
            name = NES("invoke"),
            returnType = point,
            jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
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
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithInvoke)

        val spec =
            RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val opAlias = spec.facade
            ?.operatorAliases
            .orEmpty()
            .single()
        opAlias.realMethodName shouldBe NES("create")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `COMPANION-02 -- NEGATIVE CONTROL, a plain factory with no JvmName divergence keeps its own name as hostName`() {
        val plainFactory = Scala3DefDef(
            name = NES("plainFactory"),
            returnType = point,
            jvmOwnerInternalName = NES($$"kettle/sample/Point$Companion"),
            jvmOwnerIsStatic = false,
            jvmMethodName = null,
        )
        val companionWithPlainFactory = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Point"),
            methods = [plainFactory],
            jvmFacadeInternalName = NES($$"kettle/sample/Point$Companion"),
        )
        val unit = Scala3SourceUnit(pkg, NES("Point"), caseClassDef, companionWithPlainFactory)

        val spec = RuntimeBackingSpec.of(unit).shouldBeInstanceOf<RuntimeBackingSpec.CaseClass>()
        val forwarder = spec.facade
            ?.forwarders
            .orEmpty()
            .single { it.name == NES("plainFactory") }
        forwarder.hostName shouldBe NES("plainFactory")
    }

    // ---- Plan 40-05: the Seq-shaped facade descriptor vs. the real array-shaped host descriptor ----

    private fun facadeUnitForAll(methods: List<Scala3DefDef>): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Vararg$package"),
            isSynthetic = true,
            methods = methods,
            jvmFacadeInternalName = NES("kettle/sample/VarargKt"),
        )
        return Scala3SourceUnit(pkg, NES($$"Vararg$package"), objectDef = objectDef)
    }

    @Test
    fun `a trailing vararg forwarder gets a Seq-shaped facade descriptor and the real array-shaped hostDescriptor`() {
        val echo = Scala3DefDef(
            name = NES("echo"),
            returnType = Scala3TypeRef.INT,
            params = [
                Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
            ],
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec = RuntimeBackingSpec.of(facadeUnitForAll([echo])).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        withClue("the FACADE must declare the Seq shape dotc's own erasure calls with") {
            forwarder.descriptor shouldBe NES("(Lscala/collection/immutable/Seq;)I")
        }
        forwarder.hostDescriptor shouldBe NES("([Ljava/lang/String;)I")
        forwarder.varargElementInternalName shouldBe NES("java/lang/String")
        spec.facade.varargCollisionDiagnostics.shouldBeEmpty()
    }

    @Test
    fun `a def with no params, or whose last param is not vararg, keeps hostDescriptor equal to descriptor`() {
        val noParams = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.STRING,
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val nonVararg = Scala3DefDef(
            name = NES("countArray"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING))],
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([noParams, nonVararg]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders.forAll { forwarder ->
            forwarder.hostDescriptor shouldBe forwarder.descriptor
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
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([primitiveVararg]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        val forwarder = spec.facade.forwarders.single()
        forwarder.descriptor shouldBe NES("(Lscala/collection/immutable/Seq;)I")
        forwarder.hostDescriptor shouldBe NES("([I)I")
        forwarder.varargElementInternalName shouldBe NES("[I")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val routesByPair = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("pairs"), Scala3TypeRef.array(pairType), isVararg = true)],
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([routesByHandler, routesByPair]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders
            .map { it.name }
            .toSet() shouldBe
            setOf(NES($$"routes$vararg$RoutingHttpHandler"), NES($$"routes$vararg$Pair"))
        spec.facade.forwarders.forAll { forwarder ->
            withClue("a disambiguated overload keeps its Seq-shaped facade descriptor") {
                forwarder.descriptor shouldBe
                    NES("(Lscala/collection/immutable/Seq;)Lkettle/sample/RoutingHttpHandler;")
            }
            forwarder.shouldHaveVarargElement()
        }
        spec.facade.forwarders
            .map { it.hostDescriptor }
            .toSet() shouldBe
            setOf(
                NES("([Lkettle/sample/RoutingHttpHandler;)Lkettle/sample/RoutingHttpHandler;"),
                NES("([Lkotlin/Pair;)Lkettle/sample/RoutingHttpHandler;"),
            )
        spec.facade.varargCollisionDiagnostics.shouldBeEmpty()
    }

    // KNOWN-GAP: Same-erasure vararg overloads revert to array descriptors (Scala T* call links to wrong method); flips when colliding vararg overloads are disambiguated via @targetName
    @Test
    @Suppress("ktlint:standard:max-line-length")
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
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val routesByBoxB = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = [Scala3Param(NES("boxesB"), Scala3TypeRef.array(boxB), isVararg = true)],
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
        )
        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([routesByBoxA, routesByBoxB]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders.forAll { forwarder ->
            withClue("disambiguation declined -- the facade-visible name must stay unchanged") {
                forwarder.name shouldBe NES("routes")
            }
            withClue("both must revert to their own array descriptor") {
                forwarder.descriptor shouldBe forwarder.hostDescriptor
            }
            forwarder.shouldHaveNoVarargElement()
        }
        spec.facade.forwarders
            .map { it.hostDescriptor }
            .toSet() shouldBe
            setOf(
                NES("([La/Box;)Lkettle/sample/RoutingHttpHandler;"),
                NES("([Lb/Box;)Lkettle/sample/RoutingHttpHandler;"),
            )
        val diagnostic = spec.facade.varargCollisionDiagnostics.singleOrNull()
        withClue("varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}") {
            diagnostic.shouldNotBeNull()
        }
        diagnostic.shouldNotBeNull() shouldContain "routes"
        diagnostic shouldContain "could not be given"
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `an @JvmName-renamed vararg forwarder gets a disambiguated facade name while hostName still targets the real @JvmName host method`() {
        val stringType = Scala3TypeRef.STRING
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))

        fun mergeDef(elementType: Scala3TypeRef) = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(elementType), isVararg = true)],
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
            jvmMethodName = NES("mergeImpl"),
        )

        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll([mergeDef(stringType), mergeDef(pairType)]))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.forwarders shouldHaveSize 2
        spec.facade.forwarders
            .map { it.name }
            .toSet() shouldBe
            setOf(NES($$"merge$vararg$String"), NES($$"merge$vararg$Pair"))
        spec.facade.forwarders.forAll { forwarder ->
            withClue("disambiguation renames only the facade-visible name, never hostName") {
                forwarder.hostName shouldBe NES("mergeImpl")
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
            jvmOwnerInternalName = NES("kettle/sample/VarargKt"),
            jvmOwnerIsStatic = true,
            synthesis = Scala3OperatorAlias(NES("plus")),
        )

        val spec =
            RuntimeBackingSpec
                .of(facadeUnitForAll(listOf(aliasDef(stringType), aliasDef(pairType))))
                .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        spec.facade.operatorAliases shouldHaveSize 2
        spec.facade.operatorAliases.forAll { alias ->
            withClue("an operator alias's own name is never rewritten by vararg disambiguation") {
                alias.name shouldBe NES($$"$plus")
            }
        }
    }

    @Test
    fun `render-parse round-trips a vararg forwarder's hostDescriptor and varargElementInternalName`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES("kettle/sample/Vararg"),
            moduleInternalName = NES($$"kettle/sample/Vararg$package$"),
            simpleName = NES("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = NES("echo"),
                        descriptor = NES("(Lscala/collection/immutable/Seq;)I"),
                        hostInternalName = NES("kettle/sample/VarargKt"),
                        hostIsStatic = true,
                        hostDescriptor = NES("([Ljava/lang/String;)I"),
                        varargElementInternalName = NES("java/lang/String"),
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
        parsed shouldBe spec
        val parsedForwarder = parsed.facade.forwarders.single()
        parsedForwarder.hostDescriptor shouldBe NES("([Ljava/lang/String;)I")
        parsedForwarder.varargElementInternalName shouldBe NES("java/lang/String")
    }

    // A forwarder whose hostDescriptor diverges from its facade descriptor ONLY on a Nothing/Void erasure
    // split (no vararg, no suspend direct-bridge) has no "vararg"/"directbridge" suffix to carry its
    // hostDescriptor through -- parse must still recover it, not silently fall back to the facade shape.
    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `render-parse round-trips a Nothing-Void-only forwarder's hostDescriptor with no vararg or directbridge suffix`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES($$"kettle/nothing/NothingShapes$package"),
            moduleInternalName = NES($$"kettle/nothing/NothingShapes$package$"),
            simpleName = NES($$"NothingShapes$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = NES("boom"),
                        descriptor = NES("(Ljava/lang/String;)Lscala/runtime/Nothing$;"),
                        hostInternalName = NES("kettle/nothing/NothingShapesKt"),
                        hostIsStatic = true,
                        hostDescriptor = NES("(Ljava/lang/String;)Ljava/lang/Void;"),
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "hostdesc (Ljava/lang/String;)Ljava/lang/Void;"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed shouldBe spec
        parsed.facade.forwarders
            .single()
            .hostDescriptor shouldBe NES("(Ljava/lang/String;)Ljava/lang/Void;")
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
        forwarder.name shouldBe NES("scale")
        forwarder.hostName shouldBe NES("scale-abc123")
        forwarder.descriptor shouldBe NES("(D)D")
        forwarder.hostDescriptor shouldBe NES("(D)D")
        forwarder.shouldHaveNoVarargElement()
        forwarder.hostNameResolution shouldBe RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
        forwarder.companionOuterInternalName shouldBe NES("kettle/sample/Money")
        forwarder.companionFieldName shouldBe NES("Companion")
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
        val unit = Scala3SourceUnit(pkg, NES("Directory"), classDef)

        val spec = RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()

        val forwarder = spec.valueClassErasureForwarders.single()
        forwarder.name shouldBe NES("lookup")
        forwarder.descriptor shouldBe NES("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
    }
}
