package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import tastyquery.Contexts
import tastyquery.Exceptions.MemberNotFoundException
import tastyquery.Symbols
import tastyquery.Types
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Calls one representative member per package of a derived jar from Scala code on a real JVM.
 *
 * Compiling a reference (see [DerivedSurfaceScalac]) cannot show the failures that only appear when
 * Scala-compiled bytecode calls the derived surface: a missing bridge, a wrong erased signature, a bad
 * `ClassTag` forwarding. [run] picks the representative of every package with [select], writes one Scala
 * `object SmokeMain` with one method per package, compiles it `-Werror`, and runs it in an isolated class
 * loader over the derived jar and its classpath.
 *
 * The representative of a package is the first match, ties broken by member id, of: a public top-level or
 * facade function ([Tier.FACADE_FUNCTION]); a public function of an object ([Tier.OBJECT_FUNCTION]); the
 * constructor of a public concrete, non-generic class ([Tier.CONSTRUCTOR]). A member is eligible only when
 * every parameter is in the closed table of [synthesize]; a function with type parameters, context
 * parameters, an inline function and an overloaded name with a sibling of the same parameter counts are not
 * eligible. A package without an eligible member is [Outcome.NoCandidate].
 */
object DerivedSurfaceSmoke {
    val DEFAULT_RUN_TIMEOUT: Duration = Duration.ofMinutes(5)

    private const val PROBE_PACKAGE = "kettle.smokeprobe"
    private const val SCALA_OBJECT = "SmokeMain"
    private const val MAX_COMPILE_ROUNDS = 50

    enum class Tier { FACADE_FUNCTION, OBJECT_FUNCTION, CONSTRUCTOR }

    /** [call] is the Scala expression that invokes the member with synthesised arguments. */
    data class Candidate(
        val pkg: String,
        val tier: Tier,
        val id: String,
        val call: String
    )

    /** A parameter type reduced to what [synthesize] needs: a class name and its type arguments. */
    sealed interface ParamType {
        data class Named(val fullName: String, val args: List<ParamType> = []) : ParamType

        data object Other : ParamType
    }

    sealed interface Outcome {
        data object Ok : Outcome

        /** The call ran and the library itself threw: not a Kettle failure. */
        data class Threw(val exceptionClass: String) : Outcome

        /** A [LinkageError] or [ClassCastException]: a runtime failure of the derived surface. */
        data class Linkage(val errorClass: String) : Outcome

        /** The generated caller did not compile. */
        data class CompileFailed(val cause: String) : Outcome

        data object NoCandidate : Outcome
    }

    data class PackageOutcome(
        val pkg: String,
        val member: String?,
        val outcome: Outcome
    )

    class SmokeReport(val results: List<PackageOutcome>) {
        val runtimeFailures: List<PackageOutcome> = results.filter { it.outcome is Outcome.Linkage }
        val scalacFailures: List<PackageOutcome> = results.filter { it.outcome is Outcome.CompileFailed }

        fun summary(): String = buildString {
            val counts = results.groupingBy { it.outcome::class.simpleName }.eachCount()
            appendLine("packages=${results.size} $counts")
            results.forEach { appendLine("  ${it.pkg} [${it.member ?: "-"}]: ${it.outcome}") }
        }
    }

    private val TABLE_SIMPLE = mapOf(
        "scala.Int" to "0",
        "scala.Long" to "0L",
        "scala.Boolean" to "false",
        "java.lang.String" to "\"\"",
        "scala.Unit" to "()",
        "kotlin.Unit" to "kotlin.Unit.INSTANCE",
        "java.util.List" to "java.util.Collections.emptyList()",
        "kotlin.collections.List" to "java.util.Collections.emptyList()",
        "java.util.Set" to "java.util.Collections.emptySet()",
        "kotlin.collections.Set" to "java.util.Collections.emptySet()",
        "java.util.Map" to "java.util.Collections.emptyMap()",
        "kotlin.collections.Map" to "java.util.Collections.emptyMap()",
    )

    private val FUNCTION_NAME = Regex("""(?:scala|kotlin\.jvm\.functions)\.Function(\d+)""")

