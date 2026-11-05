package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val OTHER_PKG = NES("kettle.other")
private val CONSUMER_REF = KTypeRef(PKG, NES("Consumer"))
private val HTML_REF = KTypeRef(PKG, NES("Html"))
private val CFG_REF = KTypeRef(PKG, NES("Cfg"))

/**
 * Scala 3 keeps only one of two same-named toplevel definitions that arrive in separate `$package` units,
 * so every overload of a name declared by several files of one package must be emitted from one facade;
 * non-colliding names stay put.
 */
class CrossFileToplevelMergeTest {
    private fun extFn(
        name: String,
        receiver: KTypeRef,
        returnType: KTypeRef = KTypeRef.INT,
        params: List<KValueParam> = [],
    ): KFunctionDecl = KFunctionDecl(
        NES(name),
        returnType,
        extensionReceiver = KValueParam(NES("self"), receiver),
        valueParameters = params,
    )

    private fun plainFn(
        name: String,
        returnType: KTypeRef = KTypeRef.INT,
        params: List<KValueParam> = [],
    ): KFunctionDecl = KFunctionDecl(NES(name), returnType, valueParameters = params)

    private fun file(
        base: String,
        functions: List<KFunctionDecl>,
        pkg: NonEmptyString = PKG
    ): KFileDecl = KFileDecl(
        pkg,
        NES("$base.kt"),
        topLevelFunctions = functions,
        jvmFacadeInternalName = NES("${pkg.toString().replace('.', '/')}/${base}Kt"),
    )

    private fun propertyFile(
        base: String,
        properties: List<KPropertyDecl>,
        functions: List<KFunctionDecl> = []
    ): KFileDecl = KFileDecl(
        PKG,
        NES("$base.kt"),
        topLevelFunctions = functions,
        topLevelProperties = properties,
        jvmFacadeInternalName = NES("kettle/sample/${base}Kt"),
    )

