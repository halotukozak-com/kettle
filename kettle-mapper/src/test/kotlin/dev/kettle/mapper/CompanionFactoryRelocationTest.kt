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
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = Name("kettle.sample")
private val OTHER_PKG = Name("kettle.other")
private val CFG_REF = KTypeRef(PKG, Name("Cfg"))
private val JOB_REF = KTypeRef(PKG, Name("Job"))
private val POINT_REF = KTypeRef(PKG, Name("Point"))
private val MODE_REF = KTypeRef(PKG, Name("Mode"))
private val PLAIN_REF = KTypeRef(PKG, Name("Plain"))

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
            KClassDecl(packageName = PKG, simpleName = Name(companionName), shape = KObject(isCompanion = true))
        return KClassDecl(
            PKG,
            Name(ownerName),
            shape,
            superClass = ifOrNull(shape is KPlainClass) { KTypeRef.ANY },
            nested = [companion],
        )
    }

    @Test
    fun `a factory named like a class with a companion becomes apply overloads on that companion`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(
            Name("Cfg"),
            CFG_REF,
            valueParameters = [
                KValueParam(Name("from"), CFG_REF, hasDefault = true),
                KValueParam(Name("width"), KTypeRef.INT),
            ],
        )
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = Name("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")
        assertTrue(result.units.none { it.unit.rootName == Name("CfgFactory\$package") })

        val objectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Cfg") }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == Name("apply") }
        assertEquals(2, applies.size)

        val fullArity = applies.single { it.synthesis !is Scala3DefaultForward }
        assertEquals(listOf("from", "width"), fullArity.params.map { it.name.toString() })
        val reduced = applies.single { it.synthesis is Scala3DefaultForward }
        assertEquals(listOf("width"), reduced.params.map { it.name.toString() })

        for (apply in applies) {
            assertEquals(Name("Cfg"), apply.jvmMethodName)
            assertEquals(Name("kettle/sample/CfgFactoryKt"), apply.jvmOwnerInternalName)
            assertTrue(apply.jvmOwnerIsStatic)
        }

        assertTrue(objectDef.values.any { it.name == Name("Default") })
    }

    @Test
    fun `the facade keeps its other members when only the colliding factory moves`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(Name("Cfg"), CFG_REF, valueParameters = [KValueParam(Name("width"), KTypeRef.INT)])
        val other = KFunctionDecl(Name("other"), KTypeRef.INT)
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = [factory, other],
            jvmFacadeInternalName = Name("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == Name("CfgFactory\$package") }
        assertEquals(
            listOf("other"),
            facadeUnit.unit.objectDef!!
                .methods
                .map { it.name.toString() },
        )
        assertTrue(facadeUnit.kettleMustCreateRootClassFile)

        val cfgObjectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Cfg") }
            .unit.objectDef!!
        assertTrue(cfgObjectDef.methods.any { it.name == Name("apply") && it.jvmMethodName == Name("Cfg") })
    }

    @Test
    fun `an @JvmName-renamed factory keeps its real JVM name`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factory = KFunctionDecl(
            Name("Cfg"),
            CFG_REF,
            valueParameters = [KValueParam(Name("width"), KTypeRef.INT)],
            jvmMethodName = Name("makeCfg"),
        )
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = Name("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Cfg") }
            .unit.objectDef!!
        val apply = objectDef.methods.single { it.name == Name("apply") }
        assertEquals(Name("makeCfg"), apply.jvmMethodName)
    }

    @Test
    fun `an interface with a companion receives the factory too`() {
        val jobFile = KFileDecl(
            PKG,
            Name("Job.kt"),
            classes = [companionClass("Job", "Key", shape = KInterface())],
        )
        val factory = KFunctionDecl(Name("Job"), JOB_REF)
        val factoryFile = KFileDecl(
            PKG,
            Name("JobFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = Name("kettle/sample/JobFactoryKt"),
        )

        val result = KModule([jobFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Job") }
            .unit.objectDef!!
        assertTrue(objectDef.methods.any { it.name == Name("apply") && it.jvmMethodName == Name("Job") })
    }

    @Test
    fun `an enum keeps its same-named factory at package level`() {
        val modeFile = KFileDecl(
            PKG,
            Name("Mode.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = Name("Mode"),
                    shape = KEnumClass(entries = [KEnumEntry(Name("A")), KEnumEntry(Name("B"))]),
                ),
            ],
        )
        val factory = KFunctionDecl(Name("Mode"), MODE_REF, valueParameters = [KValueParam(Name("i"), KTypeRef.INT)])
        val factoryFile = KFileDecl(
            PKG,
            Name("ModeFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = Name("kettle/sample/ModeFactoryKt"),
        )

        val result = KModule([modeFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == Name("ModeFactory\$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == Name("Mode") },
        )

        val enumUnit = result.units.single { it.unit.rootName == Name("Mode") }
        assertFalse(
            enumUnit.unit.objectDef!!
                .methods
                .any { it.name == Name("apply") && it.jvmMethodName == Name("Mode") },
        )
    }

    @Test
    fun `a class without a companion keeps its same-named package-level factory`() {
        val plainFile = KFileDecl(
            PKG,
            Name("Plain.kt"),
            classes = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = Name("Plain"),
                    shape = KPlainClass(),
                    superClass = KTypeRef.ANY,
                ),
            ],
        )
        val factory =
            KFunctionDecl(Name("Plain"), PLAIN_REF, valueParameters = [KValueParam(Name("s"), KTypeRef.STRING)])
        val factoryFile = KFileDecl(
            PKG,
            Name("PlainFactory.kt"),
            topLevelFunctions = [factory],
            jvmFacadeInternalName = Name("kettle/sample/PlainFactoryKt"),
        )

        val result = KModule([plainFile, factoryFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val plainUnit = result.units.single { it.unit.rootName == Name("Plain") }
        assertNull(plainUnit.unit.objectDef)

        val facadeUnit = result.units.single { it.unit.rootName == Name("PlainFactory\$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == Name("Plain") },
        )
    }

    @Test
    fun `an extension function named like the class stays and is reported`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val extensionFactory =
            KFunctionDecl(Name("Cfg"), CFG_REF, extensionReceiver = KValueParam(Name("self"), KTypeRef.STRING))
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = [extensionFactory],
            jvmFacadeInternalName = Name("kettle/sample/CfgFactoryKt"),
        )

        val result = KModule([cfgFile, factoryFile]).mapped()

        val facadeUnit = result.units.single { it.unit.rootName == Name("CfgFactory\$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == Name("Cfg") && it.isExtension },
        )

        assertEquals(1, result.unsupported.size)
        val feature = result.unsupported.single()
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, feature.construct)
        assertTrue(feature.declarationName.toString().endsWith(".Cfg"))
        assertEquals(Name("CfgFactory.kt"), feature.location.fileName)
    }

    @Test
    fun `two facades contributing the same erased factory keep the first and refuse the second`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val factoryA = KFunctionDecl(Name("Cfg"), CFG_REF)
        val aFile = KFileDecl(
            PKG,
            Name("A.kt"),
            topLevelFunctions = [factoryA],
            jvmFacadeInternalName = Name("kettle/sample/AKt"),
        )
        val factoryB = KFunctionDecl(Name("Cfg"), CFG_REF)
        val bFile = KFileDecl(
            PKG,
            Name("B.kt"),
            topLevelFunctions = [factoryB],
            jvmFacadeInternalName = Name("kettle/sample/BKt"),
        )

        val result = KModule([cfgFile, aFile, bFile]).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Cfg") }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == Name("apply") }
        assertEquals(1, applies.size)
        assertEquals(Name("kettle/sample/AKt"), applies.single().jvmOwnerInternalName)

        assertTrue(result.units.none { it.unit.rootName == Name("A\$package") })
        assertTrue(result.units.none { it.unit.rootName == Name("B\$package") })

        assertEquals(1, result.unsupported.size)
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, result.unsupported.single().construct)
    }

    @Test
    fun `a factory colliding with a data class's synthesized apply is refused, not duplicated`() {
        val pointFile = KFileDecl(
            PKG,
            Name("Point.kt"),
            classes = listOf(
                KClassDecl(
                    packageName = PKG,
                    simpleName = Name("Point"),
                    shape = KPlainClass(isData = true),
                    primaryConstructorParams = listOf(KValueParam(Name("x"), KTypeRef.INT)),
                ),
            ),
        )
        val factory =
            KFunctionDecl(Name("Point"), POINT_REF, valueParameters = listOf(KValueParam(Name("x"), KTypeRef.INT)))
        val factoryFile = KFileDecl(
            PKG,
            Name("PointFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = Name("kettle/sample/PointFactoryKt"),
        )

        val result = KModule(listOf(pointFile, factoryFile)).mapped()

        val objectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Point") }
            .unit.objectDef!!
        val collidingApplies = objectDef.methods.filter {
            it.name == Name("apply") && it.jvmOverloadKey == Name("apply(I)")
        }
        assertEquals(1, collidingApplies.size)
        assertNull(collidingApplies.single().jvmMethodName)

        assertTrue(result.units.none { it.unit.rootName == Name("PointFactory\$package") })
        assertEquals(1, result.unsupported.size)
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, result.unsupported.single().construct)
    }

    @Test
    fun `a same-named factory in a different package is left alone`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factory = KFunctionDecl(Name("Cfg"), KTypeRef(OTHER_PKG, Name("Cfg")))
        val otherFile = KFileDecl(
            OTHER_PKG,
            Name("OtherCfg.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = Name("kettle/other/OtherCfgKt"),
        )

        val result = KModule(listOf(cfgFile, otherFile)).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val cfgObjectDef = result.units
            .single { it.unit.fullName == Name("$PKG.Cfg") }
            .unit.objectDef!!
        assertFalse(cfgObjectDef.methods.any { it.name == Name("apply") })

        val facadeUnit = result.units.single { it.unit.rootName == Name("OtherCfg\$package") }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == Name("Cfg") },
        )
    }
}