    /**
     * The Scala expression for an argument of [type], or null when [type] is outside the closed table:
     * Int, Long, Boolean, String, Unit, an empty `java.util` List/Set/Map, and a function type through a
     * constant lambda whose result is itself in the table. Nothing outside the table is guessed.
     */
    internal fun synthesize(type: ParamType): String? {
        val named = type as? ParamType.Named ?: return null
        TABLE_SIMPLE[named.fullName]?.let { return it }
        val arity = FUNCTION_NAME
            .matchEntire(named.fullName)
            ?.groupValues
            ?.get(1)
            ?.toInt() ?: return null
        if (named.args.size != arity + 1) return null
        val result = synthesize(named.args.last()) ?: return null
        val parameters = List(arity) { "_" }.joinToString(", ", "(", ")")
        return "$parameters => $result"
    }

    /** The representative per package: the lowest [Tier], then the lowest member id. */
    internal fun select(candidates: List<Candidate>): Map<String, Candidate> = candidates
        .groupBy { it.pkg }
        .toSortedMap()
        .mapValues { (_, members) -> members.minWith(compareBy<Candidate>({ it.tier }, { it.id })) }

    /** Every package of [derivedJar] that carries TASTY, with its representative or null. */
    fun representatives(derivedJar: Path, classpath: List<Path>): Map<String, Candidate?> {
        val tastyNames = ZipFile(derivedJar.toFile()).use { zip -> zip.tastyFiles().names.sorted() }
        val inspector = TastyInspector.open([derivedJar] + classpath + scalaLibraryJars())
        val lister = CandidateLister(inspector.context)
        val candidates = tastyNames.flatMap { entry ->
            try {
                lister.candidatesOf(entry)
            } catch (_: RuntimeException) {
                []
            }
        }
        val packages = tastyNames.map { it.removeSuffix(".tasty").replace('/', '.').substringBeforeLast('.', "") }
        val chosen = select(candidates)
        return packages.toSortedSet().associateWith { chosen[it] }
    }

    fun run(
        derivedJar: Path,
        classpath: List<Path>,
        workDir: Path,
        runtimeClasspath: List<Path> = [derivedJar] + classpath,
        representatives: Map<String, Candidate?> = representatives(derivedJar, classpath),
        timeout: Duration = DEFAULT_RUN_TIMEOUT,
    ): SmokeReport {
        val compileFailures = linkedMapOf<String, Outcome>()
        var active = representatives.values.filterNotNull().sortedBy { it.pkg }
        var outDir: Path? = null
        var round = 0
        while (active.isNotEmpty() && round < MAX_COMPILE_ROUNDS) {
            val (source, memberByLine) = renderSource(active)
            val dir = workDir.resolve("round-${round++}")
            val compiled = ScalaOracle.compile(
                mapOf("$SCALA_OBJECT.scala" to source),
                dir,
                [derivedJar] + classpath,
                DerivedSurfaceScalac.SCALAC_OPTIONS,
            )
            if (compiled.success) {
                outDir = dir
                break
            }
            val attribution = DerivedSurfaceScalac.attribute(
                DerivedSurfaceScalac.parseErrorBlocks(compiled.output),
                memberByLine,
            )
            if (attribution.failed.isEmpty()) {
                val cause = Outcome.CompileFailed("scalac-unparsed")
                active.forEach { compileFailures[it.pkg] = cause }
                active = []
            } else {
                attribution.failed.forEach { (pkg, error) -> compileFailures[pkg] = Outcome.CompileFailed(error.cause) }
                active = active.filter { it.pkg !in compileFailures }
            }
        }
        val ran = if (outDir != null) execute(outDir, runtimeClasspath, active, timeout) else emptyMap()
        val results = representatives.map { (pkg, candidate) ->
            val outcome = when {
                candidate == null -> Outcome.NoCandidate
                pkg in compileFailures -> compileFailures.getValue(pkg)
                else -> ran.getValue(pkg)
            }
            PackageOutcome(pkg, candidate?.id, outcome)
        }
        return SmokeReport(results)
    }

    private val OUTCOME_HELPER = """
        |package $PROBE_PACKAGE
        |object $SCALA_OBJECT {
        |  private def outcome(t: Throwable): String = t match {
        |    case e: ExceptionInInitializerError if e.getCause != null => outcome(e.getCause)
        |    case e: LinkageError => "linkage:" + e.getClass.getName
        |    case e: ClassCastException => "linkage:" + e.getClass.getName
        |    case e => "threw:" + e.getClass.getName
        |  }
    """.trimMargin().lines()

