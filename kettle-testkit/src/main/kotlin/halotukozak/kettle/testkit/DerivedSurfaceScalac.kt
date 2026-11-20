package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import tastyquery.Contexts
import tastyquery.Exceptions.MemberNotFoundException
import tastyquery.Symbols
import java.nio.file.Path

/**
 * Proves that scalac accepts every public member a derived jar carries TASTY for, not only the members
 * a hand-written consumer happens to touch.
 *
 * [listMembers] walks every `.tasty` entry of the derived jar with tasty-query and returns one
 * [SurfaceMember] per public, non-synthetic declaration. [check] writes one Scala reference line per member,
 * compiles the lines with the isolated compiler of [ScalaOracle] using [SCALAC_OPTIONS], and attributes
 * every scalac error to the single member on the offending line. Every member ends up in exactly one of
 * [MemberResult.Ok], [MemberResult.Failed] or [MemberResult.Unreferenced], so the three counts always add
 * up to the member count.
 *
 * Reference forms (`R<N>` is the member's line number, `P` its owner path):
 * - class, trait, nested class: `type R<N> = P.C[?, ...]`, one wildcard per type parameter
 * - type alias or abstract type member: `type R<N> = P.T`
 * - constructor of a concrete top-level class: `val r<N> = P.C.apply(???, ...)`
 * - method of a module, or a top-level or facade function: `val r<N> = P.m(???, ...)...`, one `???` per
 *   parameter of every term clause, so no eta-expansion is involved
 * - method of a class or trait: the same call on `(??? : P.C[?, ...])`
 * - property, enum case, nested object: `val r<N> = P.p` (through `(??? : P.C[?, ...])` for a class owner)
 *
 * An entry whose TASTY tasty-query cannot read back is one [MemberResult.Failed] with cause `tasty-unreadable`.
 *
 * No form exists, and the member is [MemberResult.Unreferenced], for: an overloaded name whose siblings share its parameter counts, a method with
 * context parameters, an inline method, and the constructor of an abstract class, trait, enum or nested
 * class.
 */
object DerivedSurfaceScalac {
    /** The option list the real-library consumer proofs compile with. */
    val SCALAC_OPTIONS: List<String> = ["-Werror"]

    private const val MAX_LINES_PER_FILE = 200
    private const val ISOLATION_GROUP_SIZE = 25
    private const val AMBIGUOUS_OVERLOAD_CODE = "E051"
    private val PROBE_SHAPE_MESSAGES = listOf("too many arguments", "not enough arguments", "missing argument list")
    private const val PACKAGE_HEADER = "package kettle.surfaceprobe"
    private const val HEADER_LINES = 1

    enum class MemberKind { CLASS, CONSTRUCTOR, METHOD, PROPERTY }

    /** How a member is referenced from Scala source, or why it cannot be. */
    sealed interface ReferenceForm {
        /** `type R<N> = [expression]`. */
        data class Type(val expression: String) : ReferenceForm

        /** `val r<N> = [expression]`. */
        data class Value(val expression: String) : ReferenceForm

        data class None(val reason: String) : ReferenceForm

        /** The entry's TASTY could not be read back, so none of its members can be listed. */
        data class Unreadable(val detail: String) : ReferenceForm
    }

    data class SurfaceMember(
        val id: String,
        val kind: MemberKind,
        val form: ReferenceForm
    )

    sealed interface MemberResult {
        val member: String

        data class Ok(override val member: String) : MemberResult

        /** [cause] is `<code> <title>` of the scalac error block, or `scalac-unparsed`. */
        data class Failed(
            override val member: String,
            val cause: String,
            val detail: String
        ) : MemberResult

        data class Unreferenced(override val member: String, val reason: String) : MemberResult
    }

    class SurfaceReport(val results: List<MemberResult>) {
        val ok: List<MemberResult.Ok> = results.filterIsInstance<MemberResult.Ok>()
        val failed: List<MemberResult.Failed> = results.filterIsInstance<MemberResult.Failed>()
        val unreferenced: List<MemberResult.Unreferenced> = results.filterIsInstance<MemberResult.Unreferenced>()