    private fun companionClass(ownerName: String, companionName: String): KClassDecl {
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = NES(companionName),
                shape = KObject(isCompanion = true),
            )
        return KClassDecl(
            packageName = PKG,
            simpleName = NES(ownerName),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )
    }

    @Test
    fun `two files declaring one extension name on different receivers produce one facade with both overloads`() {
        val genericFile = file(
            "Generic",
            [
                extFn(
                    "body",
                    CONSUMER_REF,
                    params = [KValueParam(NES("x"), KTypeRef.INT)],
                ), plainFn("genericOnly"),
            ],
        )
        val specificFile = file(
            "Specific",
            [
                extFn(
                    "body",
                    HTML_REF,
                    returnType = KTypeRef.INT,
                    params = [KValueParam(NES("x"), KTypeRef.STRING)],
                ),
                plainFn("specificOnly"),
            ],
        )

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val bodyUnits = result.units.filter {
            it.unit.objectDef
                ?.methods
                ?.any { m -> m.name == NES("body") } == true
        }
        assertEquals(1, bodyUnits.size)
        assertEquals(NES("Generic\$package"), bodyUnits.single().unit.rootName)

        val bodyOverloads = bodyUnits
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name == NES("body") }
        assertEquals(2, bodyOverloads.size)
        assertEquals(
            setOf(Scala3TypeRef(PKG, NES("Consumer")), Scala3TypeRef(PKG, NES("Html"))),
            bodyOverloads.map { it.receiverParam?.type }.toSet(),
        )
    }

    @Test
    fun `each relocated overload keeps the JVM owner of the file it came from`() {
        val genericFile = file(
            "Generic",
            [
                extFn(
                    "body",
                    CONSUMER_REF,
                    params = [KValueParam(NES("x"), KTypeRef.INT)],
                ), plainFn("genericOnly"),
            ],
        )
        val specificFile = file(
            "Specific",
            [
                extFn(
                    "body",
                    HTML_REF,
                    params = [KValueParam(NES("x"), KTypeRef.STRING)],
                ), plainFn("specificOnly"),
            ],
        )

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val hostUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        val overloads = hostUnit.unit.objectDef!!
            .methods
            .filter { it.name == NES("body") }
        val htmlOverload = overloads.single { it.receiverParam?.type == Scala3TypeRef(PKG, NES("Html")) }
        val consumerOverload = overloads.single {
            it.receiverParam?.type ==
                Scala3TypeRef(PKG, NES("Consumer"))
        }

        assertEquals(NES("kettle/sample/SpecificKt"), htmlOverload.jvmOwnerInternalName)
        assertEquals(NES("kettle/sample/GenericKt"), consumerOverload.jvmOwnerInternalName)
        assertTrue(htmlOverload.jvmOwnerIsStatic)
        assertTrue(consumerOverload.jvmOwnerIsStatic)
    }

    @Test
    fun `non-colliding members stay in their own facade`() {
        val genericFile = file(
            "Generic",
            [
                extFn(
                    "body",
                    CONSUMER_REF,
                    params = [KValueParam(NES("x"), KTypeRef.INT)],
                ), plainFn("genericOnly"),
            ],
        )
        val specificFile = file(
            "Specific",
            [
                extFn(
                    "body",
                    HTML_REF,
                    params = [KValueParam(NES("x"), KTypeRef.STRING)],
                ), plainFn("specificOnly"),
            ],
        )

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val specificUnit = result.units.single { it.unit.rootName == NES("Specific\$package") }
        assertEquals(
            listOf("specificOnly"),
            specificUnit.unit.objectDef!!
                .methods
                .map { it.name.toString() },
        )

        val genericUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        assertTrue(
            genericUnit.unit.objectDef!!
                .methods
                .any { it.name == NES("genericOnly") },
        )
    }

    @Test
    fun `a facade whose only member moved is dropped`() {
        val genericFile = file(
            "Generic",
            [
                extFn(
                    "body",
                    CONSUMER_REF,
                    params = [KValueParam(NES("x"), KTypeRef.INT)],
                ), plainFn("genericOnly"),
            ],
        )
        val specificFile =
            file("Specific", [extFn("body", HTML_REF, params = [KValueParam(NES("x"), KTypeRef.STRING)])])

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        assertTrue(result.units.none { it.unit.rootName == NES("Specific\$package") })
        val hostUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        assertEquals(
            2,
            hostUnit.unit.objectDef!!
                .methods
                .count { it.name == NES("body") },
        )
    }

    @Test
    fun `same name in different packages is never merged`() {
        val genericFile =
            file("Generic", [extFn("body", CONSUMER_REF, params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val otherFile = file(
            "Specific",
            [extFn("body", HTML_REF, params = [KValueParam(NES("x"), KTypeRef.STRING)])],
            pkg = OTHER_PKG,
        )

        val result = KModule([genericFile, otherFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val genericUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        assertEquals(
            1,
            genericUnit.unit.objectDef!!
                .methods
                .count { it.name == NES("body") },
        )
        val otherUnit = result.units.single { it.unit.rootName == NES("Specific\$package") }
        assertEquals(
            1,
            otherUnit.unit.objectDef!!
                .methods
                .count { it.name == NES("body") },
        )
    }

    @Test
    fun `default-argument overloads of a relocated function move with it and keep their own owner`() {
        val divParams = [
            KValueParam(
                NES("classes"),
                KTypeRef.STRING,
                hasDefault = true,
            ), KValueParam(NES("x"), KTypeRef.INT),
        ]
        val genericFile = file("Generic", [extFn("div", CONSUMER_REF, params = divParams)])
        val specificFile = file("Specific", [extFn("div", HTML_REF, params = divParams)])

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val hostUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        val overloads = hostUnit.unit.objectDef!!
            .methods
            .filter { it.name == NES("div") }
        assertEquals(4, overloads.size)

        for (receiver in [Scala3TypeRef(PKG, NES("Consumer")), Scala3TypeRef(PKG, NES("Html"))]) {
            val receiverOverloads = overloads.filter { it.receiverParam?.type == receiver }
            assertEquals(2, receiverOverloads.size)
            assertTrue(receiverOverloads.any { it.synthesis !is Scala3DefaultForward })
            assertTrue(receiverOverloads.any { it.synthesis is Scala3DefaultForward })
        }

        val htmlOverloads = overloads.filter { it.receiverParam?.type == Scala3TypeRef(PKG, NES("Html")) }
        htmlOverloads.forEach { assertEquals(NES("kettle/sample/SpecificKt"), it.jvmOwnerInternalName) }
    }

    @Test
    fun `a cross-file pair with the same erased signature keeps one member and reports the other`() {
        val genericFile = file("Generic", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val specificFile = file("Specific", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()

        val hostUnit = result.units.single { it.unit.rootName == NES("Generic\$package") }
        assertEquals(
            1,
            hostUnit.unit.objectDef!!
                .methods
                .count { it.name == NES("dup") },
        )

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        val rendered = collision.render()
        assertTrue(rendered.contains("dup"), "render was: $rendered")
        assertTrue(rendered.contains("Specific"), "render was: $rendered")
    }

    @Test
    fun `a property and a differently-aritied function sharing a name across files merge into one facade`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile = file("Specific", [plainFn("tag", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")
        assertTrue(result.units.none { it.unit.rootName == NES("Specific\$package") })

        val host = result.units
            .single { it.unit.rootName == NES("Generic\$package") }
            .unit.objectDef!!
        assertEquals(listOf("tag"), host.values.map { it.name.toString() })
        assertEquals(
            NES("kettle/sample/SpecificKt"),
            host.methods.single { it.name == NES("tag") }.jvmOwnerInternalName,
        )
    }

    @Test
    fun `a property moves into the function's facade when that file sorts first and keeps its own JVM owner`() {
        val alphaFile =
            file("Alpha", listOf(plainFn("tag", params = listOf(KValueParam(NES("x"), KTypeRef.INT)))))
        val betaFile = propertyFile("Beta", listOf(KPropertyDecl(NES("tag"), KTypeRef.INT)))

        val result = KModule(listOf(alphaFile, betaFile)).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")
        assertTrue(result.units.none { it.unit.rootName == NES("Beta\$package") })

        val host = result.units
            .single { it.unit.rootName == NES("Alpha\$package") }
            .unit.objectDef!!
        assertEquals(
            NES("kettle/sample/BetaKt"),
            host.values.single { it.name == NES("tag") }.jvmOwnerInternalName,
        )
        assertEquals(
            NES("kettle/sample/AlphaKt"),
            host.methods.single { it.name == NES("tag") }.jvmOwnerInternalName,
        )
    }

    @Test
    fun `a mutable property merges the same way and stays mutable`() {
        val alphaFile =
            file("Alpha", listOf(plainFn("count", params = listOf(KValueParam(NES("step"), KTypeRef.INT)))))
        val betaFile =
            propertyFile("Beta", listOf(KPropertyDecl(NES("count"), KTypeRef.INT, isMutable = true)))

        val result = KModule(listOf(alphaFile, betaFile)).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val host = result.units
            .single { it.unit.rootName == NES("Alpha\$package") }
            .unit.objectDef!!
        val countValue = host.values.single { it.name == NES("count") }
        assertTrue(countValue.isMutable)
        assertEquals(NES("kettle/sample/BetaKt"), countValue.jvmOwnerInternalName)
        assertTrue(host.methods.any { it.name == NES("count") })
    }

    @Test
    fun `a zero-argument function sharing a property's name is skipped with a located diagnostic and the property is kept`() {
        for ((propertyBase, functionBase) in ["Generic" to "Specific", "Beta" to "Alpha"]) {
            val result = KModule(
                [
                    propertyFile(propertyBase, [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
                    file(functionBase, [plainFn("tag"), plainFn("other")]),
                ],
            ).mapped()
            assertTrue(
                result.units.none {
                    it.unit.objectDef?.methods?.any { m ->
                        m.name == NES("tag")
                    } == true
                },
                "$functionBase: ${result.units}",
            )
            assertEquals(
                1,
                result.units.count {
                    it.unit.objectDef
                        ?.values
                        ?.any { v -> v.name == NES("tag") } == true
                },
            )
            val rendered = result.unsupported
                .single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
                .render()
            assertTrue(rendered.contains("$functionBase\$package.tag"), "render was: $rendered")
            assertTrue(rendered.contains("tag()"), "render was: $rendered")
            assertFalse(rendered.contains("val and a def"), "render was: $rendered")
        }
    }

    @Test
    fun `a defaulted function keeps its full-arity overload and skips only its zero-argument default overload`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile =
            file(
                "Specific",
                [plainFn("tag", params = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)])],
            )

        val result = KModule([genericFile, specificFile]).mapped()

        val host = result.units
            .single { it.unit.rootName == NES("Generic\$package") }
            .unit.objectDef!!
        assertEquals(listOf("tag"), host.values.map { it.name.toString() })
        val tagOverloads = host.methods.filter { it.name == NES("tag") }
        assertEquals(1, tagOverloads.size)
        assertEquals(1, tagOverloads.single().params.size)
        assertTrue(tagOverloads.single().synthesis !is Scala3DefaultForward)
        assertEquals(1, result.unsupported.count { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION })
    }

    @Test
    fun `a single-file module is unchanged`() {
        val soloFile = file("Solo", [plainFn("alpha"), plainFn("beta")])

        val result = KModule([soloFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val unit = result.units.single { it.unit.rootName == NES("Solo\$package") }
        assertEquals(
            setOf("alpha", "beta"),
            unit.unit.objectDef!!
                .methods
                .map { it.name.toString() }
                .toSet(),
        )
    }

    @Test
    fun `a cross-file factory group that also names a companion still becomes companion apply`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val cfgAFile =
            file(
                "CfgA",
                [plainFn("Cfg", returnType = CFG_REF, params = [KValueParam(NES("width"), KTypeRef.INT)])],
            )
        val cfgBFile =
            file(
                "CfgB",
                [plainFn("Cfg", returnType = CFG_REF, params = [KValueParam(NES("name"), KTypeRef.STRING)])],
            )

        val result = KModule([cfgFile, cfgAFile, cfgBFile]).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected diagnostics: ${result.unsupported}")

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef!!
        val applies = cfgObjectDef.methods.filter { it.name == NES("apply") }
        assertEquals(2, applies.size)
        assertEquals(
            setOf(NES("kettle/sample/CfgAKt"), NES("kettle/sample/CfgBKt")),
            applies.map { it.jvmOwnerInternalName }.toSet(),
        )

        assertTrue(result.units.none { it.unit.rootName == NES("CfgA\$package") })
        assertTrue(result.units.none { it.unit.rootName == NES("CfgB\$package") })
    }

    @Test
    fun `two files declaring one top-level property name keep both properties and report the later file's copy`() {
        val result = KModule(
            [
                propertyFile("Alpha", [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
                propertyFile("Beta", [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
            ],
        ).mapped()

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("property"), collision.declarationKind)
        assertEquals(NES("$PKG.Beta\$package.tag"), collision.declarationName)
        assertEquals(NES("Beta.kt"), collision.location.fileName)
        assertTrue(
            collision.reason.contains("is declared as a top-level property in more than one file of package $PKG"),
            "reason was: ${collision.reason}",
        )

        for (base in ["Alpha", "Beta"]) {
            val facade = result.units
                .single { it.unit.rootName == NES("$base\$package") }
                .unit.objectDef!!
            assertEquals(listOf("tag"), facade.values.map { it.name.toString() }, base)
        }
    }

    /**
     * Once two files declare the property, every later-sorting contributor is reported, a same-named function's
     * file included, and the name is left split: nothing is moved into the first facade.
     */
    @Test
    fun `a property declared in two files leaves a same-named function in its own facade and reports every later file`() {
        val result = KModule(
            [
                propertyFile("Alpha", [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
                propertyFile("Beta", [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
                file("Gamma", [plainFn("tag", params = [KValueParam(NES("x"), KTypeRef.INT)])]),
            ],
        ).mapped()

        val collisions = result.unsupported.filter { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(2, collisions.size, "diagnostics: ${result.unsupported}")
        assertTrue(collisions.all { it.declarationKind == NES("property") }, "diagnostics: $collisions")
        assertEquals(
            setOf(NES("$PKG.Beta\$package.tag"), NES("$PKG.Gamma\$package.tag")),
            collisions.map { it.declarationName }.toSet(),
        )
        assertEquals(
            setOf(NES("Beta.kt"), NES("Gamma.kt")),
            collisions
                .map {
                    it.location.fileName
                }.toSet(),
        )

        fun facade(base: String) = result.units
            .single { it.unit.rootName == NES("$base\$package") }
            .unit.objectDef!!
        assertEquals(1, facade("Gamma").methods.count { it.name == NES("tag") })
        assertTrue(facade("Alpha").methods.none { it.name == NES("tag") })
        for (base in ["Alpha", "Beta"]) {
            assertEquals(listOf("tag"), facade(base).values.map { it.name.toString() }, base)
        }
    }

    @Test
    fun `a skipped zero-argument function is reported under its facade's qualified name`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile = file("Specific", [plainFn("tag"), plainFn("other")])

        val result = KModule([genericFile, specificFile]).mapped()

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("function"), collision.declarationKind)
        assertEquals(NES("$PKG.Specific\$package.tag"), collision.declarationName)
    }

    @Test
    fun `a skipped same-signature cross-file copy is reported under its origin facade's qualified name`() {
        val genericFile = file("Generic", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val specificFile = file("Specific", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("function"), collision.declarationKind)
        assertEquals(NES("$PKG.Specific\$package.dup"), collision.declarationName)
    }
}
