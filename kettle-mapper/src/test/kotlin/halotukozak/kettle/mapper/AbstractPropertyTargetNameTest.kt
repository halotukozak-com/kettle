package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KTypeRef.STRING
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * Which property declarations carry the real accessor name as `@targetName`. dotc requires every Scala
 * override to repeat an inherited `@targetName` (E164), so a fresh abstract property of a top-level class
 * stays unaliased (the emitter bridges `name()` <-> `getName()` on the class instead); everything that
 * cannot get that bridge, or must not, keeps the alias.
 */
class AbstractPropertyTargetNameTest {
    private val pkg = NES("com.x")

    private fun abstractProp(name: String, isOverride: Boolean = false) = KPropertyDecl(
        NES(name),
        STRING,
        isAbstract = true,
        jvmGetterName = NES("get" + name.replaceFirstChar { it.uppercase() }),
        isOverride = isOverride,
    )

    private fun mapOne(decl: KClassDecl): Scala3SourceUnit {
        val result = KModule([KFileDecl(pkg, NES("Fixture.kt"), classes = [decl])]).mapped()
        result.diagnostics.shouldBeEmpty()
        return result.units.single().unit
    }

    private fun abstractClass(
        name: String,
        vararg props: KPropertyDecl,
        nested: List<KClassDecl> = [],
    ) = KClassDecl(
        packageName = pkg,
        simpleName = NES(name),
        shape = KPlainClass(),
        isAbstract = true,
        superClass = KTypeRef.ANY,
        properties = props.toList(),
        nested = nested,
    )

    @Test
    fun `a fresh abstract property of a top-level class carries no targetName`() {
        val unit = mapOne(abstractClass("AbstractBody", abstractProp("kindLike")))
        unit.classDef
            .shouldNotBeNull()
            .values
            .single()
            .targetName
            .shouldBeNull()
    }

    @Test
    fun `an abstract override of a top-level class keeps its targetName`() {
        val unit = mapOne(abstractClass("AbstractList", abstractProp("size", isOverride = true)))
        unit.classDef
            .shouldNotBeNull()
            .values
            .single()
            .targetName shouldEqual NES("getSize")
    }

    @Test
    fun `an interface's abstract property keeps its targetName`() {
        val decl = KClassDecl(
            packageName = pkg,
            simpleName = NES("Continuation"),
            shape = KInterface(),
            isAbstract = true,
            properties = [abstractProp("context")],
        )
        mapOne(decl)
            .classDef
            .shouldNotBeNull()
            .values
            .single()
            .targetName shouldEqual NES("getContext")
    }

    @Test
    fun `a nested class's fresh abstract property keeps its targetName -- no bridge reaches it`() {
        val inner = abstractClass("Inner", abstractProp("label"))
        val unit = mapOne(
            KClassDecl(
                packageName = pkg,
                simpleName = NES("Outer"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
                nested = [inner],
            ),
        )
        val nestedValues = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single {
                it.simpleName == NES(
                    "Inner",
                )
            }.values
        nestedValues.single().targetName shouldEqual NES("getLabel")
    }
}
