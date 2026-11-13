package dev.kettle.mapper

import dev.kettle.mapper.support.fileWith
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UnnamedPackageMappingTest {
    @Test
    fun `a file in the default package maps its class, function facade and object`() {
        val plain = KClassDecl(
            packageName = null,
            simpleName = NES("Plain"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val reg = KClassDecl(
            packageName = null,
            simpleName = NES("Reg"),
            shape = KObject(),
            superClass = KTypeRef.ANY,
        )
        val greet = KFunctionDecl(NES("greet"), KTypeRef.INT)
        val module = KModule([KFileDecl(null, NES("Decls.kt"), classes = [plain, reg], topLevelFunctions = [greet])])

        val result = module.mapped()

        result.unsupported.shouldBeEmpty()
        result.units shouldHaveSize 3
        result.units.forEach { it.unit.packageName.shouldBeNull() }
    }

    @Test
    fun `a file in a named package keeps mapping under its package`() {
        val plain = KClassDecl(
            packageName = NES("com.x"),
            simpleName = NES("Plain"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )

        val result = fileWith(NES("com.x"), plain).mapped()

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.packageName shouldBe NES("com.x")
    }
}
