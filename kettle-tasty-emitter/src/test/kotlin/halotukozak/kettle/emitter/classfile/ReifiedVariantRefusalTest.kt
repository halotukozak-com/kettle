package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.classfile.RuntimeBackingPass.RefusedReifiedHost
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class ReifiedVariantRefusalTest {
    private val facade = JvmInternalName("kettle/sample/ShadesKt")
    private val companion = JvmInternalName("kettle/sample/Host\$Companion")
    private val facadeUnit = JvmInternalName("kettle/sample/Shades\$package")
    private val hostUnit = JvmInternalName("kettle/sample/Host")

    private fun reified(
        name: String,
        owner: JvmInternalName,
        jvmName: String? = null
    ) = KFunctionDecl(
        name = NES(name),
        returnType = KTypeRef.STRING,
        jvmOwnerInternalName = owner,
        jvmMethodName = jvmName?.let(::NES),
        hostHoldsReifiedMarker = true,
        reifiedMarkersAreSimple = true,
    )

    private fun module(functions: List<KFunctionDecl>, members: List<KFunctionDecl>) = KModule(
        [
            KFileDecl(
                packageName = NES("kettle.sample"),
                fileName = NES("Shades.kt"),
                topLevelFunctions = functions,
                classes = [
                    KClassDecl(
                        NES("kettle.sample"),
                        NES("Host"),
                        KObject(),
                        nested = [
                            KClassDecl(
                                NES("kettle.sample"),
                                NES("Companion"),
                                KObject(isCompanion = true),
                                functions = members,
                            ),
                        ],
                    ),
                ],
            ),
        ],
    )

    private fun KModule.simpleByName(): Map<String, Boolean> = files
        .flatMap { file -> file.topLevelFunctions + file.classes.flatMap { it.nested }.flatMap { it.functions } }
        .associate { "${it.jvmOwnerInternalName}.${it.name}" to it.reifiedMarkersAreSimple }

    @Test
    fun `only the refused hosts lose their simple markers, wherever they are declared`() {
        val input = module(
            [reified("shade", facade), reified("tint", facade), reified("renamed", facade, jvmName = "hue")],
            [reified("shade", companion)],
        )
        val refused = [
            RefusedReifiedHost(facade, NES("shade"), "kettle: shade; skipped", facadeUnit),
            RefusedReifiedHost(facade, NES("hue"), "kettle: hue; skipped", facadeUnit),
            RefusedReifiedHost(companion, NES("shade"), "kettle: shade; skipped", hostUnit),
        ]

        input.refusingReifiedVariants(refused).simpleByName() shouldEqual mapOf(
            "$facade.shade" to false,
            "$facade.tint" to true,
            "$facade.renamed" to false,
            "$companion.shade" to false,
        )
    }

    @Test
    fun `refusing every variant clears the simple markers of every reified function`() {
        val input = module([reified("shade", facade), reified("tint", facade)], [reified("shade", companion)])

        input
            .refusingEveryReifiedVariant()
            .simpleByName()
            .values
            .toSet() shouldEqual setOf(false)
    }
}