        val failuresByCause: Map<String, Int> get() = failed.groupingBy { it.cause }.eachCount()
        val unreferencedByReason: Map<String, Int> get() = unreferenced.groupingBy { it.reason }.eachCount()

        fun summary(): String = buildString {
            appendLine("members=${results.size} ok=${ok.size} failed=${failed.size} unreferenced=${unreferenced.size}")
            failuresByCause.entries.sortedByDescending { it.value }.forEach {
                appendLine("  failed ${it.value} x ${it.key}")
            }
            unreferencedByReason.entries.sortedByDescending { it.value }.forEach {
                appendLine("  unreferenced ${it.value} x ${it.key}")
            }
        }
    }

    /** One parsed scalac error block. */
    internal data class ScalacError(
        val file: String,
        val line: Int,
        val code: String?,
        val title: String,
        val message: String,
    ) {
        val cause: String get() = if (code == null) title else "$code $title"
    }

    internal class Attribution(val failed: Map<String, ScalacError>, val unattributed: List<ScalacError>)

    private val ERROR_HEADER = Regex("""^-- (?:\[(E\d+)] )?([^:\[]+?): (.+?):(\d+):(\d+) ?-*\s*$""")
    private val MESSAGE_LINE = Regex("""^\s*\|\s?(.*)$""")

    internal fun parseErrorBlocks(output: String): List<ScalacError> {
        val errors = mutableListOf<ScalacError>()
        var header: MatchResult? = null
        var message: String? = null

        fun flush() {
            header?.let { h ->
                val [code, title, file, line] = h.destructured
                errors += ScalacError(file, line.toInt(), code.ifEmpty { null }, title, message.orEmpty())
            }
        }
        for (raw in output.lineSequence()) {
            val next = ERROR_HEADER.matchEntire(raw)
            if (next != null) {
                flush()
                header = next
                message = null
            } else if (header != null && message == null) {
                val text = MESSAGE_LINE
                    .matchEntire(raw)
                    ?.groupValues
                    ?.get(1)
                    ?.trim()
                if (!text.isNullOrEmpty() && !text.all { it == '^' }) message = text
            }
        }
        flush()
        return errors
    }

    internal fun attribute(errors: List<ScalacError>, memberByLine: Map<Int, String>): Attribution {
        val failed = linkedMapOf<String, ScalacError>()
        val unattributed = mutableListOf<ScalacError>()
        for (error in errors) {
            val member = memberByLine[error.line]
            if (member == null) unattributed += error else failed.putIfAbsent(member, error)
        }
        return Attribution(failed, unattributed)
    }

    /** Every public, non-synthetic declaration of every `.tasty` entry of [derivedJar]. */
    fun listMembers(derivedJar: Path, classpath: List<Path>): List<SurfaceMember> {
        val tastyNames = ZipFile(derivedJar.toFile()).use { zip -> zip.tastyFiles().names.sorted() }
        val inspector = TastyInspector.open([derivedJar] + classpath)
        val packages = packageNames(tastyNames)
        val members = tastyNames.flatMap { entry ->
            try {
                MemberLister(inspector.context, packages).membersOf(entry)
            } catch (e: RuntimeException) {
                [
                    SurfaceMember(
                        entry.removeSuffix(".tasty").replace('/', '.'),
                        MemberKind.CLASS,
                        ReferenceForm.Unreadable("${e::class.simpleName}: ${e.message}"),
                    ),
                ]
            }
        }
        return withUniqueIds(members)
    }

    /** Every package that holds a `.tasty` entry, with its ancestors, as dotted names. */
    private fun packageNames(tastyNames: List<String>): Set<String> {
        val names = mutableSetOf<String>()
        for (entry in tastyNames) {
            val segments = entry.substringBeforeLast('/', "").split('/').filter { it.isNotEmpty() }
            for (end in segments.indices) names += segments.take(end + 1).joinToString(".")
        }
        return names
    }

