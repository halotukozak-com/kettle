package halotukozak.kettle.plugin.matrix

enum class CallableKind { TOP, EXTENSION, MEMBER, OBJECT }

/** The type under test: parameter (or extension receiver) and return type of the generated function. */
enum class SubjectType(
    val kotlin: String,
    val kotlinValue: String,
    val scalaValue: String,
    val kotlinShow: (String) -> String,
    val scalaShow: (String) -> String,
) {
    INT("Int", "7", "7", { it }, { it }),
    NULLABLE("String?", "\"s\"", "\"s\"", { it }, { it }),
    VALUE_CLASS("Id", "Id(7)", "matrix.Id(7)", { "$it.raw" }, { "$it.raw" }),
    NULLABLE_VALUE_CLASS("Id?", "Id(7)", "matrix.Id(7)", { "$it?.raw" }, { "$it.raw" }),
    GENERIC_VALUE_CLASS("Box<Int>", "Box(7)", "matrix.Box[Int](7)", { "$it.value" }, { "$it.value" }),
    BOUNDED_GENERIC("T", "\"b\"", "\"b\"", { it }, { it }),
}

enum class Modifier { NONE, SUSPEND, REIFIED, PROJECTION }

data class InteractionCase(
    val kind: CallableKind,
    val type: SubjectType,
    val modifier: Modifier,
    val default: Boolean,
    val vararg: Boolean,
    val lambda: Boolean,
    val context: Boolean,
) {
    /** Stable identifier, also the Kotlin name of the generated function. */
    val name: String = listOf(
        kind.name.lowercase(),
        type.name
            .lowercase()
            .split('_')
            .joinToString("") { it.replaceFirstChar(Char::uppercase) },
        modifier.name.lowercase().replaceFirstChar(Char::uppercase),
    ).joinToString("") { it.replaceFirstChar(Char::uppercase) }.replaceFirstChar(Char::lowercase) +
        "_" + flag(default, "D") + flag(vararg, "V") + flag(lambda, "L") + flag(context, "C")

    /** The axis values as (axis index, value) pairs, the unit of coverage. */
    fun values(): List<Pair<Int, Any>> =
        listOf<Any>(kind, type, modifier, default, vararg, lambda, context).mapIndexed { axis, value -> axis to value }

    private companion object {
        fun flag(on: Boolean, letter: String): String = if (on) letter else ""
    }
}

object InteractionAxes {
    fun product(): List<InteractionCase> {
        val flags = listOf(false, true)
        return CallableKind.entries.flatMap { kind ->
            SubjectType.entries.flatMap { type ->
                Modifier.entries.flatMap { modifier ->
                    flags.flatMap { default ->
                        flags.flatMap { vararg ->
                            flags.flatMap { lambda ->
                                flags.map { context ->
                                    InteractionCase(kind, type, modifier, default, vararg, lambda, context)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** The value tuples of size [strength] that [case] covers. */
    fun tuples(case: InteractionCase, strength: Int): List<List<Pair<Int, Any>>> {
        fun choose(rest: List<Pair<Int, Any>>, size: Int): List<List<Pair<Int, Any>>> = when {
            size == 0 -> listOf(emptyList())
            rest.size < size -> emptyList()
            else -> choose(rest.drop(1), size - 1).map { listOf(rest.first()) + it } + choose(rest.drop(1), size)
        }
        return choose(case.values(), strength)
    }

    /** Greedy, deterministic covering array: each step takes the first case that covers the most open tuples. */
    fun covering(strength: Int): List<InteractionCase> {
        val all = product()
        val tuplesOf = all.associateWith { tuples(it, strength) }
        val open = tuplesOf.values.flatten().toMutableSet()
        val chosen = mutableListOf<InteractionCase>()
        while (open.isNotEmpty()) {
            val best = all.maxBy { case -> tuplesOf.getValue(case).count { it in open } }
            chosen.add(best)
            open.removeAll(tuplesOf.getValue(best).toSet())
        }
        return chosen
    }
}
