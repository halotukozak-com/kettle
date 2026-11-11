package dev.kettle.mapper

import dev.kettle.mapper.testing.shouldDeclareMethodNamed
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
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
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
        pkg: NonEmptyString = PKG,
    ): KFileDecl = KFileDecl(
        pkg,
        NES("$base.kt"),
        topLevelFunctions = functions,
        jvmFacadeInternalName = NES("${pkg.toString().replace('.', '/')}/${base}Kt"),
    )

    private fun propertyFile(
        base: String,
        properties: List<KPropertyDecl>,
        functions: List<KFunctionDecl> = [],
    ): KFileDecl = KFileDecl(
        PKG,
        NES("$base.kt"),
        topLevelFunctions = functions,
        topLevelProperties = properties,
        jvmFacadeInternalName = NES("kettle/sample/${base}Kt"),
    )

    private fun companionClass(ownerName: String, companionName: String): KClassDecl {
        val companion = KClassDecl(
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
                ),
                plainFn("genericOnly"),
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
        result.unsupported.shouldBeEmpty()

        val bodyUnits = result.units.filter {
            it.unit.objectDef
                ?.methods
                ?.any { m -> m.name == NES("body") } == true
        }
        bodyUnits shouldHaveSize 1
        bodyUnits.single().unit.rootName shouldBe NES($$"Generic$package")

        val bodyOverloads = bodyUnits
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .filter { it.name == NES("body") }
        bodyOverloads shouldHaveSize 2
        bodyOverloads.map { it.receiverParam?.type }.toSet() shouldBe
            setOf(Scala3TypeRef(PKG, NES("Consumer")), Scala3TypeRef(PKG, NES("Html")))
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
                ),
                plainFn("genericOnly"),
            ],
        )
        val specificFile = file(
            "Specific",
            [
                extFn(
                    "body",
                    HTML_REF,
                    params = [KValueParam(NES("x"), KTypeRef.STRING)],
                ),
                plainFn("specificOnly"),
            ],
        )

        val result = KModule([genericFile, specificFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val hostUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        val overloads = hostUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .filter { it.name == NES("body") }
        val htmlOverload = overloads.single { it.receiverParam?.type == Scala3TypeRef(PKG, NES("Html")) }
        val consumerOverload = overloads.single {
            it.receiverParam?.type == Scala3TypeRef(PKG, NES("Consumer"))
        }

        htmlOverload.jvmOwnerInternalName shouldBe NES("kettle/sample/SpecificKt")
        consumerOverload.jvmOwnerInternalName shouldBe NES("kettle/sample/GenericKt")
        htmlOverload.jvmOwnerIsStatic.shouldBeTrue()
        consumerOverload.jvmOwnerIsStatic.shouldBeTrue()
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
                ),
                plainFn("genericOnly"),
            ],
        )
        val specificFile = file(
            "Specific",
            [
                extFn(
                    "body",
                    HTML_REF,
                    params = [KValueParam(NES("x"), KTypeRef.STRING)],
                ),
                plainFn("specificOnly"),
            ],
        )

        val result = KModule([genericFile, specificFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val specificUnit = result.units.single { it.unit.rootName == NES($$"Specific$package") }
        specificUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldBe listOf("specificOnly")

        val genericUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        genericUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("genericOnly") }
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
                ),
                plainFn("genericOnly"),
            ],
        )
        val specificFile =
            file("Specific", [extFn("body", HTML_REF, params = [KValueParam(NES("x"), KTypeRef.STRING)])])

        val result = KModule([genericFile, specificFile]).mapped()
        result.unsupported.shouldBeEmpty()

        result.units.filter { it.unit.rootName == NES($$"Specific$package") }.shouldBeEmpty()
        val hostUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        hostUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .count { it.name == NES("body") } shouldBe 2
    }

    @Test
    fun `same name in different packages is never merged`() {
        val genericFile = file("Generic", [extFn("body", CONSUMER_REF, params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val otherFile = file(
            "Specific",
            [extFn("body", HTML_REF, params = [KValueParam(NES("x"), KTypeRef.STRING)])],
            pkg = OTHER_PKG,
        )

        val result = KModule([genericFile, otherFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val genericUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        genericUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .count { it.name == NES("body") } shouldBe 1
        val otherUnit = result.units.single { it.unit.rootName == NES($$"Specific$package") }
        otherUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .count { it.name == NES("body") } shouldBe 1
    }

    @Test
    fun `default-argument overloads of a relocated function move with it and keep their own owner`() {
        val divParams = [
            KValueParam(
                NES("classes"),
                KTypeRef.STRING,
                hasDefault = true,
            ),
            KValueParam(NES("x"), KTypeRef.INT),
        ]
        val genericFile = file("Generic", [extFn("div", CONSUMER_REF, params = divParams)])
        val specificFile = file("Specific", [extFn("div", HTML_REF, params = divParams)])

        val result = KModule([genericFile, specificFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val hostUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        val overloads = hostUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .filter { it.name == NES("div") }
        overloads shouldHaveSize 4

        listOf(Scala3TypeRef(PKG, NES("Consumer")), Scala3TypeRef(PKG, NES("Html"))).forAll { receiver ->
            val receiverOverloads = overloads.filter { it.receiverParam?.type == receiver }
            receiverOverloads shouldHaveSize 2
            receiverOverloads.shouldExist { it.synthesis !is Scala3DefaultForward }
            receiverOverloads.shouldExist { it.synthesis is Scala3DefaultForward }
        }

        val htmlOverloads = overloads.filter { it.receiverParam?.type == Scala3TypeRef(PKG, NES("Html")) }
        htmlOverloads.forAll { it.jvmOwnerInternalName shouldBe NES("kettle/sample/SpecificKt") }
    }

    @Test
    fun `a cross-file pair with the same erased signature keeps one member and reports the other`() {
        val genericFile = file("Generic", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val specificFile = file("Specific", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()

        val hostUnit = result.units.single { it.unit.rootName == NES($$"Generic$package") }
        hostUnit.unit.objectDef.shouldNotBeNull()
            .methods
            .count { it.name == NES("dup") } shouldBe 1

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        val rendered = collision.render()
        rendered shouldContain "dup"
        rendered shouldContain "Specific"
    }

    @Test
    fun `a property and a differently-aritied function sharing a name across files merge into one facade`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile = file("Specific", [plainFn("tag", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()
        result.unsupported.shouldBeEmpty()
        result.units.filter { it.unit.rootName == NES($$"Specific$package") }.shouldBeEmpty()

        val host = result.units
            .single { it.unit.rootName == NES($$"Generic$package") }
            .unit.objectDef.shouldNotBeNull()
        host.values.map { it.name.toString() } shouldBe listOf("tag")
        host.methods.single { it.name == NES("tag") }.jvmOwnerInternalName shouldBe NES("kettle/sample/SpecificKt")
    }

    @Test
    fun `a property moves into the function's facade when that file sorts first and keeps its own JVM owner`() {
        val alphaFile = file("Alpha", listOf(plainFn("tag", params = listOf(KValueParam(NES("x"), KTypeRef.INT)))))
        val betaFile = propertyFile("Beta", listOf(KPropertyDecl(NES("tag"), KTypeRef.INT)))

        val result = KModule(listOf(alphaFile, betaFile)).mapped()
        result.unsupported.shouldBeEmpty()
        result.units.filter { it.unit.rootName == NES($$"Beta$package") }.shouldBeEmpty()

        val host = result.units
            .single { it.unit.rootName == NES($$"Alpha$package") }
            .unit.objectDef.shouldNotBeNull()
        host.values.single { it.name == NES("tag") }.jvmOwnerInternalName shouldBe NES("kettle/sample/BetaKt")
        host.methods.single { it.name == NES("tag") }.jvmOwnerInternalName shouldBe NES("kettle/sample/AlphaKt")
    }

    @Test
    fun `a mutable property merges the same way and stays mutable`() {
        val alphaFile = file("Alpha", listOf(plainFn("count", params = listOf(KValueParam(NES("step"), KTypeRef.INT)))))
        val betaFile = propertyFile("Beta", listOf(KPropertyDecl(NES("count"), KTypeRef.INT, isMutable = true)))

        val result = KModule(listOf(alphaFile, betaFile)).mapped()
        result.unsupported.shouldBeEmpty()

        val host = result.units
            .single { it.unit.rootName == NES($$"Alpha$package") }
            .unit.objectDef.shouldNotBeNull()
        val countValue = host.values.single { it.name == NES("count") }
        countValue.isMutable.shouldBeTrue()
        countValue.jvmOwnerInternalName shouldBe NES("kettle/sample/BetaKt")
        host.methods shouldDeclareMethodNamed NES("count")
    }

    @Test
    fun `a zero-argument function sharing a property's name is skipped with a located diagnostic and the property is kept`() {
        for ([propertyBase, functionBase] in ["Generic" to "Specific", "Beta" to "Alpha"]) {
            val result = KModule(
                [
                    propertyFile(propertyBase, [KPropertyDecl(NES("tag"), KTypeRef.INT)]),
                    file(functionBase, [plainFn("tag"), plainFn("other")]),
                ],
            ).mapped()
            withClue(functionBase) {
                result.units
                    .filter { it.unit.objectDef?.methods.orEmpty().any { m -> m.name == NES("tag") } }
                    .shouldBeEmpty()
            }
            result.units.count {
                it.unit.objectDef?.values.orEmpty().any { v -> v.name == NES("tag") }
                } shouldBe
                1
            val rendered = result.unsupported
                .single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
                .render()
            rendered shouldContain $$"$$functionBase$package.tag"
            rendered shouldContain "tag()"
            rendered shouldNotContain "val and a def"
        }
    }

    @Test
    fun `a defaulted function keeps its full-arity overload and skips only its zero-argument default overload`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile = file(
            "Specific",
            [plainFn("tag", params = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)])],
        )

        val result = KModule([genericFile, specificFile]).mapped()

        val host = result.units
            .single { it.unit.rootName == NES($$"Generic$package") }
            .unit.objectDef.shouldNotBeNull()
        host.values.map { it.name.toString() } shouldBe listOf("tag")
        val tagOverloads = host.methods.filter { it.name == NES("tag") }
        tagOverloads shouldHaveSize 1
        tagOverloads.single().params shouldHaveSize 1
        (tagOverloads.single().synthesis is Scala3DefaultForward).shouldBeFalse()
        result.unsupported.count { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION } shouldBe 1
    }

    @Test
    fun `a single-file module is unchanged`() {
        val soloFile = file("Solo", [plainFn("alpha"), plainFn("beta")])

        val result = KModule([soloFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val unit = result.units.single { it.unit.rootName == NES($$"Solo$package") }
        unit.unit.objectDef.shouldNotBeNull()
            .methods
            .map { it.name.toString() }
            .toSet() shouldBe setOf("alpha", "beta")
    }

    @Test
    fun `a cross-file factory group that also names a companion still becomes companion apply`() {
        val cfgFile = KFileDecl(PKG, NES("Cfg.kt"), classes = [companionClass("Cfg", "Default")])
        val cfgAFile = file(
            "CfgA",
            [plainFn("Cfg", returnType = CFG_REF, params = [KValueParam(NES("width"), KTypeRef.INT)])],
        )
        val cfgBFile = file(
            "CfgB",
            [plainFn("Cfg", returnType = CFG_REF, params = [KValueParam(NES("name"), KTypeRef.STRING)])],
        )

        val result = KModule([cfgFile, cfgAFile, cfgBFile]).mapped()
        result.unsupported.shouldBeEmpty()

        val cfgObjectDef = result.units
            .single { it.unit.fullName == NES("$PKG.Cfg") }
            .unit.objectDef.shouldNotBeNull()
        val applies = cfgObjectDef.methods.filter { it.name == NES("apply") }
        applies shouldHaveSize 2
        applies.map { it.jvmOwnerInternalName }.toSet() shouldBe
            setOf(NES("kettle/sample/CfgAKt"), NES("kettle/sample/CfgBKt"))

        result.units.filter { it.unit.rootName == NES($$"CfgA$package") }.shouldBeEmpty()
        result.units.filter { it.unit.rootName == NES($$"CfgB$package") }.shouldBeEmpty()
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
        collision.declarationKind shouldBe NES("property")
        collision.declarationName shouldBe NES($$"$$PKG.Beta$package.tag")
        collision.location.fileName shouldBe NES("Beta.kt")
        collision.reason.toString() shouldContain
            "is declared as a top-level property in more than one file of package $PKG"

        listOf("Alpha", "Beta").forAll { base ->
            val facade = result.units
                .single { it.unit.rootName == NES($$"$$base$package") }
                .unit.objectDef.shouldNotBeNull()
            facade.values.map { it.name.toString() } shouldBe listOf("tag")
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
        withClue("diagnostics: ${result.unsupported}") {
            collisions shouldHaveSize 2
        }
        collisions.filterNot { it.declarationKind == NES("property") }.shouldBeEmpty()
        collisions.map { it.declarationName }.toSet() shouldBe
            setOf(NES($$"$$PKG.Beta$package.tag"), NES($$"$$PKG.Gamma$package.tag"))
        collisions.map { it.location.fileName }.toSet() shouldBe setOf(NES("Beta.kt"), NES("Gamma.kt"))

        fun facade(base: String) = result.units
            .single { it.unit.rootName == NES($$"$$base$package") }
            .unit.objectDef.shouldNotBeNull()
        facade("Gamma").methods.count { it.name == NES("tag") } shouldBe 1
        facade("Alpha").methods.filter { it.name == NES("tag") }.shouldBeEmpty()
        listOf("Alpha", "Beta").forAll { base ->
            facade(base).values.map { it.name.toString() } shouldBe listOf("tag")
        }
    }

    @Test
    fun `a skipped zero-argument function is reported under its facade's qualified name`() {
        val genericFile = propertyFile("Generic", [KPropertyDecl(NES("tag"), KTypeRef.INT)])
        val specificFile = file("Specific", [plainFn("tag"), plainFn("other")])

        val result = KModule([genericFile, specificFile]).mapped()

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        collision.declarationKind shouldBe NES("function")
        collision.declarationName shouldBe NES($$"$$PKG.Specific$package.tag")
    }

    @Test
    fun `a skipped same-signature cross-file copy is reported under its origin facade's qualified name`() {
        val genericFile = file("Generic", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])
        val specificFile = file("Specific", [plainFn("dup", params = [KValueParam(NES("x"), KTypeRef.INT)])])

        val result = KModule([genericFile, specificFile]).mapped()

        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        collision.declarationKind shouldBe NES("function")
        collision.declarationName shouldBe NES($$"$$PKG.Specific$package.dup")
    }
}
