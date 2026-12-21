package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.testing.shouldHaveDiagnosticContaining
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val SAMPLE = NES("kettle.sample")
private val PERCENT = KTypeRef(SAMPLE, NES("Percent"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
private val ON = KettleFeatures(valueClassAnyVal = true)

class AnyValMappingTest {
    private val sanity =
        KFunctionDecl(NES("sanity"), KTypeRef.INT, valueParameters = [KValueParam(NES("x"), KTypeRef.INT)])

    private fun percentClass(visibility: KVisibility = KVisibility.PUBLIC, functions: List<KFunctionDecl> = [],) =
        KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Percent"),
            shape = KPlainClass(isValueClass = true),
            functions = functions,
            properties = [KPropertyDecl(NES("value"), KTypeRef.INT, visibility = visibility)],
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.INT)],
        )

    private fun map(
        features: KettleFeatures,
        classes: List<KClassDecl> = [],
        vararg fns: KFunctionDecl
    ) = KModule(
        [KFileDecl(SAMPLE, NES("Lib.kt"), classes = classes, topLevelFunctions = fns.toList() + sanity)],
    ).mapped(features)

    private fun MappedModule.facadeMethods(): List<Scala3DefDef> = units
        .single {
            it.unit.objectDef
                ?.simpleName
                ?.toString()
                ?.endsWith("\$package") == true
        }.unit.objectDef
        .shouldNotBeNull()
        .methods

    private fun fn(
        name: String,
        returnType: KTypeRef = PERCENT,
        isSuspend: Boolean = false,
        params: List<KValueParam> = [KValueParam(NES("p"), PERCENT)],
        receiver: KValueParam? = null,
    ) = KFunctionDecl(
        NES(name),
        returnType,
        valueParameters = params,
        extensionReceiver = receiver,
        isSuspend = isSuspend,
    )

    @Test
    fun `a value class of a supported shape is an AnyVal class with a private constructor and no members`() {
        val result = map(ON, [percentClass()])
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single { it.unit.classDef?.simpleName == NES("Percent") }.unit
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.kind
            .shouldBeInstanceOf<Scala3AnyValClass>()
            .underlyingIsPrivate
            .shouldBeFalse()
        classDef.classParent shouldEqual Scala3TypeRef.ANY_VAL
        classDef.isAbstract.shouldBeFalse()
        classDef.constructorIsPrivate.shouldBeTrue()
        classDef.ctorParams.map { it.name to it.type } shouldEqual [NES("value") to Scala3TypeRef.INT]
        classDef.methods.shouldBeEmpty()
        classDef.values.shouldBeEmpty()
    }

    @Test
    fun `the companion apply returns the class erased to its underlying type`() {
        val unit = map(ON, [percentClass()]).units.single { it.unit.classDef?.simpleName == NES("Percent") }.unit
        val apply = unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.synthesis is Scala3ValueClassConstructor }
        apply.returnType.descriptor().toString() shouldEqual "I"
        apply.params.single().type shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `a private underlying property is flagged private`() {
        val unit = map(ON, [percentClass(visibility = KVisibility.PRIVATE)])
            .units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit
        unit.classDef
            .shouldNotBeNull()
            .kind
            .shouldBeInstanceOf<Scala3AnyValClass>()
            .underlyingIsPrivate
            .shouldBeTrue()
    }

    @Test
    fun `without the feature a value class stays abstract`() {
        val result = map(KettleFeatures.DEFAULT, [percentClass()])
        val classDef = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
        classDef.isAnyValClass.shouldBeFalse()
        classDef.isAbstract.shouldBeTrue()
    }

    @Test
    fun `a top-level function takes and returns the class erased and keeps the mangled host`() {
        val def = map(ON, [], fn("twice")).facadeMethods().single { it.name == NES("twice") }
        def.params
            .single()
            .type
            .descriptor()
            .toString() shouldEqual "I"
        def.returnType.descriptor().toString() shouldEqual "I"
        def.params
            .single()
            .type.dottedName
            .toString() shouldEqual "kettle.sample.Percent"
        def.valueClassMangledHost.shouldBeTrue()
        def.hasDirectBridge.shouldBeFalse()
    }

    @Test
    fun `a nullable, suspend, defaulted, vararg or member position is refused`() {
        val nullable = PERCENT.copy(isNullable = true)
        val result = map(
            ON,
            [
                KClassDecl(
                    packageName = SAMPLE,
                    simpleName = NES("Holder"),
                    shape = KPlainClass(),
                    functions = [fn("inClass")],
                ),
            ],
            fn("nullableReturn", returnType = nullable),
            fn("nullableParam", params = [KValueParam(NES("p"), nullable)]),
            fn("suspending", isSuspend = true),
            fn("defaulted", params = [KValueParam(NES("p"), PERCENT, hasDefault = true)]),
            fn(
                "spread",
                params = [
                    KValueParam(
                        NES("p"),
                        KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [PERCENT]),
                        varargElementType = PERCENT,
                    ),
                ],
            ),
        )
        for (name in listOf("nullableReturn", "nullableParam", "suspending", "defaulted", "spread", "inClass")) {
            result.diagnostics.shouldHaveDiagnosticContaining(name, "Scala AnyVal class")
        }
        result.facadeMethods().map { it.name.toString() } shouldEqual ["sanity"]
    }

    @Test
    fun `a member of the class other than the underlying property is refused with a diagnostic`() {
        val result = map(
            ON,
            [
                percentClass(
                    functions = [
                        fn("plus", params = [KValueParam(NES("o"), PERCENT)]), fn(
                            "toString",
                            returnType = KTypeRef.STRING,
                            params = [],
                        ),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldHaveDiagnosticContaining("kettle.sample.Percent.plus", "not supported yet")
        result.diagnostics shouldHaveSize 1
    }

    @Test
    fun `a value class with a supertype, a type parameter, a reference underlying or in the kotlin package keeps its representation`() {
        val withSupertype = PERCENT.copy(valueClassHasExtraSupertype = true)
        val stringBacked = KTypeRef(SAMPLE, NES("Name"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        val unsigned = KTypeRef(NES("kotlin"), NES("UInt"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
        val nested = KTypeRef(SAMPLE, NES("Outer.Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
        val result = map(
            ON,
            [],
            fn("a", returnType = withSupertype, params = [KValueParam(NES("p"), withSupertype)]),
            fn("b", returnType = stringBacked, params = [KValueParam(NES("p"), stringBacked)]),
            fn("c", returnType = unsigned, params = [KValueParam(NES("p"), unsigned)]),
            fn("d", returnType = nested, params = [KValueParam(NES("p"), nested)]),
        )
        result.diagnostics.shouldBeEmpty()
        result.facadeMethods().filter { it.name != NES("sanity") }.forEach { it.erasesAnyVal().shouldBeFalse() }
    }
}