    /** The Scala source calling every candidate, and the package each method line belongs to. */
    private fun renderSource(candidates: List<Candidate>): Pair<String, Map<Int, String>> {
        val lines = OUTCOME_HELPER.toMutableList()
        val packageByLine = mutableMapOf<Int, String>()
        candidates.forEachIndexed { index, candidate ->
            lines += "  def p$index(): String = try { val _ = ${candidate.call}; \"ok\" } " +
                "catch { case t: Throwable => outcome(t) }"
            packageByLine[lines.size] = candidate.pkg
        }
        lines +=
            "  def run(): String = Seq(" + candidates.indices.joinToString(", ") { "p$it()" } + ").mkString(\"\\n\")"
        lines += "}"
        return lines.joinToString("\n") to packageByLine
    }

    private fun execute(
        outDir: Path,
        runtimeClasspath: List<Path>,
        candidates: List<Candidate>,
        timeout: Duration,
    ): Map<String, Outcome> {
        val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "smoke-run").apply { isDaemon = true } }
        try {
            val future = executor.submit<String> {
                ScalaOracle.invokeObjectMethod(
                    [outDir] + runtimeClasspath,
                    "$PROBE_PACKAGE.$SCALA_OBJECT",
                    "run",
                ) as String
            }
            val lines = try {
                future.get(timeout.toMillis(), TimeUnit.MILLISECONDS).lines()
            } catch (_: TimeoutException) {
                future.cancel(true)
                return candidates.associate { it.pkg to Outcome.Threw("timeout") }
            } catch (e: ExecutionException) {
                val cause = e.cause?.let { it.cause ?: it } ?: e
                return candidates.associate { it.pkg to Outcome.Linkage(cause::class.java.name) }
            }
            check(lines.size == candidates.size) { "expected ${candidates.size} outcomes, got ${lines.size}: $lines" }
            return candidates.zip(lines).associate { (candidate, line) -> candidate.pkg to parseOutcome(line) }
        } finally {
            executor.shutdownNow()
        }
    }

    private fun parseOutcome(line: String): Outcome = when {
        line == "ok" -> Outcome.Ok
        line.startsWith("threw:") -> Outcome.Threw(line.removePrefix("threw:"))
        line.startsWith("linkage:") -> Outcome.Linkage(line.removePrefix("linkage:"))
        else -> error("unrecognised smoke outcome: $line")
    }

    private fun scalaLibraryJars(): List<Path> = ScalaOracle.classpathEntries.filter {
        val name = it.fileName.toString()
        name.startsWith("scala3-library_3") || name.startsWith("scala-library")
    }
}

private class CandidateLister(private val context: Contexts.Context) {
    private val resolveFailure = DerivedSurfaceSmoke.ParamType.Other

    fun candidatesOf(tastyEntry: String): List<DerivedSurfaceSmoke.Candidate> {
        val fqn = tastyEntry.removeSuffix(".tasty").replace('/', '.')
        val pkg = fqn.substringBeforeLast('.', "")
        val found = mutableListOf<DerivedSurfaceSmoke.Candidate>()
        if (fqn.endsWith($$"$package")) {
            functions(
                context.findTopLevelModuleClass(fqn),
                pkg,
                pkg,
                fqn,
                DerivedSurfaceSmoke.Tier.FACADE_FUNCTION,
                found,
            )
        } else {
            topLevelOrNull { context.findTopLevelModuleClass(fqn) }?.let {
                functions(it, pkg, fqn, fqn, DerivedSurfaceSmoke.Tier.OBJECT_FUNCTION, found)
            }
            topLevelOrNull { context.findTopLevelClass(fqn) }?.let { constructors(it, pkg, fqn, found) }
        }
        return found
    }

    private fun topLevelOrNull(find: () -> Symbols.ClassSymbol): Symbols.ClassSymbol? = try {
        find()
    } catch (_: MemberNotFoundException) {
        null
    }

    private fun publicTerms(cls: Symbols.ClassSymbol): List<Symbols.TermSymbol> = cls
        .declarations(context)
        .toKotlinList()
        .filter { it.isPublic() && !it.isSynthetic() && it.isTerm() }
        .map { it.asTerm() }

