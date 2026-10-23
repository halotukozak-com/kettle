package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private const val OTHER_PKG = "kettle.other"
private val ANY_REF = KTypeRef("kotlin", "Any")
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val CONSUMER_REF = KTypeRef(PKG, "Consumer")
private val HTML_REF = KTypeRef(PKG, "Html")
private val CFG_REF = KTypeRef(PKG, "Cfg")

/**
 * Scala 3 keeps only one of two same-named toplevel definitions that arrive in separate `$package` units,
 * so every overload of a name declared by several files of one package must be emitted from one facade;
 * non-colliding names stay put.
 */
class CrossFileToplevelMergeTest {
    private fun extFn(
        name: String,
        receiver: KTypeRef,
        returnType: KTypeRef = INT_REF,
        params: List<KValueParam> = emptyList(),
    ): KFunctionDecl = KFunctionDecl(name, returnType, extensionReceiver = KValueParam("self", receiver), valueParameters = params)

    private fun plainFn(
        name: String,
        returnType: KTypeRef = INT_REF,
        params: List<KValueParam> = emptyList(),
    ): KFunctionDecl = KFunctionDecl(name, returnType, valueParameters = params)

    private fun file(base: String, functions: List<KFunctionDecl>, pkg: String = PKG): KFileDecl =
        KFileDecl(pkg, "$base.kt", topLevelFunctions = functions, jvmFacadeInternalName = "${pkg.replace('.', '/')}/${base}Kt")

    private fun companionClass(ownerName: String, companionName: String): KClassDecl {
        val companion = KClassDecl(PKG, companionName, KDeclKind.OBJECT, isCompanion = true)
        return KClassDecl(PKG, ownerName, KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(companion))
    }

