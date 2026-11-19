package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import halotukozak.kettle.util.sha256
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Same-named top-level functions of several facades of one package are merged into one facade. The pinned
 * hashes cover the facades (member order and owners) and the refusals of fixed and seeded shapes; the
 * allocation tests bound the cost of the merge when many facades share many names.
 */
class FacadeCollisionMergeTest {
    private val pkg = NES("kettle.sample")

    private fun fn(name: String, vararg params: KTypeRef) = KFunctionDecl(
        NES(name),
        KTypeRef.INT,
        valueParameters = params.mapIndexed { i, type -> KValueParam(NES("p$i"), type) },
    )

    private fun file(
        base: String,
        functions: List<KFunctionDecl>,
        properties: List<KPropertyDecl> = []
    ) = KFileDecl(
        pkg,
        NES("$base.kt"),
        topLevelFunctions = functions,
        topLevelProperties = properties,
        jvmFacadeInternalName = JvmInternalName("kettle/sample/${base}Kt"),
    )

    private fun prop(name: String) = KPropertyDecl(NES(name), KTypeRef.INT)

    private fun mapAndMerge(files: List<KFileDecl>): Pair<List<MappedFile>, KotlinToScala3Mapper> {
        val mapper = KotlinToScala3Mapper()
        val merged = with(mapper) {
            mergeCrossFileToplevelCollisions(files.map { MappedFile(it, it.toScala3()) })
        }
        return merged to mapper
    }

    private fun render(files: List<KFileDecl>): String {
        val (merged, mapper) = mapAndMerge(files)
        return buildString {
            for ((file, units) in merged) {
                appendLine("file ${file.fileName}")
                for (mapped in units) {
                    val unit = mapped.unit
                    appendLine("  unit ${unit.fullName} ${unit::class.simpleName}")
                    if (unit is Scala3ObjectUnit) {
                        val facade = unit.objectDef
                        appendLine("    facade ${facade.jvmFacadeInternalName}")
                        for (m in facade.methods) {
                            appendLine("    def ${m.name} owner=${m.jvmOwnerInternalName} key=${m.jvmOverloadKey}")
                        }
                        for (v in facade.values) {
                            appendLine("    val ${v.name} target=${v.targetName} owner=${v.jvmOwnerInternalName}")
                        }
                    }
                }
            }
            for (refusal in mapper.unsupported) appendLine("refusal ${refusal.render()}")
        }
    }

    private fun shapes(): Map<String, List<KFileDecl>> {
        val int = KTypeRef.INT
        val string = KTypeRef.STRING
        val fixed = linkedMapOf(
            "two facades one name" to listOf(
                file("A", listOf(fn("f", int))),
                file("B", listOf(fn("f", string))),
            ),
            "three facades two names, different hosts" to listOf(
                file("A", listOf(fn("g", int), fn("only", int))),
                file("B", listOf(fn("f", int))),
                file("C", listOf(fn("f", string), fn("g", string))),
            ),
            "name is a method and a value" to listOf(
                file("A", listOf(fn("tag", int))),
                file("B", [], listOf(prop("tag"))),
            ),
            "value and value" to listOf(
                file("A", [], listOf(prop("tag"))),
                file("B", [], listOf(prop("tag"))),
                file("C", listOf(fn("tag", int))),
            ),
            "property clashes with a no-arg function" to listOf(
                file("A", listOf(fn("tag"))),
                file("B", [], listOf(prop("tag"))),
            ),
            "one name in five facades" to List(5) { i ->
                file("F$i", listOf(fn("shared", *Array(i) { int }), fn("own$i")))
            },
        )
        for (seed in 1..SEEDS) fixed["seeded shape $seed"] = randomShape(seed)
        return fixed
    }

    private fun randomShape(seed: Int): List<KFileDecl> {
        val random = Random(seed)
        val facades = random.nextInt(2, MAX_FACADES + 1)
        val names = random.nextInt(1, MAX_NAMES + 1)
        val types = listOf(KTypeRef.INT, KTypeRef.STRING, KTypeRef.LONG)
        return List(facades) { i ->
            val functions = mutableListOf<KFunctionDecl>()
            val properties = mutableListOf<KPropertyDecl>()
            for (n in 0 until names) {
                when (random.nextInt(4)) {
                    0 -> Unit

                    1 -> functions += fn("n$n")

                    2 -> functions += fn("n$n", types[random.nextInt(types.size)])

                    else -> if (random.nextBoolean()) {
                        properties += prop("n$n")
                    } else {
                        functions +=
                            fn("n$n", types[i % 3])
                    }
                }
            }
            file("S$i", functions, properties)
        }
    }

    @Test
    fun `facades and refusals of fixed and seeded shapes are unchanged`() {
        val actual = shapes().mapValues { (_, files) -> sha256(render(files).toByteArray()) }
        actual shouldEqual PINNED
    }

