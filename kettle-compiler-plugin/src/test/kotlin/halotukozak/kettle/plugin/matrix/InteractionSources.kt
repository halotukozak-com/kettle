package halotukozak.kettle.plugin.matrix

// How a call spells its arguments; NARROW passes a MutableList<Int> where the parameter is MutableList<out Number>.
enum class CallForm { POSITIONAL, NAMED, OMITTED, EMPTY_VARARG, CURRIED, NARROW }

private class Argument(
    val name: String,
    val kotlin: String,
    val scala: String
)

/** Kotlin declarations, the Kotlin reference driver and one Scala probe per case and call form. */
object InteractionSources {
    const val DRIVER: String = "matrix.KotlinSide"

    val support: String = """
        package matrix

        @JvmInline
        value class Id(val raw: Int)

        @JvmInline
        value class Box<T>(val value: T)

        class Ctx(val n: Int)

        object Trace {
            private var last = ""

            fun put(line: String) {
                last = line
            }

            fun take(): String = last
        }
    """.trimIndent()

    fun forms(case: InteractionCase): List<CallForm> = CallForm.entries.filter { form ->
        when (form) {
            CallForm.POSITIONAL, CallForm.NAMED -> true

            CallForm.OMITTED -> case.default

            CallForm.EMPTY_VARARG -> case.vararg

            CallForm.NARROW -> case.modifier == Modifier.PROJECTION

            CallForm.CURRIED ->
                case.lambda && !case.context && !case.vararg && case.kind != CallableKind.MEMBER &&
                    case.modifier != Modifier.SUSPEND && case.modifier != Modifier.REIFIED
        }
    }

    fun declaration(case: InteractionCase): String {
        val typeParameters = buildList {
            if (case.type == SubjectType.BOUNDED_GENERIC) add("T : Comparable<T>")
            if (case.modifier == Modifier.REIFIED) add("reified R : Any")
        }
        val parameters = buildList {
            if (case.kind == CallableKind.EXTENSION) add("p: Int") else add("x: ${case.type.kotlin}")
            if (case.default) add("d: Int = 10")
            if (case.vararg) add("vararg rest: Int")
            if (case.modifier == Modifier.PROJECTION) {
                add("sink: MutableList<in Int>")
                add("src: MutableList<out Number>")
            }
            if (case.lambda) add("block: (Int) -> Int")
        }
        val receiver = if (case.kind == CallableKind.EXTENSION) "${case.type.kotlin}." else ""
        val subject = if (case.kind == CallableKind.EXTENSION) "this" else "x"
        val shown = buildList {
            val show = case.type.kotlinShow(if (case.kind == CallableKind.EXTENSION) "this@${case.name}" else "x")
            add("x=\${$show}")
            if (case.kind == CallableKind.EXTENSION) add("p=\$p")
            if (case.default) add("d=\$d")
            if (case.vararg) add("rest=\${rest.joinToString()}")
            if (case.context) add("ctx=\${ctx.n}")
            if (case.modifier == Modifier.REIFIED) add("r=\${R::class.simpleName}")
            if (case.modifier == Modifier.PROJECTION) add("sink=\${sink.also { it.add(src[0].toInt()) }}")
            if (case.lambda) add("block=\${block(3)}")
        }.joinToString(" ")
        val header = buildString {
            if (case.context) append("context(ctx: Ctx)\n")
            if (case.modifier == Modifier.REIFIED) append("inline ")
            if (case.modifier == Modifier.SUSPEND) append("suspend ")
            append("fun ")
            if (typeParameters.isNotEmpty()) append(typeParameters.joinToString(prefix = "<", postfix = "> "))
            append("$receiver${case.name}(${parameters.joinToString()}): ${case.type.kotlin}")
        }
        val function = "$header {\n    Trace.put(\"$shown\")\n    return $subject\n}"
        val body = when (case.kind) {
            CallableKind.TOP, CallableKind.EXTENSION -> function
            CallableKind.MEMBER -> "class ${owner(case)} {\n$function\n}"
            CallableKind.OBJECT -> "object ${owner(case)} {\n$function\n}"
        }
        return "package matrix\n\n$body\n"
    }

    fun fileName(case: InteractionCase): String = "Case_${case.name}.kt"

    fun owner(case: InteractionCase): String = "Host_${case.name}"