    /** A type and a term of the same name (a nested class `Companion` next to the companion object) share an id. */
    private fun withUniqueIds(members: List<SurfaceMember>): List<SurfaceMember> {
        val seen = mutableMapOf<String, Int>()
        return members.map { member ->
            val occurrence = seen.merge(member.id, 1, Int::plus)!!
            if (occurrence == 1) member else member.copy(id = "${member.id}@$occurrence")
        }
    }

    /** Compiles one reference per member of [members] against [classpath] (derived jar first). */
    fun check(
        members: List<SurfaceMember>,
        classpath: List<Path>,
        workDir: Path
    ): SurfaceReport {
        val duplicates = members
            .groupingBy { it.id }
            .eachCount()
            .filterValues { it > 1 }
            .keys
        require(duplicates.isEmpty()) { "member ids must be unique, repeated: $duplicates" }
        val results = mutableMapOf<String, MemberResult>()
        val referenced = mutableListOf<SurfaceMember>()
        for (member in members) {
            val form = member.form
            when (form) {
                is ReferenceForm.None -> results[member.id] = MemberResult.Unreferenced(member.id, form.reason)

                is ReferenceForm.Unreadable ->
                    results[member.id] = MemberResult.Failed(member.id, "tasty-unreadable", form.detail)

                is ReferenceForm.Type, is ReferenceForm.Value -> referenced += member
            }
        }
        var batch = 0
        for (chunk in referenced.chunked(MAX_LINES_PER_FILE)) {
            results += compileLines(chunk, classpath, workDir.resolve("batch-${batch++}"), split = true)
        }
        return SurfaceReport(members.map { results.getValue(it.id) })
    }

    fun check(
        derivedJar: Path,
        classpath: List<Path>,
        workDir: Path
    ): SurfaceReport = check(listMembers(derivedJar, classpath), [derivedJar] + classpath, workDir)

    private fun renderLine(member: SurfaceMember, number: Int): String = when (val form = member.form) {
        is ReferenceForm.Type -> "type R$number = ${form.expression}"
        is ReferenceForm.Value -> "val r$number = ${form.expression}"
        is ReferenceForm.None, is ReferenceForm.Unreadable -> error("no reference form for ${member.id}")
    }

    /**
     * Compiles [members] as one source file and returns one result per member. Scalac stops after the typer
     * phase once an error exists, so after a failure the passing lines are compiled again without the
     * failing ones. Errors that map to no line are isolated once by recompiling small groups.
     */
    private fun compileLines(
        members: List<SurfaceMember>,
        classpath: List<Path>,
        dir: Path,
        split: Boolean,
    ): Map<String, MemberResult> {
        val sourceLines = members.mapIndexed { index, member -> renderLine(member, index) }
        val source = (listOf(PACKAGE_HEADER) + sourceLines).joinToString("\n")
        val compiled = ScalaOracle
            .compile(mapOf("Surface.scala" to source), dir.resolve("out"), classpath, SCALAC_OPTIONS)
        if (compiled.success) return members.associate { it.id to MemberResult.Ok(it.id) }

        val memberByLine = members.indices.associate { index -> index + 1 + HEADER_LINES to members[index].id }
        val attribution = attribute(parseErrorBlocks(compiled.output), memberByLine)
        val failures = attribution.failed.mapValues { [id, error] -> classify(id, error) }
        val rest = members.filter { it.id !in failures }
        val restResults = when {
            rest.isEmpty() -> emptyMap()

            attribution.unattributed.isEmpty() && failures.isNotEmpty() ->
                compileLines(rest, classpath, dir.resolve("rest"), split)

            split && rest.size > ISOLATION_GROUP_SIZE ->
                rest.chunked(ISOLATION_GROUP_SIZE).withIndex().fold(emptyMap()) { acc, [index, group] ->
                    acc + compileLines(group, classpath, dir.resolve("group-$index"), split = false)
                }

            else -> rest.associate { it.id to unparsed(it.id, compiled.output) }
        }
        return failures + restResults
    }