    private fun mergeAllocation(facades: Int, names: Int): Long {
        val files = List(facades) { i -> file("File$i", List(names) { j -> fn("fn$j", KTypeRef.INT) }) }
        val mapper = KotlinToScala3Mapper()
        val perFile = with(mapper) { files.map { MappedFile(it, it.toScala3()) } }
        var bytes = 0L
        var merged: List<MappedFile> = []
        onSmallStack(STACK_BYTES) {
            bytes = allocatedBytes { merged = with(mapper) { mergeCrossFileToplevelCollisions(perFile) } }
        }
        merged.size shouldEqual facades
        return bytes
    }

    private fun assertDoublingsBounded(allocations: List<Long>) {
        for ((smaller, larger) in allocations.zipWithNext()) {
            withClue("allocation $smaller then $larger bytes for a doubled size") {
                (larger.toDouble() / smaller) shouldBeLessThan MAX_RATIO_PER_DOUBLING
            }
        }
    }

    @Test
    fun `allocation at most doubles with the number of facades`() =
        assertDoublingsBounded(listOf(50, 100, 200).map { mergeAllocation(facades = it, names = 20) })

    @Test
    fun `allocation at most doubles with the number of colliding names`() =
        assertDoublingsBounded(listOf(25, 50, 100).map { mergeAllocation(facades = 50, names = it) })

    private companion object {
        const val SEEDS = 20
        const val MAX_FACADES = 8
        const val MAX_NAMES = 6
        const val STACK_BYTES = 64L shl 20
        const val MAX_RATIO_PER_DOUBLING = 2.3
        val PINNED: Map<String, String> = mapOf(
            "two facades one name" to
                "ebf64be197ce8eb440a897d2408f7909053caaf7f55a3be7e3f9c9d3e772190f",
            "three facades two names, different hosts" to
                "d389422dd8e1c01c6cad5d9a2c5d124ca597366b055ebe063d3ab26453a7f959",
            "name is a method and a value" to
                "c60efecac557bc27cdca1595ac5c79e747c3bab7246ee1290f70e695f4991a26",
            "value and value" to
                "6a09e2009631bbb92c720e406865130cccdf4b2bf63cf12708c944cffbef768d",
            "property clashes with a no-arg function" to
                "16503a694908185d281fe516c2c2bd8c043af7ef7c22197e26ffaea2a893ffe6",
            "one name in five facades" to
                "ced3ca9706f954ff2f881cdd97a561e8b48cec08351468a29fb01121ced27b31",
            "seeded shape 1" to
                "f5252380fbb17bdef19c69f119cc796aa6c59da370b1da3f775e0a2d01e17350",
            "seeded shape 2" to
                "d91b22de6085fee13972fb0773285b5422a5b5941a4d4450faa31b8125f11de7",
            "seeded shape 3" to
                "abb9e6e6e92f62b07cc337ec0d900a93247742c9b782968c9ae5520b1e4e13d9",
            "seeded shape 4" to
                "746310954371502acec06d4f188eb010767ba59256c46df1503d00ec11841bac",
            "seeded shape 5" to
                "00192d2e80ddbc3802aa8b74aa81740f1ccd189be12da12a8a69ea2fdfa94962",
            "seeded shape 6" to
                "aa862479e5337675a20f4f623a0c715c71e317fa850cf1a00e98bd21a1590c8d",
            "seeded shape 7" to
                "c7108d5806afa96f48b787bf91bbb46a938006f94e687aa60131817a6d0cacc2",
            "seeded shape 8" to
                "baecbad006426316d218c9d367f079cf84a6548b2f4a7a7c4341cf2a72759729",
            "seeded shape 9" to
                "4dbfef9c01b634bae9d919967f0f15af70a7ce2b5c8d97a1a39f3d5a063e1ee7",
            "seeded shape 10" to
                "cafa414fd9f5f241e3fc85584066bc87a06204fb9a15b84bded021525829c9f1",
            "seeded shape 11" to
                "59acac17b9636a8e4c91572bf67af6db65e16e3c56b323c7cb5b37b3316d860f",
            "seeded shape 12" to
                "4bf28338a02262705df341f82e3f7e651c8e163ed68ad8d6be8a2d49c385036e",
            "seeded shape 13" to
                "57fd9eb19669d99e71b1753388fa83a2d9cc11d411913dc9772680c288e78494",
            "seeded shape 14" to
                "06a08d476ef65ef6b71ce3bae1b8e4ff895263f852eb4b0988f06370e0f210a8",
            "seeded shape 15" to
                "52f6e7ccd73f70dce4cef70bf7940a7cb25d82d5e8ec25bd3716f4be8a4f26f6",
            "seeded shape 16" to
                "e251a56958f917fed44043fa1747c534b625e38d25b2c1a9e0d823d4e27c13a5",
            "seeded shape 17" to
                "2a711dbe3b272d55dfb702f7e57f484ab019807a627084b425e2dbd6d7f6992f",
            "seeded shape 18" to
                "9b504afac70d81974f410f29db342a135c859d9a63061cb44d4ffcd7b0f98e6b",
            "seeded shape 19" to
                "bcfa79ded05b20b39c518cce223d76a5370f2a3fb274d867596de2332ca0c0fb",
            "seeded shape 20" to
                "eae975e2364b0c0b29105b7947fb67c8f1a9cd8ee1afd59b5d097521b66e0708",
        )
    }
}
