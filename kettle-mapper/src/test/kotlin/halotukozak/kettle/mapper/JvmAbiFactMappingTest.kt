package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.companion")
private val SIGNAL_REF = KTypeRef(PKG, NES("Signal"))

/**
 * Mapper level only: proves `KPropertyDecl.jvmGetterName`/`.jvmFieldName` and `KFunctionDecl.jvmMethodName`
 * survive `KotlinToScala3Mapper` into `Scala3ValDef`/`Scala3DefDef`, including inheritance through the
 * operator-alias `primary.copy`.
 */
class JvmAbiFactMappingTest {
    @Test
    fun `a JvmField-hoisted property keeps its null getter and its real field name through mapProperty`() {
        val ready = KPropertyDecl(
            name = NES("READY"),
            type = SIGNAL_REF,
            jvmGetterName = null,
            jvmFieldName = NES("READY"),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Signal"),
            shape = KPlainClass(),
            properties = [ready],
        )
        val file = KFileDecl(PKG, NES("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val valDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("READY") }
        valDef.jvmGetterName.shouldBeNull()
        valDef.jvmFieldName shouldEqual NES("READY")
    }

    @Test
    fun `an ordinary property carries both its real getter and its real field name through mapProperty`() {
        val plain = KPropertyDecl(
            name = NES("plain"),
            type = SIGNAL_REF,
            jvmGetterName = NES("getPlain"),
            jvmFieldName = NES("plain"),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Signal"),
            shape = KPlainClass(),
            properties = [plain],
        )
        val file = KFileDecl(PKG, NES("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val valDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("plain") }
        valDef.jvmGetterName shouldEqual NES("getPlain")
        valDef.jvmFieldName shouldEqual NES("plain")
    }

    @Test
    fun `an JvmName-renamed operator invoke carries jvmMethodName on both the primary DefDef and its apply alias`() {
        val invoke = KFunctionDecl(
            NES("invoke"),
            SIGNAL_REF,
            isOperator = true,
            jvmMethodName = NES("create"),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Envelope"),
            shape = KPlainClass(),
            functions = [invoke],
        )
        val file = KFileDecl(PKG, NES("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        val primary = methods.single { it.name == NES("invoke") }
        val alias = methods.single { it.name == NES("apply") }
        primary.jvmMethodName shouldEqual NES("create")
        alias.jvmMethodName shouldEqual NES("create")
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("invoke")
    }

    @Test
    fun `a plain function with no real-name divergence keeps jvmMethodName null`() {
        val plainFactory = KFunctionDecl(NES("plainFactory"), SIGNAL_REF, jvmMethodName = null)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Envelope"),
            shape = KPlainClass(),
            functions = [plainFactory],
        )
        val file = KFileDecl(PKG, NES("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.single { it.name == NES("plainFactory") }.jvmMethodName.shouldBeNull()
    }
}