    @Test
    fun `two files declaring one extension name on different receivers produce one facade with both overloads`() {
        val genericFile = file(
            "Generic",
            listOf(extFn("body", CONSUMER_REF, params = listOf(KValueParam("x", INT_REF))), plainFn("genericOnly")),
        )
        val specificFile = file(
            "Specific",
            listOf(extFn("body", HTML_REF, returnType = INT_REF, params = listOf(KValueParam("x", STRING_REF))), plainFn("specificOnly")),
        )

        val result = KModule(listOf(genericFile, specificFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val bodyUnits = result.units.filter { it.unit.objectDef?.methods?.any { m -> m.name == "body" } == true }
        assertEquals(1, bodyUnits.size)
        assertEquals("Generic\$package", bodyUnits.single().unit.rootName)

        val bodyOverloads = bodyUnits.single().unit.objectDef!!.methods.filter { it.name == "body" }
        assertEquals(2, bodyOverloads.size)
        assertEquals(
            setOf(Scala3TypeRef(PKG, "Consumer"), Scala3TypeRef(PKG, "Html")),
            bodyOverloads.map { it.receiverParam?.type }.toSet(),
        )
    }

    @Test
    fun `each relocated overload keeps the JVM owner of the file it came from`() {
        val genericFile = file(
            "Generic",
            listOf(extFn("body", CONSUMER_REF, params = listOf(KValueParam("x", INT_REF))), plainFn("genericOnly")),
        )
        val specificFile = file(
            "Specific",
            listOf(extFn("body", HTML_REF, params = listOf(KValueParam("x", STRING_REF))), plainFn("specificOnly")),
        )

        val result = KModule(listOf(genericFile, specificFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val hostUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        val overloads = hostUnit.unit.objectDef!!.methods.filter { it.name == "body" }
        val htmlOverload = overloads.single { it.receiverParam?.type == Scala3TypeRef(PKG, "Html") }
        val consumerOverload = overloads.single { it.receiverParam?.type == Scala3TypeRef(PKG, "Consumer") }

        assertEquals("kettle/sample/SpecificKt", htmlOverload.jvmOwnerInternalName)
        assertEquals("kettle/sample/GenericKt", consumerOverload.jvmOwnerInternalName)
        assertTrue(htmlOverload.jvmOwnerIsStatic)
        assertTrue(consumerOverload.jvmOwnerIsStatic)
    }

    @Test
    fun `non-colliding members stay in their own facade`() {
        val genericFile = file(
            "Generic",
            listOf(extFn("body", CONSUMER_REF, params = listOf(KValueParam("x", INT_REF))), plainFn("genericOnly")),
        )
        val specificFile = file(
            "Specific",
            listOf(extFn("body", HTML_REF, params = listOf(KValueParam("x", STRING_REF))), plainFn("specificOnly")),
        )

        val result = KModule(listOf(genericFile, specificFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val specificUnit = result.units.single { it.unit.rootName == "Specific\$package" }
        assertEquals(listOf("specificOnly"), specificUnit.unit.objectDef!!.methods.map { it.name })

        val genericUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        assertTrue(genericUnit.unit.objectDef!!.methods.any { it.name == "genericOnly" })
    }

    @Test
    fun `a facade whose only member moved is dropped`() {
        val genericFile = file(
            "Generic",
            listOf(extFn("body", CONSUMER_REF, params = listOf(KValueParam("x", INT_REF))), plainFn("genericOnly")),
        )
        val specificFile = file("Specific", listOf(extFn("body", HTML_REF, params = listOf(KValueParam("x", STRING_REF)))))

        val result = KModule(listOf(genericFile, specificFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        assertTrue(result.units.none { it.unit.rootName == "Specific\$package" })
        val hostUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        assertEquals(2, hostUnit.unit.objectDef!!.methods.count { it.name == "body" })
    }

    @Test
    fun `same name in different packages is never merged`() {
        val genericFile = file("Generic", listOf(extFn("body", CONSUMER_REF, params = listOf(KValueParam("x", INT_REF)))))
        val otherFile = file("Specific", listOf(extFn("body", HTML_REF, params = listOf(KValueParam("x", STRING_REF)))), pkg = OTHER_PKG)

        val result = KModule(listOf(genericFile, otherFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val genericUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        assertEquals(1, genericUnit.unit.objectDef!!.methods.count { it.name == "body" })
        val otherUnit = result.units.single { it.unit.rootName == "Specific\$package" }
        assertEquals(1, otherUnit.unit.objectDef!!.methods.count { it.name == "body" })
    }

    @Test
    fun `default-argument overloads of a relocated function move with it and keep their own owner`() {
        val divParams = listOf(KValueParam("classes", STRING_REF, hasDefault = true), KValueParam("x", INT_REF))
        val genericFile = file("Generic", listOf(extFn("div", CONSUMER_REF, params = divParams)))
        val specificFile = file("Specific", listOf(extFn("div", HTML_REF, params = divParams)))

        val result = KModule(listOf(genericFile, specificFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val hostUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        val overloads = hostUnit.unit.objectDef!!.methods.filter { it.name == "div" }
        assertEquals(4, overloads.size)

        for (receiver in listOf(Scala3TypeRef(PKG, "Consumer"), Scala3TypeRef(PKG, "Html"))) {
            val receiverOverloads = overloads.filter { it.receiverParam?.type == receiver }
            assertEquals(2, receiverOverloads.size)
            assertTrue(receiverOverloads.any { it.defaultForward == null })
            assertTrue(receiverOverloads.any { it.defaultForward != null })
        }

        val htmlOverloads = overloads.filter { it.receiverParam?.type == Scala3TypeRef(PKG, "Html") }
        htmlOverloads.forEach { assertEquals("kettle/sample/SpecificKt", it.jvmOwnerInternalName) }
    }

    @Test
    fun `a cross-file pair with the same erased signature keeps one member and reports the other`() {
        val genericFile = file("Generic", listOf(plainFn("dup", params = listOf(KValueParam("x", INT_REF)))))
        val specificFile = file("Specific", listOf(plainFn("dup", params = listOf(KValueParam("x", INT_REF)))))

        val result = KModule(listOf(genericFile, specificFile)).map()

        val hostUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        assertEquals(1, hostUnit.unit.objectDef!!.methods.count { it.name == "dup" })

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        val rendered = collision.render()
        assertTrue(rendered.contains("dup"), "render was: $rendered")
        assertTrue(rendered.contains("Specific"), "render was: $rendered")
    }

    @Test
    fun `a name shared by a top-level property and a function across files is left in place and reported`() {
        val genericFile = KFileDecl(
            PKG,
            "Generic.kt",
            topLevelProperties = listOf(KPropertyDecl("tag", INT_REF)),
            jvmFacadeInternalName = "kettle/sample/GenericKt",
        )
        val specificFile = file("Specific", listOf(plainFn("tag", params = listOf(KValueParam("x", INT_REF)))))

        val result = KModule(listOf(genericFile, specificFile)).map()

        val genericUnit = result.units.single { it.unit.rootName == "Generic\$package" }
        assertTrue(genericUnit.unit.objectDef!!.values.any { it.name == "tag" })

        val specificUnit = result.units.single { it.unit.rootName == "Specific\$package" }
        assertTrue(specificUnit.unit.objectDef!!.methods.any { it.name == "tag" })

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertTrue(collision.render().contains("tag"), "render was: ${collision.render()}")
    }

    @Test
    fun `a single-file module is unchanged`() {
        val soloFile = file("Solo", listOf(plainFn("alpha"), plainFn("beta")))

        val result = KModule(listOf(soloFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val unit = result.units.single { it.unit.rootName == "Solo\$package" }
        assertEquals(setOf("alpha", "beta"), unit.unit.objectDef!!.methods.map { it.name }.toSet())
    }

    @Test
    fun `a cross-file factory group that also names a companion still becomes companion apply`() {
        val cfgFile = KFileDecl(PKG, "Cfg.kt", classes = listOf(companionClass("Cfg", "Default")))
        val cfgAFile = file("CfgA", listOf(plainFn("Cfg", returnType = CFG_REF, params = listOf(KValueParam("width", INT_REF)))))
        val cfgBFile = file("CfgB", listOf(plainFn("Cfg", returnType = CFG_REF, params = listOf(KValueParam("name", STRING_REF)))))

        val result = KModule(listOf(cfgFile, cfgAFile, cfgBFile)).map()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val cfgObjectDef = result.units.single { it.unit.fullName == "$PKG.Cfg" }.unit.objectDef!!
        val applies = cfgObjectDef.methods.filter { it.name == "apply" }
        assertEquals(2, applies.size)
        assertEquals(setOf("kettle/sample/CfgAKt", "kettle/sample/CfgBKt"), applies.map { it.jvmOwnerInternalName }.toSet())

        assertTrue(result.units.none { it.unit.rootName == "CfgA\$package" })
        assertTrue(result.units.none { it.unit.rootName == "CfgB\$package" })
    }
}