    fun driver(cases: List<InteractionCase>): String {
        val calls = cases.flatMap { case ->
            forms(case).map { form -> "        out.appendLine(\"${case.name}/$form=\" + ${kotlinCall(case, form)})" }
        }
        // One method per chunk keeps each body under the JVM method size limit.
        val chunks = calls.chunked(40)
        return buildString {
            appendLine("package matrix")
            appendLine()
            appendLine("import kotlin.coroutines.Continuation")
            appendLine("import kotlin.coroutines.EmptyCoroutineContext")
            appendLine("import kotlin.coroutines.startCoroutine")
            appendLine()
            appendLine("private fun <T> runSuspend(block: suspend () -> T): T {")
            appendLine("    var outcome: Result<T>? = null")
            appendLine("    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })")
            appendLine("    return checkNotNull(outcome) { \"suspended\" }.getOrThrow()")
            appendLine("}")
            appendLine()
            appendLine("internal object KotlinSide {")
            appendLine("    fun run(): String {")
            appendLine("        val out = StringBuilder()")
            chunks.indices.forEach { appendLine("        chunk$it(out)") }
            appendLine("        return out.toString()")
            appendLine("    }")
            chunks.forEachIndexed { index, chunk ->
                appendLine("    private fun chunk$index(out: StringBuilder) {")
                chunk.forEach(::appendLine)
                appendLine("    }")
            }
            appendLine("}")
        }
    }

    /**
     * Whether Scala sees the vararg as a repeated parameter; otherwise it is an array. A class member keeps the
     * array unless the vararg is its last parameter, where a repeated twin is added. A value class in the signature
     * also keeps the array when parameters follow the vararg. The parameters after a repeated one form the next
     * parameter list.
     */
    private fun repeated(case: InteractionCase): Boolean {
        val trailing = !case.lambda && case.modifier != Modifier.PROJECTION
        val valueClass = case.type in
            setOf(SubjectType.VALUE_CLASS, SubjectType.NULLABLE_VALUE_CLASS, SubjectType.GENERIC_VALUE_CLASS)
        return trailing || (case.kind != CallableKind.MEMBER && !valueClass)
    }

    private fun arguments(case: InteractionCase, form: CallForm): List<Argument> = buildList {
        if (case.kind == CallableKind.EXTENSION) {
            add(Argument("p", "1", "1"))
        } else {
            add(Argument("x", case.type.kotlinValue, case.type.scalaValue))
        }
        if (case.default && form != CallForm.OMITTED) add(Argument("d", "5", "5"))
        if (case.vararg) {
            val empty = form == CallForm.EMPTY_VARARG
            val values = if (empty) "" else "1, 2"
            add(Argument("rest", "intArrayOf($values)", if (repeated(case)) values else "Array[Int]($values)"))
        }
        if (case.modifier == Modifier.PROJECTION) {
            add(Argument("sink", "mutableListOf<Any>()", "new java.util.ArrayList[Any]()"))
            val element = if (form == CallForm.NARROW) "Integer" else "Number"
            val type = if (form == CallForm.NARROW) "Int" else "Number"
            add(
                Argument(
                    "src",
                    "mutableListOf<$type>(4)",
                    "{ val l = new java.util.ArrayList[$element](); l.add(Integer.valueOf(4)); l }",
                ),
            )
        }
        if (case.lambda) add(Argument("block", "{ i: Int -> i + 1 }", "(i: Int) => i + 1"))
    }

    private fun kotlinCall(case: InteractionCase, form: CallForm): String {
        val arguments = arguments(case, form)
        val named = form == CallForm.NAMED
        val rendered = mutableListOf<String>()
        var needsName = named
        for (argument in arguments) {
            when {
                argument.name == "d" && form == CallForm.OMITTED -> Unit

                argument.name == "rest" && !needsName -> {
                    rendered.add(argument.kotlin.removePrefix("intArrayOf(").removeSuffix(")"))
                    needsName = true
                }

                needsName -> rendered.add("${argument.name} = ${argument.kotlin}")

                else -> rendered.add(argument.kotlin)
            }
            if (argument.name == "x" || argument.name == "p") needsName = needsName || skipsDefault(case, form)
        }
        val typeArguments = buildList {
            if (case.type == SubjectType.BOUNDED_GENERIC) add("String")
            if (case.modifier == Modifier.REIFIED) add("String")
        }.let { if (it.isEmpty()) "" else it.joinToString(prefix = "<", postfix = ">") }
        val target = when (case.kind) {
            CallableKind.TOP -> case.name
            CallableKind.EXTENSION -> "${case.type.kotlinValue}.${case.name}"
            CallableKind.MEMBER -> "${owner(case)}().${case.name}"
            CallableKind.OBJECT -> "${owner(case)}.${case.name}"
        }
        var call = "$target$typeArguments(${rendered.filter { it.isNotEmpty() }.joinToString()})"
        if (case.modifier == Modifier.SUSPEND) call = "runSuspend { $call }"
        if (case.context) call = "with(Ctx(100)) { $call }"
        return "$call.let { r -> Trace.take() + \" -> \" + ${case.type.kotlinShow("r")} }"
    }