    /**
     * An error that says the reference could not select the member (an ambiguous overload across facades, a
     * wrong argument count) is a limit of the probe, not a defect of the member, so it is reported as
     * [MemberResult.Unreferenced] instead of [MemberResult.Failed].
     */
    private fun classify(member: String, error: ScalacError): MemberResult =
        if (error.code == AMBIGUOUS_OVERLOAD_CODE || PROBE_SHAPE_MESSAGES.any { it in error.message }) {
            MemberResult.Unreferenced(member, "reference did not select the member: ${error.cause}: ${error.message}")
        } else {
            MemberResult.Failed(member, error.cause, "${error.message} (${error.file}:${error.line})")
        }

    private fun unparsed(member: String, output: String): MemberResult.Failed =
        MemberResult.Failed(member, "scalac-unparsed", output.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty())
}

private const val OVERLOADED_REASON = "overloaded name: siblings with the same parameter counts"

private class MemberLister(private val context: Contexts.Context, private val packages: Set<String>) {
    /**
     * [facadePath] is set for a file facade (`Name$package`). A function of the facade named like a sibling
     * package cannot be reached as `pkg.name`, where the package wins, so it is referenced through the facade.
     */
    private class Owner(
        val typePath: String,
        val termPath: String?,
        val isModule: Boolean,
        val facadePath: String? = null,
    )

    fun membersOf(tastyEntry: String): List<DerivedSurfaceScalac.SurfaceMember> {
        val fqn = tastyEntry.removeSuffix(".tasty").replace('/', '.')
        val pkg = fqn.substringBeforeLast('.', "")
        val members = mutableListOf<DerivedSurfaceScalac.SurfaceMember>()
        if (fqn.endsWith($$"$package")) {
            val facade = context.findTopLevelModuleClass(fqn)
            val facadeName = quote(fqn.substringAfterLast('.'))
            val facadePath = if (pkg.isEmpty()) facadeName else "$pkg.$facadeName"
            collect(facade, Owner(pkg, pkg, true, facadePath), fqn, members)
        } else {
            topLevelOrNull { context.findTopLevelClass(fqn) }?.let { cls ->
                classMember(cls, fqn, fqn, members)
                collect(cls, Owner("$fqn${wildcards(cls)}", null, false), fqn, members)
            }
            topLevelOrNull { context.findTopLevelModuleClass(fqn) }?.let { module ->
                collect(module, Owner(fqn, fqn, true), fqn, members)
            }
        }
        return members
    }

    private fun topLevelOrNull(find: () -> Symbols.ClassSymbol): Symbols.ClassSymbol? = try {
        find()
    } catch (_: MemberNotFoundException) {
        null
    }

    private fun wildcards(cls: Symbols.ClassSymbol): String {
        val count = cls.typeParams().length()
        return if (count == 0) "" else List(count) { "?" }.joinToString(", ", "[", "]")
    }

    private fun classMember(
        cls: Symbols.ClassSymbol,
        id: String,
        typeExpression: String,
        out: MutableList<DerivedSurfaceScalac.SurfaceMember>,
    ) {
        out += DerivedSurfaceScalac.SurfaceMember(
            id,
            DerivedSurfaceScalac.MemberKind.CLASS,
            DerivedSurfaceScalac.ReferenceForm.Type(typeExpression + wildcards(cls)),
        )
    }

