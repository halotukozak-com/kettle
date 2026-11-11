package dev.kettle.mapper

import dev.kettle.mapper.support.fileWith
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.testing.shouldBeLocatedAt
import dev.kettle.model.testing.shouldHaveConstruct
import dev.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

private val PKG = NES("com.x")

/**
 * Proves that every mapper refusal path (each `refuse(...)` call site) yields a categorised, located
 * [dev.kettle.model.intermediate.UnsupportedFeature] — not a bare string — and that the supported
 * declarations in the same module still map even when a sibling declaration is refused. This is the "skip
 * with warning, never abort the module" contract at the mapper-unit level.
 *
 * This does NOT prove anything about real Kotlin source, real IR-derived locations, or real TASTY/scalac
 * output — [UnsupportedFeatureSkipAcceptanceTest][dev.kettle.plugin.UnsupportedFeatureSkipAcceptanceTest]
 * covers that.
 */
class UnsupportedFeatureRegistryTest {
    // A function's own type parameters are representable -- mapFunction reuses mapTypeParam, matching the
    // DEFDEF-level TYPEPARAM shape.
    @Test
    fun `a function with its own type parameters now maps, not refused`() {
        val fn = KFunctionDecl(
            NES("render"),
            KTypeRef.typeParameter(NES("T")),
            typeParameters = [KTypeParam(NES("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.unsupported.shouldBeEmpty()
    }

    @Test
    fun `an ordinary applied generic parameter type now maps, not refused`() {
        // Scala3TreePickler.appliedType() emits APPLIEDtpt for an ordinary applied type.
        val listOfInt = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.INT])
        val fn = KFunctionDecl(NES("things"), listOfInt)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.unsupported.shouldBeEmpty()
    }

    // An ordinary dotted nested-class reference (Either.Left) is representable -- it maps to an
    // owner-qualified Scala3TypeRef via Scala3TypeMapping.ownerQualified. Only a dot chain with a
    // non-identifier segment stays refused as NESTED_TYPE_REFERENCE.
    @Test
    fun `a nested-class type reference with a non-identifier segment is refused as NESTED_TYPE_REFERENCE`() {
        val nestedType = KTypeRef(PKG, NES("Either.9Left"))
        val prop = KPropertyDecl(NES("thing"), nestedType)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            properties = [prop],
        )
        val result = fileWith(PKG, decl).mapped()
        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.NESTED_TYPE_REFERENCE
    }

    // A nested public non-companion CLASS/INTERFACE is not refused -- it becomes a nestedClasses entry of
    // the outer's companion (NestedClassMappingTest covers this). Only a nested OBJECT/ENUM_CLASS
    // is still refused as NESTED_CLASS.
    @Test
    fun `a nested non-companion is refused as NESTED_CLASS`() {
        val nested = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KObject(),
            superClass = KTypeRef.ANY,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [nested],
        )
        val result = fileWith(PKG, decl).mapped()
        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.NESTED_CLASS
    }

    @Test
    fun `a declaration in the default package is refused as UNNAMED_PACKAGE`() {
        val topFun = KFunctionDecl(NES("topFun"), KTypeRef.INT)
        val module = KModule([KFileDecl(null, NES("Tops.kt"), topLevelFunctions = [topFun])])
        val result = module.mapped()
        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.UNNAMED_PACKAGE
    }

    @Test
    fun `the refused declaration is skipped and its supported sibling still maps`() {
        val ok = KFunctionDecl(NES("ok"), KTypeRef.INT)
        val bad = KFunctionDecl(NES("bad"), KTypeRef(PKG, NES("Outer.9Inner")))
        val module = KModule([KFileDecl(PKG, NES("Fixture.kt"), topLevelFunctions = [ok, bad])])
        val result = module.mapped()

        result.units shouldHaveSize 1
        val objectDef = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
        objectDef.methods.map { it.name.toString() } shouldBe listOf("ok")

        result.unsupported shouldHaveSize 1
        result.unsupported
            .single()
            .declarationName
            .toString() shouldEndWith ".bad"
    }

    @Test
    fun `a refusal carries the declaration's source location`() {
        val location = KSourceLocation(NES("Sample.kt"), 42)
        val fn = KFunctionDecl(
            NES("render"),
            KTypeRef(PKG, NES("Outer.9Inner")),
            location = location,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = listOf(fn),
        )
        val result = fileWith(PKG, decl).mapped()

        result.unsupported.single() shouldBeLocatedAt location
        result.diagnostics.single() shouldContain "[at Sample.kt:42]"
    }

    @Test
    fun `every rendered diagnostic still starts with the pre-08-04 prefix`() {
        val fn = KFunctionDecl(NES("render"), KTypeRef(PKG, NES("Outer.9Inner")))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = listOf(fn),
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.single() shouldStartWith "function $PKG.Widget.render: "
    }

    @Test
    fun `non-public declarations are still omitted with no unsupported entry`() {
        val privateClass = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            visibility = KVisibility.INTERNAL,
        )
        val result = fileWith(PKG, privateClass).mapped()
        result.units.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
    }
}