    private fun skipsDefault(case: InteractionCase, form: CallForm): Boolean = case.default && form == CallForm.OMITTED

    fun probeName(case: InteractionCase, form: CallForm): String = "Probe_${case.name}_$form"

    fun probe(case: InteractionCase, form: CallForm): String {
        val arguments = arguments(case, form)
        var needsName = form == CallForm.NAMED
        val rendered = mutableListOf<String>()
        val laterList = mutableListOf<String>()
        var afterRepeated = false
        // Omitting the `Int` default before an `Int` repeated parameter picks the overload that takes the repeated
        // parameter in a list of its own. A member with a default has no repeated form at all.
        val ownList =
            form == CallForm.OMITTED && case.vararg && repeated(case) && case.kind != CallableKind.MEMBER
        var repeatedList = ""
        for (argument in arguments) {
            val isRepeated = argument.name == "rest" && repeated(case)
            if (ownList && isRepeated) {
                repeatedList = "(rest = Seq(${argument.scala})*)"
                afterRepeated = true
                continue
            }
            if (afterRepeated) {
                laterList.add(if (needsName) "${argument.name} = ${argument.scala}" else argument.scala)
                continue
            }
            afterRepeated = isRepeated
            when {
                needsName && isRepeated && argument.scala.isEmpty() -> Unit
                needsName && isRepeated -> rendered.add("rest = Seq(${argument.scala})*")
                needsName -> rendered.add("${argument.name} = ${argument.scala}")
                else -> rendered.add(argument.scala)
            }
            if (argument.name == "x" || argument.name == "p") needsName = needsName || skipsDefault(case, form)
        }
        val typeArguments = buildList {
            if (case.type == SubjectType.BOUNDED_GENERIC && case.kind != CallableKind.EXTENSION) add("String")
            if (case.modifier == Modifier.REIFIED) add("String")
        }.let { if (it.isEmpty()) "" else it.joinToString(prefix = "[", postfix = "]") }
        val target = when (case.kind) {
            CallableKind.TOP -> "matrix.${case.name}"
            CallableKind.EXTENSION -> "subject.${case.name}"
            CallableKind.MEMBER -> "new matrix.${owner(case)}().${case.name}"
            CallableKind.OBJECT -> "matrix.${owner(case)}.${case.name}"
        }
        var call = if (form == CallForm.CURRIED) {
            val head = rendered.dropLast(1).joinToString()
            "$target$typeArguments($head)(${arguments.last().scala})"
        } else {
            val later = if (laterList.isEmpty()) "" else "(${laterList.joinToString()})"
            "$target$typeArguments(${rendered.filter { it.isNotEmpty() }.joinToString()})$repeatedList$later"
        }
        if (case.modifier == Modifier.SUSPEND) {
            call = "Await.result(Future.fromSuspend($call), Duration.Inf)"
        }
        return buildString {
            appendLine("import matrix.*")
            appendLine("import halotukozak.kettle.runtime.*")
            if (case.modifier == Modifier.SUSPEND) {
                appendLine("import halotukozak.kettle.runtime.fromSuspend")
                appendLine("import scala.concurrent.{Await, Future}")
                appendLine("import scala.concurrent.duration.Duration")
            }
            appendLine()
            appendLine("object ${probeName(case, form)}:")
            appendLine("  def run(): String =")
            if (case.context) appendLine("    given matrix.Ctx = new matrix.Ctx(100)")
            if (case.kind == CallableKind.EXTENSION) appendLine("    val subject = ${case.type.scalaValue}")
            appendLine("    val r = $call")
            appendLine("    matrix.Trace.take() + \" -> \" + s\"\${${case.type.scalaShow("r")}}\"")
        }
    }
}