    private fun collect(
        cls: Symbols.ClassSymbol,
        owner: Owner,
        ownerId: String,
        out: MutableList<DerivedSurfaceScalac.SurfaceMember>,
    ) {
        val declarations = cls.declarations(context).toKotlinList().filter { it.isPublic() && !it.isSynthetic() }
        val terms = declarations.filter { it.isTerm() }.map { it.asTerm() }
        val sameName = terms.groupBy { it.name().toString() }.filterValues { it.size > 1 }
        val overloads = sameName.filterValues { alternatives -> alternatives.all { it.isMethod() } }
        val counters = mutableMapOf<String, Int>()
        for (term in terms) {
            val name = term.name().toString()
            if (term.isModuleVal()) {
                collectNestedModule(term, owner, ownerId, out)
                continue
            }
            val isConstructor = name == "<init>"
            if (isConstructor && cls.isModuleClass()) continue
            val alternatives = overloads[name]
            val ordinal = if (name in sameName) "#${counters.merge(name, 1, Int::plus)}" else ""
            val id = "$ownerId.$name$ordinal"
            val form = when {
                isConstructor -> constructorForm(cls, term, owner, alternatives)

                alternatives != null && !hasUniqueArity(term, alternatives) ->
                    DerivedSurfaceScalac.ReferenceForm.None(OVERLOADED_REASON)

                else -> termForm(term, owner)
            }
            val kind = when {
                isConstructor -> DerivedSurfaceScalac.MemberKind.CONSTRUCTOR
                term.isMethod() -> DerivedSurfaceScalac.MemberKind.METHOD
                else -> DerivedSurfaceScalac.MemberKind.PROPERTY
            }
            out += DerivedSurfaceScalac.SurfaceMember(id, kind, form)
        }
        for (type in declarations.filter { it.isType() }) {
            if (type.isClass()) {
                val nested = type.asClass()
                if (!nested.isModuleClass()) collectNestedClass(nested, owner, ownerId, out)
            } else {
                val separator = if (owner.isModule) "." else "#"
                val base = if (owner.isModule) owner.termPath.orEmpty() else owner.typePath
                out += DerivedSurfaceScalac.SurfaceMember(
                    "$ownerId.${type.name()}",
                    DerivedSurfaceScalac.MemberKind.CLASS,
                    DerivedSurfaceScalac.ReferenceForm.Type(
                        listOf(base, quote(type.name().toString())).filter { it.isNotEmpty() }.joinToString(separator),
                    ),
                )
            }
        }
    }

    private fun collectNestedModule(
        term: Symbols.TermSymbol,
        owner: Owner,
        ownerId: String,
        out: MutableList<DerivedSurfaceScalac.SurfaceMember>,
    ) {
        val name = quote(term.name().toString())
        val path = if (owner.isModule) "${owner.termPath}.$name" else null
        val id = "$ownerId.${term.name()}"
        out += DerivedSurfaceScalac.SurfaceMember(
            id,
            DerivedSurfaceScalac.MemberKind.PROPERTY,
            path?.let { DerivedSurfaceScalac.ReferenceForm.Value(it) }
                ?: DerivedSurfaceScalac.ReferenceForm.Value("(??? : ${owner.typePath}).$name"),
        )
        val moduleClass = term.moduleClass(context)
        if (moduleClass.isDefined && path != null) {
            collect(moduleClass.get(), Owner(path, path, true), id, out)
        }
    }

    private fun collectNestedClass(
        nested: Symbols.ClassSymbol,
        owner: Owner,
        ownerId: String,
        out: MutableList<DerivedSurfaceScalac.SurfaceMember>,
    ) {
        val name = quote(nested.name().toString())
        val typePath = if (owner.isModule) "${owner.termPath}.$name" else "${owner.typePath}#$name"
        val id = "$ownerId.${nested.name()}"
        classMember(nested, id, typePath, out)
        collect(nested, Owner("$typePath${wildcards(nested)}", null, false), id, out)
    }

    private fun constructorForm(
        cls: Symbols.ClassSymbol,
        constructor: Symbols.TermSymbol,
        owner: Owner,
        alternatives: List<Symbols.TermSymbol>?,
    ): DerivedSurfaceScalac.ReferenceForm = when {
        cls.isEnum() -> DerivedSurfaceScalac.ReferenceForm.None("constructor of an enum")

        cls.isTrait() || cls.isAbstractClass() ->
            DerivedSurfaceScalac.ReferenceForm.None("constructor of an abstract class or trait")

        alternatives != null && !hasUniqueArity(constructor, alternatives) ->
            DerivedSurfaceScalac.ReferenceForm.None(OVERLOADED_REASON)

        !cls.owner().isPackage() -> DerivedSurfaceScalac.ReferenceForm.None("constructor of a nested class")

        else -> DerivedSurfaceScalac.ReferenceForm.Value(
            applied("${owner.typePath.substringBefore('[')}.apply", constructorClauseSizes(constructor)),
        )
    }

