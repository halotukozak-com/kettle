@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KClassShape
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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
 * shape that cannot become an ordinary `apply` (an extension receiver, context parameters, suspend, an
 * operator alias, or a value-class-mangled default) stays at package level and is reported with a located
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
            jvmFacadeInternalName = NES("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")
        assertTrue(result.units.none { it.unit.rootName == NES($$"CfgFactory$package") })

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == NES("apply") }
        assertEquals(2, applies.size)

        val fullArity = applies.single { it.synthesis !is Scala3DefaultForward }
        assertEquals(["from", "width"], fullArity.params.map { it.name.toString() })
        val reduced = applies.single { it.synthesis is Scala3DefaultForward }
        assertEquals(["width"], reduced.params.map { it.name.toString() })

        for ([_, _, _, _, _, _, _, jvmOwnerInternalName, jvmOwnerIsStatic, _, _, _, jvmMethodName] in applies) {
            assertEquals(NES("Cfg"), jvmMethodName)
            assertEquals(NES("kettle/sample/CfgFactoryKt"), jvmOwnerInternalName)
            assertTrue(jvmOwnerIsStatic)
        }

        assertTrue(objectDef.values.any { it.name == NES("Default") })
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
            jvmFacadeInternalName = NES("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"CfgFactory$package") }
        assertEquals(
            ["other"],
            facadeUnit.unit.objectDef!!
                .methods
                .map { it.name.toString() },
        )
        assertTrue(facadeUnit.kettleMustCreateRootClassFile)

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        assertTrue(cfgObjectDef.methods.any { it.name == NES("apply") && it.jvmMethodName == NES("Cfg") })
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
            jvmFacadeInternalName = NES("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        val apply = objectDef.methods.single { it.name == NES("apply") }
        assertEquals(NES("makeCfg"), apply.jvmMethodName)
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
            jvmFacadeInternalName = NES("kettle/sample/JobFactoryKt"),
        )

        val result = KModule([jobFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Job") }
            .unit.objectDef!!
        assertTrue(objectDef.methods.any { it.name == NES("apply") && it.jvmMethodName == NES("Job") })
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
            jvmFacadeInternalName = NES("kettle/sample/ModeFactoryKt"),
        )

        val result = KModule([modeFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"ModeFactory$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("Mode") },
        )

        val enumUnit = result.units.single { it.unit.rootName == NES("Mode") }
        assertFalse(
            enumUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("apply") && it.jvmMethodName == NES("Mode") },
        )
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
        val factory =
            KFunctionDecl(NES("Plain"), PLAIN_REF, valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)])
        val factoryFile = KFileDecl(
            PKG,
            NES("PlainFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = NES("kettle/sample/PlainFactoryKt"),
        )

        val result = KModule([plainFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val plainUnit = result.units.single { it.unit.rootName == NES("Plain") }
        assertNull(plainUnit.unit.objectDef)

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"PlainFactory$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("Plain") },
        )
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
            jvmFacadeInternalName = NES("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"CfgFactory$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("Cfg") && it.isExtension },
        )

        assertEquals(1, result.unsupported.size)
        val feature = result.unsupported.single()
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, feature.construct)
        assertTrue(feature.declarationName.toString().endsWith(".Cfg"))
        assertEquals(NES("CfgFactory.kt"), feature.location.fileName)
    }

    @Test
    fun `two facades contributing the same erased factory keep the first and refuse the second`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryA = KFunctionDecl(NES("Cfg"), CFG_REF)
        val aFile = KFileDecl(
            PKG,
            NES("A.kt"),
            topLevelFunctions = [factoryA],
            jvmFacadeInternalName = NES("kettle/sample/AKt"),
        )
        val factoryB = KFunctionDecl(NES("Cfg"), CFG_REF)
        val bFile = KFileDecl(
            PKG,
            NES("B.kt"),
            topLevelFunctions = [factoryB],
            jvmFacadeInternalName = NES("kettle/sample/BKt"),
        )

        val result = KModule([cfgFile, aFile, bFile]).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == NES("apply") }
        assertEquals(1, applies.size)
        assertEquals(NES("kettle/sample/AKt"), applies.single().jvmOwnerInternalName)

        assertTrue(result.units.none { it.unit.rootName == NES($$"A$package") })
        assertTrue(result.units.none { it.unit.rootName == NES($$"B$package") })

        assertEquals(1, result.unsupported.size)
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, result.unsupported.single().construct)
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
        val factory =
            KFunctionDecl(NES("Point"), POINT_REF, valueParameters = [KValueParam(NES("x"), KTypeRef.INT)])
        val factoryFile = KFileDecl(
            PKG,
            NES("PointFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = NES("kettle/sample/PointFactoryKt"),
        )

        val result = KModule([pointFile, factoryFile]).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Point") }
            .unit.objectDef!!
        val collidingApplies = objectDef.methods.filter {
            it.name == NES("apply") && it.jvmOverloadKey == NES("apply(I)")
        }
        assertEquals(1, collidingApplies.size)
        assertNull(collidingApplies.single().jvmMethodName)

        assertTrue(result.units.none { it.unit.rootName == NES($$"PointFactory$package") })
        assertEquals(1, result.unsupported.size)
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, result.unsupported.single().construct)
    }

    @Test
    fun `a same-named factory in a different package is left alone`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(NES("Cfg"), KTypeRef(OTHER_PKG, NES("Cfg")))
        val otherFile = KFileDecl(
            OTHER_PKG,
            NES("OtherCfg.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = NES("kettle/other/OtherCfgKt"),
        )

        val result = KModule([cfgFile, otherFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        assertFalse(cfgObjectDef.methods.any { it.name == NES("apply") })

        val facadeUnit = result.units.single { it.unit.rootName == NES($$"OtherCfg$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("Cfg") },
        )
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
            jvmFacadeInternalName = NES("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("function"), feature.declarationKind)
        assertEquals(NES("$PKG.CfgFactory\$package.Cfg"), feature.declarationName)
    }

    @Test
    fun `a factory refused for an occupied apply signature is reported under its facade's qualified name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryA = KFunctionDecl(NES("Cfg"), CFG_REF)
        val aFile = KFileDecl(
            PKG,
            NES("A.kt"),
            topLevelFunctions = [factoryA],
            jvmFacadeInternalName = NES("kettle/sample/AKt"),
        )
        val factoryB = KFunctionDecl(NES("Cfg"), CFG_REF)
        val bFile = KFileDecl(
            PKG,
            NES("B.kt"),
            topLevelFunctions = [factoryB],
            jvmFacadeInternalName = NES("kettle/sample/BKt"),
        )

        val result = KModule([cfgFile, aFile, bFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("function"), feature.declarationKind)
        assertEquals(NES("$PKG.B\$package.Cfg"), feature.declarationName)
    }

    @Test
    fun `a top-level property sharing a companion's name is reported under its facade's qualified name`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val property = KPropertyDecl(NES("Cfg"), CFG_REF)
        val propFile = KFileDecl(
            PKG,
            NES("CfgHolder.kt"),
            topLevelProperties = [property],
            jvmFacadeInternalName = NES("kettle/sample/CfgHolderKt"),
        )

        val result = KModule([cfgFile, propFile]).mapped()

        val feature = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("property"), feature.declarationKind)
        assertEquals(NES("$PKG.CfgHolder\$package.Cfg"), feature.declarationName)
    }
}
