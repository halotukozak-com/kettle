package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KClassShape
import dev.kettle.model.intermediate.KDeclKind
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
import dev.kettle.util.ifOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private const val OTHER_PKG = "kettle.other"
private val ANY_REF = KTypeRef("kotlin", "Any")
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val CFG_REF = KTypeRef(PKG, "Cfg")
private val JOB_REF = KTypeRef(PKG, "Job")
private val POINT_REF = KTypeRef(PKG, "Point")
private val MODE_REF = KTypeRef(PKG, "Mode")
private val PLAIN_REF = KTypeRef(PKG, "Plain")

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
    private fun mapModule(module: KModule) = module.mapped()

    private fun companionClass(
        ownerName: String,
        companionName: String,
        shape: KClassShape = KPlainClass(),
    ): KClassDecl {
        val companion = KClassDecl(packageName = PKG, simpleName = companionName, shape = KObject(isCompanion = true))
        return KClassDecl(
            PKG,
            ownerName,
            shape,
            superClass = ifOrNull(shape is KPlainClass) { ANY_REF },
            nested = listOf(companion),
        )
    }

    @Test
    fun `a factory named like a class with a companion becomes apply overloads on that companion`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factory = KFunctionDecl(
            "Cfg",
            CFG_REF,
            valueParameters = listOf(
                KValueParam("from", CFG_REF, hasDefault = true),
                KValueParam("width", INT_REF),
            ),
        )
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/CfgFactoryKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")
        assertTrue(result.units.none { it.unit.rootName == "CfgFactory\$package" })

        val objectDef = result.units
            .single { it.unit.fullName == "$PKG.Cfg" }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == "apply" }
        assertEquals(2, applies.size)

        val fullArity = applies.single { it.synthesis !is Scala3DefaultForward }
        assertEquals(listOf("from", "width"), fullArity.params.map { it.name })
        val reduced = applies.single { it.synthesis is Scala3DefaultForward }
        assertEquals(listOf("width"), reduced.params.map { it.name })

        for (apply in applies) {
            assertEquals("Cfg", apply.jvmMethodName)
            assertEquals("kettle/sample/CfgFactoryKt", apply.jvmOwnerInternalName)
            assertTrue(apply.jvmOwnerIsStatic)
        }

        assertTrue(objectDef.values.any { it.name == "Default" })
    }

    @Test
    fun `the facade keeps its other members when only the colliding factory moves`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factory = KFunctionDecl("Cfg", CFG_REF, valueParameters = listOf(KValueParam("width", INT_REF)))
        val other = KFunctionDecl("other", INT_REF)
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = listOf(factory, other),
            jvmFacadeInternalName = "kettle/sample/CfgFactoryKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == "CfgFactory\$package" }
        assertEquals(
            listOf("other"),
            facadeUnit.unit.objectDef!!
                .methods
                .map { it.name },
        )
        assertTrue(facadeUnit.kettleMustCreateRootClassFile)

        val cfgObjectDef = result.units
            .single { it.unit.fullName == "$PKG.Cfg" }
            .unit.objectDef!!
        assertTrue(cfgObjectDef.methods.any { it.name == "apply" && it.jvmMethodName == "Cfg" })
    }

    @Test
    fun `an @JvmName-renamed factory keeps its real JVM name`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factory = KFunctionDecl(
            "Cfg",
            CFG_REF,
            valueParameters = listOf(KValueParam("width", INT_REF)),
            jvmMethodName = "makeCfg",
        )
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/CfgFactoryKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == "$PKG.Cfg" }
            .unit.objectDef!!
        val apply = objectDef.methods.single { it.name == "apply" }
        assertEquals("makeCfg", apply.jvmMethodName)
    }

    @Test
    fun `an interface with a companion receives the factory too`() {
        val jobFile = KFileDecl(
            PKG,
            Name("Job.kt"),
            classes = listOf(companionClass("Job", "Key", shape = KInterface())),
        )
        val factory = KFunctionDecl("Job", JOB_REF)
        val factoryFile = KFileDecl(
            PKG,
            Name("JobFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/JobFactoryKt",
        )

        val result = mapModule(KModule(listOf(jobFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val objectDef = result.units
            .single { it.unit.fullName == "$PKG.Job" }
            .unit.objectDef!!
        assertTrue(objectDef.methods.any { it.name == "apply" && it.jvmMethodName == "Job" })
    }

    @Test
    fun `an enum keeps its same-named factory at package level`() {
        val modeFile = KFileDecl(
            PKG,
            Name("Mode.kt"),
            classes = listOf(
                KClassDecl(
                    packageName = PKG,
                    simpleName = "Mode",
                    shape = KEnumClass(entries = listOf(KEnumEntry(Name("A")), KEnumEntry(Name("B")))),
                ),
            ),
        )
        val factory = KFunctionDecl("Mode", MODE_REF, valueParameters = listOf(KValueParam("i", INT_REF)))
        val factoryFile = KFileDecl(
            PKG,
            Name("ModeFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/ModeFactoryKt",
        )

        val result = mapModule(KModule(listOf(modeFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val facadeUnit = result.units.single { it.unit.rootName == "ModeFactory\$package" }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == "Mode" },
        )

        val enumUnit = result.units.single { it.unit.rootName == "Mode" }
        assertFalse(
            enumUnit.unit.objectDef!!
                .methods
                .any { it.name == "apply" && it.jvmMethodName == "Mode" },
        )
    }

    @Test
    fun `a class without a companion keeps its same-named package-level factory`() {
        val plainFile = KFileDecl(
            PKG,
            Name("Plain.kt"),
            classes = listOf(
                KClassDecl(packageName = PKG, simpleName = "Plain", shape = KPlainClass(), superClass = ANY_REF),
            ),
        )
        val factory = KFunctionDecl("Plain", PLAIN_REF, valueParameters = listOf(KValueParam("s", STRING_REF)))
        val factoryFile = KFileDecl(
            PKG,
            Name("PlainFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/PlainFactoryKt",
        )

        val result = mapModule(KModule(listOf(plainFile, factoryFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val plainUnit = result.units.single { it.unit.rootName == "Plain" }
        assertNull(plainUnit.unit.objectDef)

        val facadeUnit = result.units.single { it.unit.rootName == "PlainFactory\$package" }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == "Plain" },
        )
    }

    @Test
    fun `an extension function named like the class stays and is reported`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val extensionFactory = KFunctionDecl("Cfg", CFG_REF, extensionReceiver = KValueParam("self", STRING_REF))
        val factoryFile = KFileDecl(
            PKG,
            Name("CfgFactory.kt"),
            topLevelFunctions = listOf(extensionFactory),
            jvmFacadeInternalName = "kettle/sample/CfgFactoryKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, factoryFile)))

        val facadeUnit = result.units.single { it.unit.rootName == "CfgFactory\$package" }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == "Cfg" && it.isExtension },
        )

        assertEquals(1, result.unsupported.size)
        val feature = result.unsupported.single()
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, feature.construct)
        assertTrue(feature.declarationName.endsWith(".Cfg"))
        assertEquals(Name("CfgFactory.kt"), feature.location.fileName)
    }

    @Test
    fun `two facades contributing the same erased factory keep the first and refuse the second`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factoryA = KFunctionDecl("Cfg", CFG_REF)
        val aFile = KFileDecl(
            PKG,
            Name("A.kt"),
            topLevelFunctions = listOf(factoryA),
            jvmFacadeInternalName = "kettle/sample/AKt",
        )
        val factoryB = KFunctionDecl("Cfg", CFG_REF)
        val bFile = KFileDecl(
            PKG,
            Name("B.kt"),
            topLevelFunctions = listOf(factoryB),
            jvmFacadeInternalName = "kettle/sample/BKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, aFile, bFile)))

        val objectDef = result.units
            .single { it.unit.fullName == "$PKG.Cfg" }
            .unit.objectDef!!
        val applies = objectDef.methods.filter { it.name == "apply" }
        assertEquals(1, applies.size)
        assertEquals("kettle/sample/AKt", applies.single().jvmOwnerInternalName)

        assertTrue(result.units.none { it.unit.rootName == "A\$package" })
        assertTrue(result.units.none { it.unit.rootName == "B\$package" })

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
                    simpleName = "Point",
                    shape = KPlainClass(isData = true),
                    primaryConstructorParams = listOf(KValueParam("x", INT_REF)),
                ),
            ),
        )
        val factory = KFunctionDecl("Point", POINT_REF, valueParameters = listOf(KValueParam("x", INT_REF)))
        val factoryFile = KFileDecl(
            PKG,
            Name("PointFactory.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/sample/PointFactoryKt",
        )

        val result = mapModule(KModule(listOf(pointFile, factoryFile)))

        val objectDef = result.units
            .single { it.unit.fullName == "$PKG.Point" }
            .unit.objectDef!!
        val collidingApplies = objectDef.methods.filter {
            it.name == "apply" && jvmOverloadKey(
                it,
            ) == "apply(I)"
        }
        assertEquals(1, collidingApplies.size)
        assertNull(collidingApplies.single().jvmMethodName)

        assertTrue(result.units.none { it.unit.rootName == "PointFactory\$package" })
        assertEquals(1, result.unsupported.size)
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, result.unsupported.single().construct)
    }

    @Test
    fun `a same-named factory in a different package is left alone`() {
        val cfgFile = KFileDecl(PKG, Name("Cfg.kt"), classes = listOf(companionClass("Cfg", "Default")))
        val factory = KFunctionDecl("Cfg", KTypeRef(OTHER_PKG, "Cfg"))
        val otherFile = KFileDecl(
            OTHER_PKG,
            Name("OtherCfg.kt"),
            topLevelFunctions = listOf(factory),
            jvmFacadeInternalName = "kettle/other/OtherCfgKt",
        )

        val result = mapModule(KModule(listOf(cfgFile, otherFile)))
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val cfgObjectDef = result.units
            .single { it.unit.fullName == "$PKG.Cfg" }
            .unit.objectDef!!
        assertFalse(cfgObjectDef.methods.any { it.name == "apply" })

        val facadeUnit = result.units.single { it.unit.rootName == "OtherCfg\$package" }
        assertTrue(
            facadeUnit.unit.objectDef!!
                .methods
                .any { it.name == "Cfg" },
        )
    }
}