    private fun termForm(term: Symbols.TermSymbol, owner: Owner): DerivedSurfaceScalac.ReferenceForm {
        val path = memberPath(owner, term.name().toString())
        return when {
            !term.isMethod() -> DerivedSurfaceScalac.ReferenceForm.Value(path)
            term.isInline() -> DerivedSurfaceScalac.ReferenceForm.None("inline method")
            hasContextParameters(term) -> DerivedSurfaceScalac.ReferenceForm.None("method with context parameters")
            else -> DerivedSurfaceScalac.ReferenceForm.Value(applied(path, termClauseSizes(term)))
        }
    }

    private fun memberPath(owner: Owner, rawName: String): String {
        val name = quote(rawName)
        return when {
            !owner.isModule -> "(??? : ${owner.typePath}).$name"
            owner.facadePath != null && isShadowedByPackage(owner, rawName) -> "${owner.facadePath}.$name"
            owner.termPath.isNullOrEmpty() -> name
            else -> "${owner.termPath}.$name"
        }
    }

    private fun isShadowedByPackage(owner: Owner, name: String): Boolean =
        listOf(owner.termPath.orEmpty(), name).filter { it.isNotEmpty() }.joinToString(".") in packages

    /** One `???` per parameter of every term clause, so the reference is a call that never needs eta-expansion. */
    private fun applied(path: String, clauseSizes: List<Int>): String =
        clauseSizes.joinToString("", path) { size -> List(size) { "???" }.joinToString(", ", "(", ")") }

    /** A call with one `???` per parameter picks an overload only when no sibling has the same clause shape. */
    private fun hasUniqueArity(term: Symbols.TermSymbol, alternatives: List<Symbols.TermSymbol>): Boolean =
        alternatives.count { it !== term && termClauseSizes(it) == termClauseSizes(term) } == 0

    private fun constructorClauseSizes(constructor: Symbols.TermSymbol): List<Int> = termClauseSizes(constructor)

    private fun termClauseSizes(term: Symbols.TermSymbol): List<Int> = term
        .paramSymss()
        .toKotlinList()
        .filter { it.isLeft() }
        .map { clause ->
            (clause as scala.util.Left<scala.collection.immutable.List<Symbols.TermSymbol>, *>).value().length()
        }

    private fun hasContextParameters(term: Symbols.TermSymbol): Boolean = term
        .paramSymss()
        .toKotlinList()
        .filter { it.isLeft() }
        .any { clause ->
            (clause as scala.util.Left<scala.collection.immutable.List<Symbols.TermSymbol>, *>)
                .value()
                .toKotlinList()
                .any { it.isGivenOrUsing() }
        }

    private fun quote(name: String): String = quoteScalaName(name)
}

private val SCALA_IDENTIFIER = Regex("[A-Za-z_$][A-Za-z0-9_$]*")
private val SCALA_KEYWORDS = setOf(
    "abstract",
    "case",
    "catch",
    "class",
    "def",
    "do",
    "else",
    "enum",
    "export",
    "extends",
    "false",
    "final",
    "finally",
    "for",
    "given",
    "if",
    "implicit",
    "import",
    "lazy",
    "match",
    "new",
    "null",
    "object",
    "override",
    "package",
    "private",
    "protected",
    "return",
    "sealed",
    "super",
    "then",
    "this",
    "throw",
    "trait",
    "true",
    "try",
    "type",
    "val",
    "var",
    "while",
    "with",
    "yield",
)

/** [name] as a Scala identifier, in backticks when it is a keyword or not a plain identifier. */
internal fun quoteScalaName(name: String): String =
    if (SCALA_IDENTIFIER.matches(name) && name !in SCALA_KEYWORDS) name else "`$name`"
