package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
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
            .unit.packageName shouldEqual NES("com.x")
    }
}