    private fun functions(
        cls: Symbols.ClassSymbol,
        pkg: String,
        ownerPath: String,
        ownerId: String,
        tier: DerivedSurfaceSmoke.Tier,
        out: MutableList<DerivedSurfaceSmoke.Candidate>,
    ) {
        val methods = publicTerms(cls).filter { it.isMethod() && !it.isModuleVal() && it.name().toString() != "<init>" }
        for (method in methods) {
            val name = method.name().toString()
            if (method.isInline() || '$' in name || hasSameShapeSibling(method, methods)) continue
            val arguments = argumentClauses(method) ?: continue
            val path = if (ownerPath.isEmpty()) quoteScalaName(name) else "$ownerPath.${quoteScalaName(name)}"
            out += DerivedSurfaceSmoke.Candidate(
                pkg = pkg,
                tier = tier,
                id = "$ownerId.$name",
                call = path + arguments,
            )
        }
    }

    private fun constructors(
        cls: Symbols.ClassSymbol,
        pkg: String,
        fqn: String,
        out: MutableList<DerivedSurfaceSmoke.Candidate>,
    ) {
        if (cls.isModuleClass() || cls.isTrait() || cls.isAbstractClass() || cls.isEnum()) return
        if (cls.typeParams().length() > 0) return
        val constructors = publicTerms(cls).filter { it.name().toString() == "<init>" }
        for (constructor in constructors) {
            if (hasSameShapeSibling(constructor, constructors)) continue
            val arguments = argumentClauses(constructor) ?: continue
            out += DerivedSurfaceSmoke.Candidate(pkg, DerivedSurfaceSmoke.Tier.CONSTRUCTOR, fqn, "new $fqn$arguments")
        }
    }

    private fun hasSameShapeSibling(term: Symbols.TermSymbol, siblings: List<Symbols.TermSymbol>): Boolean =
        siblings.any { it !== term && it.name() == term.name() && clauseSizes(it) == clauseSizes(term) }

    private fun clauseSizes(term: Symbols.TermSymbol): List<Int> = term
        .paramSymss()
        .toKotlinList()
        .map { clause -> if (clause.isLeft()) leftOf(clause).length() else -1 }

    @Suppress("UNCHECKED_CAST")
    private fun leftOf(clause: scala.util.Either<scala.collection.immutable.List<Symbols.TermSymbol>, *>) =
        (clause as scala.util.Left<scala.collection.immutable.List<Symbols.TermSymbol>, *>).value()

    /** The call's argument lists, or null when a clause is type or context parameters or a parameter is outside the table. */
    private fun argumentClauses(term: Symbols.TermSymbol): String? {
        val clauses = term.paramSymss().toKotlinList()
        if (clauses.any { it.isRight() }) return null
        val rendered = clauses.map { argumentClause(leftOf(it).toKotlinList()) }
        return if (rendered.any { it == null }) null else rendered.joinToString("")
    }

    private fun argumentClause(parameters: List<Symbols.TermSymbol>): String? {
        if (parameters.any { it.isGivenOrUsing() }) return null
        val arguments = parameters.map { DerivedSurfaceSmoke.synthesize(paramTypeOf(it.declaredType())) }
        return if (arguments.any { it == null }) null else arguments.joinToString(", ", "(", ")")
    }

    private fun paramTypeOf(declared: Types.TypeOrMethodic): DerivedSurfaceSmoke.ParamType = try {
        when (declared) {
            is Types.Type -> paramTypeOfType(declared)
            else -> resolveFailure
        }
    } catch (_: RuntimeException) {
        resolveFailure
    }

    private fun paramTypeOfType(type: Types.Type): DerivedSurfaceSmoke.ParamType {
        val dealiased = type.dealias(context)
        return when (dealiased) {
            is Types.TypeRef -> {
                if (dealiased.isClass(context)) {
                    DerivedSurfaceSmoke.ParamType.Named(dealiased.asClass(context).displayFullName())
                } else {
                    resolveFailure
                }
            }

            is Types.AppliedType -> {
                val constructor = paramTypeOfType(dealiased.tycon())
                val args = dealiased.args().toKotlinList().map { argumentOf(it) }
                if (constructor is DerivedSurfaceSmoke.ParamType.Named) {
                    constructor.copy(
                        args = args,
                    )
                } else {
                    resolveFailure
                }
            }

            else -> {
                resolveFailure
            }
        }
    }

    private fun argumentOf(arg: Types.TypeOrWildcard): DerivedSurfaceSmoke.ParamType = when (arg) {
        is Types.Type -> paramTypeOfType(arg)
        is Types.WildcardTypeArg -> paramTypeOfType(arg.bounds().high())
        else -> resolveFailure
    }
}
