@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.testing.shouldHaveConstruct
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldEndWith
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val OTHER_PKG = NES("kettle.other")
private val CFG_REF = KTypeRef(PKG, NES("Cfg"))
private val JOB_REF = KTypeRef(PKG, NES("Job"))
private val POINT_REF = KTypeRef(PKG, NES("Point"))
private val MODE_REF = KTypeRef(PKG, NES("Mode"))
private val PLAIN_REF = KTypeRef(PKG, NES("Plain"))

/**
 * Pins the module-wide post-pass that re-homes a top-level Kotlin function onto its same-named class's
 * companion as `apply`: Scala cannot have a package-level term and a companion object sharing one name, so
 * Kettle must move the function rather than emit a shape no Scala source can even express. Enum companions
 * are excluded because their runtime backing has no forwarders; a companion-less class is left alone; and a
 * shape that cannot become an ordinary `apply` (an extension receiver or an
 * operator alias) stays at package level and is reported with a located
 * diagnostic instead.
 */
class CompanionFactoryRelocationTest {
    private fun companionClass(
        ownerName: String,
        companionName: String,
        shape: KClassShape = KPlainClass(),
    ): KClassDecl {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES(companionName), shape = KObject(isCompanion = true))
        return KClassDecl(
            PKG,
            NES(ownerName),
            shape,
            superClass = ifOrNull(shape is KPlainClass) { KTypeRef.ANY },
            nested = [companion],
        )
    }

    @Test
    fun `a factory named like a class with a companion becomes apply overloads on that companion`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(
            NES("Cfg"),
            CFG_REF,
            valueParameters = [
                KValueParam(NES("from"), CFG_REF, hasDefault = true),
                KValueParam(NES("width"), KTypeRef.INT),
            ],
        )
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()
        result.units.filter { it.unit.rootName == NES($$"CfgFactory$package") }.shouldBeEmpty()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
        val applies = objectDef.methods.filter { it.name == NES("apply") }
        applies shouldHaveSize 2

        val fullArity = applies.single { it.synthesis !is Scala3DefaultForward }
        fullArity.params.map { it.name.toString() } shouldEqual ["from", "width"]
        val reduced = applies.single { it.synthesis is Scala3DefaultForward }
        reduced.params.map { it.name.toString() } shouldEqual ["width"]

        applies.forAll { (val jvmOwnerInternalName, val jvmOwnerIsStatic, val jvmMethodName) ->
            jvmMethodName shouldEqual NES("Cfg")
            jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/CfgFactoryKt")
            jvmOwnerIsStatic.shouldBeTrue()
        }

        objectDef.values.shouldExist { it.name == NES("Default") }
    }

    @Test
    fun `a context-parameter factory named like a class becomes a companion apply keeping its context parameters`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(
            NES("Cfg"),
            CFG_REF,
            valueParameters = [KValueParam(NES("width"), KTypeRef.INT)],
            contextParameters = [KValueParam(NES("prefix"), KTypeRef.STRING)],
        )
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        result.unsupported.shouldBeEmpty()
        val apply = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.contextParams.map { it.name.toString() } shouldEqual ["prefix"]
        apply.jvmMethodName shouldEqual NES("Cfg")
        apply.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/CfgFactoryKt")
    }

    private fun relocatedApplies(factory: KFunctionDecl): List<Scala3DefDef> {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )
        val result = KModule([cfgFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()
        return result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("apply") }
    }

    @Test
    fun `a suspend factory named like a class becomes a companion apply keeping its suspend clause`() {
        val apply = relocatedApplies(
            KFunctionDecl(
                NES("Cfg"),
                CFG_REF,
                valueParameters = [KValueParam(NES("width"), KTypeRef.INT)],
                isSuspend = true,
            ),
        ).single()

        apply.suspendClause.shouldNotBeNull()
        apply.jvmMethodName shouldEqual NES("Cfg")
        apply.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/CfgFactoryKt")
        apply.jvmOwnerIsStatic.shouldBeTrue()
    }

    @Test
    fun `a value-class-mangled default factory becomes companion apply overloads remembering its source name`() {
        val meters = KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
        val applies = relocatedApplies(
            KFunctionDecl(
                NES("Cfg"),
                CFG_REF,
                valueParameters = [
                    KValueParam(NES("m"), meters),
                    KValueParam(NES("n"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )

        applies shouldHaveSize 2
        applies.forAll {
            it.valueClassMangledHost.shouldBeTrue()
            it.hostSourceName shouldEqual NES("Cfg")
        }
        applies.shouldExist { it.synthesis is Scala3DefaultForward }
    }

    @Test
    fun `the facade keeps its other members when only the colliding factory moves`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(NES("Cfg"), CFG_REF, valueParameters = [KValueParam(NES("width"), KTypeRef.INT)])
        val other = KFunctionDecl(NES("other"), KTypeRef.INT)
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [factory, other],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"CfgFactory$package") }
        facadeUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual ["other"]
        facadeUnit.kettleMustCreateRootClassFile.shouldBeTrue()

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
        cfgObjectDef.methods.shouldExist { it.name == NES("apply") && it.jvmMethodName == NES("Cfg") }
    }

    @Test
    fun `an @JvmName-renamed factory keeps its real JVM name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(
            NES("Cfg"),
            CFG_REF,
            valueParameters = [KValueParam(NES("width"), KTypeRef.INT)],
            jvmMethodName = NES("makeCfg"),
        )
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
        val apply = objectDef.methods.single { it.name == NES("apply") }
        apply.jvmMethodName shouldEqual NES("makeCfg")
    }

    @Test
    fun `an interface with a companion receives the factory too`() {
        val jobFile = KFileDecl(
            PKG,
            NES("Job.kt"),
            classes = [companionClass("Job", "Key", shape = KInterface())],
        )
        val factory = KFunctionDecl(NES("Job"), JOB_REF)
        val factoryFile = KFileDecl(
            PKG,
            NES("JobFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/JobFactoryKt"),
        )

        val result = KModule([jobFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Job") }
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.methods.shouldExist { it.name == NES("apply") && it.jvmMethodName == NES("Job") }
    }

    @Test
    fun `an enum keeps its same-named factory at package level`() {
        val modeFile = KFileDecl(
            PKG,
            NES("Mode.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Mode"),
                    shape = KEnumClass(entries = [KEnumEntry(NES("A")), KEnumEntry(NES("B"))]),
                ),
            ],
        )
        val factory = KFunctionDecl(NES("Mode"), MODE_REF, valueParameters = [KValueParam(NES("i"), KTypeRef.INT)])
        val factoryFile = KFileDecl(
            PKG,
            NES("ModeFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/ModeFactoryKt"),
        )

        val result = KModule([modeFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"ModeFactory$package") }
        facadeUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("Mode") }

        val enumUnit = result.units.single { it.unit.rootName == NES("Mode") }
        enumUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("apply") && it.jvmMethodName == NES("Mode") }
            .shouldBeEmpty()
    }

    @Test
    fun `a class without a companion keeps its same-named package-level factory`() {
        val plainFile = KFileDecl(
            PKG,
            NES("Plain.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Plain"),
                    shape = KPlainClass(),
                    superClass = KTypeRef.ANY,
                ),
            ],
        )
        val factory = KFunctionDecl(NES("Plain"), PLAIN_REF, valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)])
        val factoryFile = KFileDecl(
            PKG,
            NES("PlainFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/PlainFactoryKt"),
        )

        val result = KModule([plainFile, factoryFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val plainUnit = result.units.single { it.unit.rootName == NES("Plain") }
        plainUnit.unit.objectDef.shouldBeNull()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"PlainFactory$package") }
        facadeUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("Plain") }
    }

    @Test
    fun `an extension function named like the class stays and is reported`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val extensionFactory =
            KFunctionDecl(NES("Cfg"), CFG_REF, extensionReceiver = KValueParam(NES("self"), KTypeRef.STRING))
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [extensionFactory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"CfgFactory$package") }
        facadeUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("Cfg") && it.isExtension }

        result.unsupported shouldHaveSize 1
        val feature = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.MEMBER_NAME_COLLISION
        feature.declarationName.toString() shouldEndWith ".Cfg"
        feature.location.fileName shouldEqual NES("CfgFactory.kt")
    }

    @Test
    fun `two facades contributing the same erased factory keep the first and refuse the second`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryA = KFunctionDecl(NES("Cfg"), CFG_REF)
        val aFile = KFileDecl(
            PKG,
            NES("A.kt"),
            topLevelFunctions = [factoryA],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/AKt"),
        )
        val factoryB = KFunctionDecl(NES("Cfg"), CFG_REF)
        val bFile = KFileDecl(
            PKG,
            NES("B.kt"),
            topLevelFunctions = [factoryB],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/BKt"),
        )

        val result = KModule([cfgFile, aFile, bFile]).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
        val applies = objectDef.methods.filter { it.name == NES("apply") }
        applies shouldHaveSize 1
        applies.single().jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/AKt")

        result.units.filter { it.unit.rootName == NES($$"A$package") }.shouldBeEmpty()
        result.units.filter { it.unit.rootName == NES($$"B$package") }.shouldBeEmpty()

        result.unsupported shouldHaveSize 1
        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.MEMBER_NAME_COLLISION
    }

    @Test
    fun `a factory colliding with a data class's synthesized apply is refused, not duplicated`() {
        val pointFile = KFileDecl(
            PKG,
            NES("Point.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Point"),
                    shape = KPlainClass(isData = true),
                    primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT)],
                ),
            ],
        )
        val factory = KFunctionDecl(NES("Point"), POINT_REF, valueParameters = [KValueParam(NES("x"), KTypeRef.INT)])
        val factoryFile = KFileDecl(
            PKG,
            NES("PointFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/PointFactoryKt"),
        )

        val result = KModule([pointFile, factoryFile]).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Point") }
            .unit.objectDef
            .shouldNotBeNull()
        val collidingApplies = objectDef.methods.filter {
            it.name == NES("apply") && it.jvmOverloadKey == NES("apply(I)")
        }
        collidingApplies shouldHaveSize 1
        collidingApplies.single().jvmMethodName.shouldBeNull()

        result.units.filter { it.unit.rootName == NES($$"PointFactory$package") }.shouldBeEmpty()
        result.unsupported shouldHaveSize 1
        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.MEMBER_NAME_COLLISION
    }

    @Test
    fun `a same-named factory in a different package is left alone`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(NES("Cfg"), KTypeRef(OTHER_PKG, NES("Cfg")))
        val otherFile = KFileDecl(
            OTHER_PKG,
            NES("OtherCfg.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = JvmInternalName("kettle/other/OtherCfgKt"),
        )

        val result = KModule([cfgFile, otherFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef
            .shouldNotBeNull()
        cfgObjectDef.methods.filter { it.name == NES("apply") }.shouldBeEmpty()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"OtherCfg$package") }
        facadeUnit.unit.objectDef
            .shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("Cfg") }
    }

    @Test
    fun `an extension factory that stays at package level is reported under its facade's qualified name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val extensionFactory =
            KFunctionDecl(NES("Cfg"), CFG_REF, extensionReceiver = KValueParam(NES("self"), KTypeRef.STRING))
        val factoryFile = KFileDecl(
            PKG,
            NES("CfgFactory.kt"),
            topLevelFunctions = [extensionFactory],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        feature.declarationKind shouldEqual NES("function")
        feature.declarationName shouldEqual NES($$"$$PKG.CfgFactory$package.Cfg")
    }

    @Test
    fun `a factory refused for an occupied apply signature is reported under its facade's qualified name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryA = KFunctionDecl(NES("Cfg"), CFG_REF)
        val aFile = KFileDecl(
            PKG,
            NES("A.kt"),
            topLevelFunctions = [factoryA],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/AKt"),
        )
        val factoryB = KFunctionDecl(NES("Cfg"), CFG_REF)
        val bFile = KFileDecl(
            PKG,
            NES("B.kt"),
            topLevelFunctions = [factoryB],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/BKt"),
        )

        val result = KModule([cfgFile, aFile, bFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        feature.declarationKind shouldEqual NES("function")
        feature.declarationName shouldEqual NES($$"$$PKG.A$package.Cfg")
    }

    @Test
    fun `a declared factory in one facade wins over the default overload of another facade, in either order`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val defaulted = KFileDecl(
            PKG,
            NES("A.kt"),
            topLevelFunctions = [
                KFunctionDecl(
                    NES("Cfg"),
                    CFG_REF,
                    valueParameters = [KValueParam(NES("width"), KTypeRef.INT, hasDefault = true)],
                ),
            ],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/AKt"),
        )
        val declared = KFileDecl(
            PKG,
            NES("B.kt"),
            topLevelFunctions = [KFunctionDecl(NES("Cfg"), CFG_REF)],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/BKt"),
        )

        for (files in [[defaulted, declared], [declared, defaulted]]) {
            val result = KModule([cfgFile] + files).mapped()

            result.unsupported.shouldBeEmpty()
            val objectDef = result.units
                .single { it.unit.fullName == NES("$PKG.Cfg") }
                .unit.objectDef
                .shouldNotBeNull()
            val noArg = objectDef.methods.filter { it.name == NES("apply") && it.params.isEmpty() }
            noArg.single().synthesis.shouldBeNull()
        }
    }

    @Test
    fun `a top-level property sharing a companion's name is reported under its facade's qualified name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val property = KPropertyDecl(NES("Cfg"), CFG_REF)
        val propFile = KFileDecl(
            PKG,
            NES("CfgHolder.kt"),
            topLevelProperties = [property],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/CfgHolderKt"),
        )

        val result = KModule([cfgFile, propFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        feature.declarationKind shouldEqual NES("property")
        feature.declarationName shouldEqual NES($$"$$PKG.CfgHolder$package.Cfg")
    }

    @Test
    fun `a reified factory named like a data class becomes an evidence-taking apply on its companion`() {
        val keyRef = KTypeRef(PKG, NES("Key"))
        val keyFile = KFileDecl(
            PKG,
            NES("Key.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Key"),
                    shape = KPlainClass(isData = true),
                    typeParameters = [KTypeParam(NES("T"), upperBounds = [KTypeRef.ANY])],
                    primaryConstructorParams = [
                        KValueParam(NES("name"), KTypeRef.STRING),
                        KValueParam(NES("type"), KTypeRef(NES("kotlin.reflect"), NES("KType"))),
                    ],
                ),
            ],
            topLevelFunctions = [
                KFunctionDecl(
                    NES("Key"),
                    keyRef,
                    typeParameters = [KTypeParam(NES("T"), upperBounds = [KTypeRef.ANY], isReified = true)],
                    valueParameters = [KValueParam(NES("name"), KTypeRef.STRING)],
                    hostHoldsReifiedMarker = true,
                    reifiedMarkersAreSimple = true,
                ),
            ],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/KeyKt"),
        )

        val result = KModule([keyFile]).mapped()

        val applies = result.units
            .single { it.unit.fullName == NES("$PKG.Key") }
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("apply") }
        result.unsupported.map { it.toString() }.shouldBeEmpty()
        applies.map { it.reifiedClassParams } shouldEqual [[], [NES("T")]]
    }
}
