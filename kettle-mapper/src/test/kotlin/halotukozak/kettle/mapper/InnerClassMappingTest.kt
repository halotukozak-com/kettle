package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.testing.shouldHaveConstruct
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * 13-02 Task 2: `KotlinToScala3Mapper.mapTopLevelClass`'s new `inner class` refusal branch, evaluated
 * BEFORE the existing 08-07 companion-hosted nested-class routing. The single-level, non-generic-outer,
 * non-data case (Option B) needs NO new emission path — it flows through the EXISTING routing once the
 * outer parameter is an ordinary entry in `primaryConstructorParams` (Task 1's extractor change).
 *
 * Idiom copied from [NestedClassMappingTest] (hand-built `KModule`/`KFileDecl` fixtures) and
 * [TypeAliasMappingTest] (asserting on `MappedModule.unsupported`).
 */
class InnerClassMappingTest {
    private val loc = KSourceLocation(NES("Inner.kt"), 5)

    @Test
    fun `a single-level non-generic-outer inner class flows through the existing companion routing with no refusal`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [
                KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer"))),
                KValueParam(NES("n"), KTypeRef.INT),
            ],
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(PKG, outer).mapped()
        result.unsupported.shouldBeEmpty()

        val nestedInner = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Inner") }
        val outerParam = nestedInner.ctorParams.first()
        outerParam.name.toString() shouldEqual "outer"
        outerParam.type.simpleName shouldEqual NES("Outer")
    }

    @Test
    fun `an inner class of a generic outer is promoted -- outer type parameters lead, folded ctor param applies them`() {
        val ginner = KClassDecl(
            packageName = PKG,
            simpleName = NES("GInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            typeParameters = [KTypeParam(NES("Q"))],
            primaryConstructorParams = [
                KValueParam(NES("outer"), KTypeRef(PKG, NES("GOuter"))),
                KValueParam(NES("extra"), KTypeRef.INT),
            ],
            location = loc,
        )
        val gouter = KClassDecl(
            packageName = PKG,
            simpleName = NES("GOuter"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(NES("P"))],
            nested = [ginner],
        )

        val result = fileWith(PKG, gouter).mapped()
        result.unsupported.shouldBeEmpty()

        val mappedInner = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("GInner") }

        mappedInner.typeParams.map { it.name.toString() } shouldEqual listOf("P", "Q")
        val outerCtorParam = mappedInner.ctorParams.first()
        outerCtorParam.name.toString() shouldEqual "outer"
        outerCtorParam.type.simpleName shouldEqual NES("GOuter")
        outerCtorParam.type.typeArguments.map { it.simpleName } shouldEqual [NES("P")]
    }

    @Test
    fun `an inner class's own type parameter shadowing the outer's name is renamed, not refused`() {
        // Real kotlinc ACCEPTS this shadowing source (measured, 61-02's own ground truth) -- the promoted
        // outer parameter must be renamed to a fresh, non-colliding name, never left duplicated.
        val sinner = KClassDecl(
            packageName = PKG,
            simpleName = NES("SInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            typeParameters = [KTypeParam(NES("P"))],
            primaryConstructorParams = [
                KValueParam(NES("outer"), KTypeRef(PKG, NES("SOuter"))),
                KValueParam(
                    NES("extra"),
                    KTypeRef(packageName = null, simpleName = NES("P"), isTypeParameterRef = true),
                ),
            ],
            location = loc,
        )
        val souter = KClassDecl(
            packageName = PKG,
            simpleName = NES("SOuter"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(NES("P"))],
            nested = [sinner],
        )

        val result = fileWith(PKG, souter).mapped()
        result.unsupported.shouldBeEmpty()

        val mappedInner = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("SInner") }

        val typeParamNames = mappedInner.typeParams.map { it.name }
        typeParamNames shouldHaveSize 2
        withClue("no duplicate type parameter names: $typeParamNames") {
            typeParamNames.toSet().size shouldEqual typeParamNames.size
        }
        typeParamNames shouldContain NES("P")
        val promotedName = typeParamNames.first { it != NES("P") }

        val outerCtorParam = mappedInner.ctorParams.first()
        outerCtorParam.type.typeArguments.map { it.simpleName } shouldEqual listOf(promotedName)
        // The inner's own `extra: P` parameter must keep referring to SInner's own P, not the renamed outer one.
        val extraCtorParam = mappedInner.ctorParams[1]
        extraCtorParam.type.simpleName shouldEqual NES("P")
    }

    @Test
    fun `an inner data class is refused because the folded outer would leak as a data component`() {
        val innerData = KClassDecl(
            packageName = PKG,
            simpleName = NES("InnerData"),
            shape = KPlainClass(isInner = true, isData = true),
            primaryConstructorParams = [
                KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer"))),
                KValueParam(NES("v"), KTypeRef.INT),
            ],
            location = loc,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [innerData],
        )

        val result = fileWith(PKG, outer).mapped()
        val refusal = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.INNER_CLASS
        refusal.declarationName shouldEqual NES("kettle.sample.InnerData")
        (refusal.reason.contains("copy") || refusal.reason.contains("component")).shouldBeTrue()
        val objectDef = result.units
            .single()
            .unit.objectDef
        objectDef
            ?.nestedClasses
            .orEmpty()
            .filter { it.simpleName == NES("InnerData") }
            .shouldBeEmpty()
    }

    @Test
    fun `a multi-level inner chain is hosted level by level in nested companions`() {
        val leaf = KClassDecl(
            packageName = PKG,
            simpleName = NES("Leaf"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [
                KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer.Middle"))),
                KValueParam(NES("z"), KTypeRef.INT),
            ],
        )
        val middle = KClassDecl(
            packageName = PKG,
            simpleName = NES("Middle"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer")))],
            nested = [leaf],
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [middle],
        )

        val result = fileWith(PKG, outer).mapped()
        result.unsupported.shouldBeEmpty()
        val outerCompanion = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        outerCompanion.nestedClasses.single().simpleName shouldEqual NES("Middle")
        val middleCompanion = outerCompanion.nestedObjects.single { it.simpleName == NES("Middle") }
        val mappedLeaf = middleCompanion.nestedClasses.single()
        mappedLeaf.simpleName shouldEqual NES("Leaf")
        mappedLeaf.owner.shouldNotBeNull().dottedName shouldEqual NES("kettle.sample.Outer.Middle")
        mappedLeaf.ctorParams
            .first()
            .type.dottedName shouldEqual NES("kettle.sample.Outer.Middle")
    }

    @Test
    fun `an inner class of a static nested class is hosted in the nested class's companion`() {
        val leaf = KClassDecl(
            packageName = PKG,
            simpleName = NES("Leaf"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer.Middle")))],
        )
        val middle = KClassDecl(
            packageName = PKG,
            simpleName = NES("Middle"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [leaf],
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [middle],
        )

        val result = fileWith(PKG, outer).mapped()
        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedObjects
            .single { it.simpleName == NES("Middle") }
            .nestedClasses
            .single()
            .simpleName shouldEqual NES("Leaf")
    }

    @Test
    fun `the static-nested control -- isInner false -- maps exactly as before, no refusal`() {
        val plain = KClassDecl(
            packageName = PKG,
            simpleName = NES("Plain"),
            shape = KPlainClass(isInner = false),
            superClass = KTypeRef.ANY,
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [plain],
        )

        val result = fileWith(PKG, holder).mapped()
        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .shouldExist { it.simpleName == NES("Plain") }
    }

    @Test
    fun `refusing an inner class does not prevent the outer or a sibling nested class from emitting`() {
        val badInner = KClassDecl(
            packageName = PKG,
            simpleName = NES("BadInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            location = loc,
        )
        val siblingPlain = KClassDecl(
            packageName = PKG,
            simpleName = NES("SiblingPlain"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [badInner, siblingPlain],
        )

        val result = fileWith(PKG, outer).mapped()
        result.unsupported shouldHaveSize 1
        result.units shouldHaveSize 1
        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses.shouldExist { it.simpleName == NES("SiblingPlain") }
        objectDef.nestedClasses.filter { it.simpleName == NES("BadInner") }.shouldBeEmpty()
    }
}
