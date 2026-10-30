package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Which property declarations carry the real accessor name as `@targetName`. dotc requires every Scala
 * override to repeat an inherited `@targetName` (E164), so a fresh abstract property of a top-level class
 * stays unaliased (the emitter bridges `name()` <-> `getName()` on the class instead); everything that
 * cannot get that bridge, or must not, keeps the alias.
 */
class AbstractPropertyTargetNameTest {
    private val pkg = "com.x"
    private val anyRef = KTypeRef("kotlin", "Any")
    private val stringRef = KTypeRef("kotlin", "String")

    private fun abstractProp(name: String, isOverride: Boolean = false) = KPropertyDecl(
        name,
        stringRef,
        isAbstract = true,
        jvmGetterName = "get" + name.replaceFirstChar { it.uppercase() },
        isOverride = isOverride,
    )

    private fun mapOne(decl: KClassDecl): Scala3SourceUnit {
        val result = KModule(listOf(KFileDecl(pkg, Name("Fixture.kt"), classes = listOf(decl)))).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    private fun abstractClass(
        name: String,
        vararg props: KPropertyDecl,
        nested: List<KClassDecl> = emptyList()
    ) = KClassDecl(
        packageName = pkg,
        simpleName = name,
        shape = KPlainClass(),
        isAbstract = true,
        superClass = anyRef,
        properties = props.toList(),
        nested = nested,
    )

    @Test
    fun `a fresh abstract property of a top-level class carries no targetName`() {
        val unit = mapOne(abstractClass("AbstractBody", abstractProp("kindLike")))
        assertEquals(
            null,
            unit.classDef!!
                .values
                .single()
                .targetName,
        )
    }

    @Test
    fun `an abstract override of a top-level class keeps its targetName`() {
        val unit = mapOne(abstractClass("AbstractList", abstractProp("size", isOverride = true)))
        assertEquals(
            "getSize",
            unit.classDef!!
                .values
                .single()
                .targetName,
        )
    }

    @Test
    fun `an interface's abstract property keeps its targetName`() {
        val decl =
            KClassDecl(
                packageName = pkg,
                simpleName = "Continuation",
                shape = KInterface(),
                isAbstract = true,
                properties = listOf(abstractProp("context")),
            )
        assertEquals(
            "getContext",
            mapOne(decl)
                .classDef!!
                .values
                .single()
                .targetName,
        )
    }

    @Test
    fun `a nested class's fresh abstract property keeps its targetName -- no bridge reaches it`() {
        val inner = abstractClass("Inner", abstractProp("label"))
        val unit =
            mapOne(
                KClassDecl(
                    packageName = pkg,
                    simpleName = "Outer",
                    shape = KPlainClass(),
                    superClass = anyRef,
                    nested = listOf(inner),
                ),
            )
        val nestedValues = unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == "Inner" }
            .values
        assertEquals("getLabel", nestedValues.single().targetName)
    }
}
