package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import tastyquery.Contexts
import tastyquery.Exceptions.MemberNotFoundException
import tastyquery.Symbols
import tastyquery.Types
import java.io.File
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
 * constructor of a public concrete class ([Tier.CONSTRUCTOR]); the read of a public property of a facade or
 * an object ([Tier.PROPERTY]). Candidates that need a widening (type
 * parameters instantiated with `Any`, a constructed instance for a class parameter) rank below the others and,
 * when they fail to compile, leave the package without a candidate instead of counting as a failure of the
 * derived surface. A member is eligible only when every parameter can be synthesised; a function with context
 * parameters, an inline function and an overloaded name with a sibling of the same parameter counts are not
 * eligible. A package without an eligible member is [Outcome.NoCandidate], with the reason in
 * [SmokeReport.noCandidateReasons]. Packages in `sideEffectPackages` are called in a child JVM.
 */
object DerivedSurfaceSmoke {
    val DEFAULT_RUN_TIMEOUT: Duration = Duration.ofMinutes(5)

    /** Packages whose entry points end the process or start a server when called (the SuspendApp packages). */
    val DEFAULT_SIDE_EFFECT_PACKAGES: Set<String> = setOf("arrow.continuations", "arrow.continuations.ktor")

    private const val RESULT_MARKER = "smoke-result:"

    private const val PROBE_PACKAGE = "kettle.smokeprobe"
    private const val SCALA_OBJECT = "SmokeMain"
    private const val MAX_COMPILE_ROUNDS = 50
    private const val CHILD_OUTPUT_GRACE_SECONDS = 10L

    enum class Tier { FACADE_FUNCTION, OBJECT_FUNCTION, CONSTRUCTOR, PROPERTY }

    /** [call] is the Scala expression that invokes the member with synthesised arguments. */
    data class Candidate(
        val pkg: String,
        val tier: Tier,
        val id: String,
        val call: String,
        /** Built with explicit `Any` type arguments or a synthesised class instance: a compile failure is then not attributed to the derived member. */
        val widened: Boolean = false,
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

        /** The call, made in a child JVM, ended the process with [status] before it could report: observed, not a failure. */
        data class Exited(val status: Int) : Outcome
    }

    data class PackageOutcome(
        val pkg: String,
        val member: String?,
        val outcome: Outcome
    )

    class SmokeReport(val results: List<PackageOutcome>, val noCandidateReasons: Map<String, String> = emptyMap()) {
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
        "scala.Double" to "0.0",
        "scala.Float" to "0.0f",
        "scala.Short" to "0.toShort",
        "scala.Byte" to "0.toByte",
        "scala.Char" to "'a'",
        "java.lang.Integer" to "Integer.valueOf(0)",
        "java.lang.Long" to "java.lang.Long.valueOf(0L)",
        "java.lang.Boolean" to "java.lang.Boolean.FALSE",
        "java.lang.Double" to "java.lang.Double.valueOf(0.0)",
        "scala.Any" to "new Object()",
        "scala.AnyRef" to "new Object()",
        "java.lang.Object" to "new Object()",
        "java.lang.CharSequence" to "\"\"",
        "java.util.Collection" to "java.util.Collections.emptyList()",
        "java.lang.Iterable" to "java.util.Collections.emptyList()",
        "kotlin.collections.Collection" to "java.util.Collections.emptyList()",
        "kotlin.collections.Iterable" to "java.util.Collections.emptyList()",
        "scala.collection.immutable.List" to "scala.collection.immutable.Nil",
        "scala.collection.immutable.Seq" to "scala.collection.immutable.Nil",
        "scala.Option" to "scala.None",
        "scala.None" to "scala.None",
        "kotlin.Unit" to "kotlin.Unit.INSTANCE",
        "java.util.List" to "java.util.Collections.emptyList()",
        "kotlin.collections.List" to "java.util.Collections.emptyList()",
        "java.util.Set" to "java.util.Collections.emptySet()",
        "kotlin.collections.Set" to "java.util.Collections.emptySet()",
        "java.util.Map" to "java.util.Collections.emptyMap()",
        "kotlin.collections.Map" to "java.util.Collections.emptyMap()",
    )

    private val ARRAY_ELEMENTS =
        setOf(
            "scala.Byte",
            "scala.Short",
            "scala.Int",
            "scala.Long",
            "scala.Float",
            "scala.Double",
            "scala.Boolean",
            "scala.Char",
            "java.lang.String",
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
        if (named.fullName == "scala.Array" && named.args.size == 1) {
            val element = named.args.single() as? ParamType.Named ?: return null
            if (element.fullName in ARRAY_ELEMENTS) return "Array.empty[${element.fullName}]"
        }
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
        .mapValues { (_, members) -> members.minWith(compareBy<Candidate>({ it.widened }, { it.tier }, { it.id })) }

    /** The representative of every package of a jar (null when it has none) and, for each package without one, why. */
    class Survey(
        val representatives: Map<String, Candidate?>,
        val noCandidateReasons: Map<String, String> = emptyMap(),
    )

    /** Every package of [derivedJar] that carries TASTY, with its representative or null. */
    fun representatives(derivedJar: Path, classpath: List<Path>): Map<String, Candidate?> =
        survey(derivedJar, classpath).representatives

    /** [representatives] together with the reason each package without a representative has none. */
    fun survey(derivedJar: Path, classpath: List<Path>): Survey {
        val tastyNames = ZipFile(derivedJar.toFile()).use { zip -> zip.tastyFiles().names.sorted() }
        val inspector = TastyInspector.open([derivedJar] + classpath + scalaLibraryJars())
        val lister = CandidateLister(inspector.context)
        val candidates = tastyNames.flatMap { entry ->
            try {
                lister.candidatesOf(entry)
            } catch (e: Exception) {
                lister.note(packageOf(entry), "tasty-unreadable:${e.javaClass.simpleName}")
                []
            }
        }
        val packages = tastyNames.map { packageOf(it) }.toSortedSet()
        val chosen = select(candidates)
        return Survey(
            representatives = packages.associateWith { chosen[it] },
            noCandidateReasons = packages.filter { it !in chosen }.associateWith { lister.reasonFor(it) },
        )
    }

    private fun packageOf(tastyEntry: String): String =
        tastyEntry.removeSuffix(".tasty").replace('/', '.').substringBeforeLast('.', "")

    /**
     * Runs the representatives of [survey]. A representative of a package in [sideEffectPackages] is called in a child JVM
     * (empty environment, [timeout] enforced) because its entry points may end the process or start a server; a child that
     * ends without reporting is [Outcome.Exited], so the exit is observed instead of assumed.
     */
    fun run(
        derivedJar: Path,
        classpath: List<Path>,
        workDir: Path,
        runtimeClasspath: List<Path> = [derivedJar] + classpath,
        survey: Survey = survey(derivedJar, classpath),
        timeout: Duration = DEFAULT_RUN_TIMEOUT,
        sideEffectPackages: Set<String> = DEFAULT_SIDE_EFFECT_PACKAGES,
    ): SmokeReport {
        val representatives = survey.representatives
        val compiled = compileRounds(representatives, derivedJar, classpath, workDir, sideEffectPackages)
        val compileFailures = compiled.compileFailures
        val widenedDropped = compiled.widenedDropped
        val active = compiled.active
        val outDir = compiled.outDir
        val ran = if (outDir != null) {
            val (isolated, inProcess) = active.withIndex().partition { it.value.pkg in sideEffectPackages }
            execute(outDir, runtimeClasspath, inProcess.map { it.value }, timeout) +
                isolated.associate { (index, candidate) ->
                    candidate.pkg to executeInChildJvm(outDir, runtimeClasspath, index, timeout)
                }
        } else {
            emptyMap()
        }
        val results = representatives.map { (pkg, candidate) ->
            val outcome = when {
                candidate == null -> Outcome.NoCandidate
                pkg in widenedDropped -> Outcome.NoCandidate
                pkg in compileFailures -> compileFailures.getValue(pkg)
                else -> ran.getValue(pkg)
            }
            PackageOutcome(pkg, candidate?.id, outcome)
        }
        val noCandidateReasons = results.filter { it.outcome == Outcome.NoCandidate }.associate {
            it.pkg to (widenedDropped[it.pkg] ?: survey.noCandidateReasons[it.pkg] ?: "unknown")
        }
        return SmokeReport(results, noCandidateReasons)
    }

    private class Compiled(
        val outDir: Path?,
        val active: List<Candidate>,
        val compileFailures: Map<String, Outcome>,
        val widenedDropped: Map<String, String>,
    )

    /** Compiles the caller, dropping the packages whose call does not compile until the rest does. */
    private fun compileRounds(
        representatives: Map<String, Candidate?>,
        derivedJar: Path,
        classpath: List<Path>,
        workDir: Path,
        sideEffectPackages: Set<String>,
    ): Compiled {
        val compileFailures = linkedMapOf<String, Outcome>()
        val widenedDropped = linkedMapOf<String, String>()
        var active = representatives.values.filterNotNull().sortedBy { it.pkg }
        var outDir: Path? = null
        var round = 0
        while (active.isNotEmpty() && round < MAX_COMPILE_ROUNDS) {
            val (source, memberByLine) = renderSource(active, sideEffectPackages)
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
                val widenedByPackage = active.filter { it.widened }.associateBy { it.pkg }
                attribution.failed.forEach { (pkg, error) ->
                    val widenedCandidate = widenedByPackage[pkg]
                    if (widenedCandidate != null) {
                        widenedDropped[pkg] = "widened-candidate-did-not-compile:${widenedCandidate.id}: ${error.cause}"
                    } else {
                        compileFailures[pkg] = Outcome.CompileFailed(error.cause)
                    }
                }
                active = active.filter { it.pkg !in compileFailures && it.pkg !in widenedDropped }
            }
        }
        return Compiled(outDir, active, compileFailures, widenedDropped)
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

    /**
     * The Scala source calling every candidate, and the package each method line belongs to. `run` calls the candidates
     * outside [sideEffectPackages]; `main` calls the one at the index given as its argument, for a child JVM.
     */
    private fun renderSource(
        candidates: List<Candidate>,
        sideEffectPackages: Set<String>,
    ): Pair<String, Map<Int, String>> {
        val lines = OUTCOME_HELPER.toMutableList()
        val packageByLine = mutableMapOf<Int, String>()
        candidates.forEachIndexed { index, candidate ->
            // A named val: `val _ = call` is a pattern and scalac warns E121 when the call returns a sealed library type.
            lines += "  def p$index(): String = try { val called = ${candidate.call}; \"ok\" } " +
                "catch { case t @ (_: Exception | _: Error) => outcome(t) }"
            packageByLine[lines.size] = candidate.pkg
        }
        val inProcess = candidates.indices.filter { candidates[it].pkg !in sideEffectPackages }
        lines += "  def run(): String = Seq(" + inProcess.joinToString(", ") { "p$it()" } + ").mkString(\"\\n\")"
        lines += "  def main(args: Array[String]): Unit = {"
        lines += "    val result = args(0).toInt match {"
        candidates.indices.forEach { lines += "      case $it => p$it()" }
        lines += "    }"
        lines += "    println(\"$RESULT_MARKER\" + result)"
        lines += "  }"
        lines += "}"
        return lines.joinToString("\n") to packageByLine
    }

    /** Calls the candidate at [index] in a fresh JVM with an empty environment and reads what it reports. */
    private fun executeInChildJvm(
        outDir: Path,
        runtimeClasspath: List<Path>,
        index: Int,
        timeout: Duration,
    ): Outcome {
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val classpath = ([outDir] + runtimeClasspath + scalaLibraryJars()).joinToString(File.pathSeparator)
        val builder = ProcessBuilder(java, "-cp", classpath, "$PROBE_PACKAGE.$SCALA_OBJECT", index.toString())
            .redirectErrorStream(true)
        builder.environment().clear()
        val process = builder.start()
        val output = Executors.newSingleThreadExecutor { task -> Thread(task, "smoke-child").apply { isDaemon = true } }
        try {
            val captured = output.submit<String> { process.inputStream.bufferedReader().readText() }
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return Outcome.Threw("timeout")
            }
            val reported = captured
                .get(CHILD_OUTPUT_GRACE_SECONDS, TimeUnit.SECONDS)
                .lines()
                .lastOrNull { it.startsWith(RESULT_MARKER) }
            return if (reported ==
                null
            ) {
                Outcome.Exited(process.exitValue())
            } else {
                parseOutcome(reported.removePrefix(RESULT_MARKER))
            }
        } finally {
            output.shutdownNow()
        }
    }

    private fun execute(
        outDir: Path,
        runtimeClasspath: List<Path>,
        candidates: List<Candidate>,
        timeout: Duration,
    ): Map<String, Outcome> {
        if (candidates.isEmpty()) return emptyMap()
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
    private val tally = mutableMapOf<String, MutableMap<String, Int>>()

    /** The rendered argument lists of one call and whether it needed a widening (explicit `Any` type arguments, a synthesised instance). */
    private class Rendered(val text: String, val widened: Boolean)

    /** State of the rendering of one call: set while its parameters are resolved. */
    private var widening = false
    private var blocker: String? = null

    fun note(pkg: String, cause: String) {
        tally.getOrPut(pkg) { linkedMapOf() }.merge(cause, 1, Int::plus)
    }

    fun reasonFor(pkg: String): String {
        val causes = tally[pkg]
            .orEmpty()
            .entries
            .sortedWith(compareBy({ -it.value }, { it.key }))
            .take(4)
        if (causes.isEmpty()) {
            return "no-public-callable-member: no public function, object function or " +
                "concrete class constructor in the package"
        }
        return causes.joinToString("; ") { "${it.key} x${it.value}" }
    }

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
            val topLevelClass = topLevelOrNull { context.findTopLevelClass(fqn) }
            // A Kotlin object is a class plus an instance value held by a synthetic holder, not a module class.
            val objectClass = topLevelOrNull { context.findTopLevelModuleClass(fqn) }
                ?: topLevelClass?.takeIf {
                    topLevelOrNull { context.findTopLevelModuleClass($$"$$fqn$object$package") } != null
                }
            objectClass?.let { functions(it, pkg, fqn, fqn, DerivedSurfaceSmoke.Tier.OBJECT_FUNCTION, found) }
            topLevelClass?.let { constructors(it, pkg, fqn, found) }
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
            if (method.isInline()) {
                note(pkg, "inline-function")
                continue
            }
            if ('$' in name) {
                note(pkg, "synthetic-name-function")
                continue
            }
            if (hasSameShapeSibling(method, methods)) {
                note(pkg, "same-shape-overload")
                continue
            }
            val arguments = argumentClauses(method, pkg) ?: continue
            val path = if (ownerPath.isEmpty()) quoteScalaName(name) else "$ownerPath.${quoteScalaName(name)}"
            out += DerivedSurfaceSmoke.Candidate(
                pkg = pkg,
                tier = tier,
                id = "$ownerId.$name",
                call = path + arguments.text,
                widened = arguments.widened,
            )
        }
        propertyCandidates(cls, pkg, ownerPath, ownerId, out)
    }

    /** Reads of the public properties of a facade or object: the lowest tier, used when a package has nothing to call. */
    private fun propertyCandidates(
        cls: Symbols.ClassSymbol,
        pkg: String,
        ownerPath: String,
        ownerId: String,
        out: MutableList<DerivedSurfaceSmoke.Candidate>,
    ) {
        val properties = publicTerms(cls).filter {
            !it.isMethod() && !it.isModuleVal() && !it.isGivenOrUsing() && '$' !in it.name().toString()
        }
        for (property in properties) {
            val name = property.name().toString()
            val path = if (ownerPath.isEmpty()) quoteScalaName(name) else "$ownerPath.${quoteScalaName(name)}"
            out += DerivedSurfaceSmoke.Candidate(pkg, DerivedSurfaceSmoke.Tier.PROPERTY, "$ownerId.$name", path)
        }
    }

    private fun constructors(
        cls: Symbols.ClassSymbol,
        pkg: String,
        fqn: String,
        out: MutableList<DerivedSurfaceSmoke.Candidate>,
    ) {
        if (cls.isModuleClass()) return
        when {
            cls.isTrait() -> return note(pkg, "interface-or-trait-only")
            cls.isEnum() -> return note(pkg, "enum-only")
            cls.isAbstractClass() -> return note(pkg, "abstract-class-only")
        }
        val constructors = publicTerms(cls).filter { it.name().toString() == "<init>" }
        if (constructors.isEmpty()) note(pkg, "no-public-constructor")
        val typeArguments = cls.typeParams().length()
        val typeArgumentText = if (typeArguments > 0) List(typeArguments) { "Any" }.joinToString(", ", "[", "]") else ""
        for (constructor in constructors) {
            if (hasSameShapeSibling(constructor, constructors)) {
                note(pkg, "same-shape-overload")
                continue
            }
            val arguments = argumentClauses(constructor, pkg) ?: continue
            out += DerivedSurfaceSmoke.Candidate(
                pkg,
                DerivedSurfaceSmoke.Tier.CONSTRUCTOR,
                fqn,
                "new $fqn$typeArgumentText${arguments.text}",
                widened = arguments.widened || typeArguments > 0,
            )
        }
    }

    private fun hasSameShapeSibling(term: Symbols.TermSymbol, siblings: List<Symbols.TermSymbol>): Boolean =
        siblings.any { it !== term && it.name() == term.name() && clauseSizes(it) == clauseSizes(term) }

    private fun clauseSizes(term: Symbols.TermSymbol): List<Int> = term
        .paramSymss()
        .toKotlinList()
        .map { clause -> if (clause.isLeft()) leftOf(clause).length() else -1 }

    private fun leftOf(clause: scala.util.Either<scala.collection.immutable.List<Symbols.TermSymbol>, *>) =
        (clause as scala.util.Left<scala.collection.immutable.List<Symbols.TermSymbol>, *>).value()

    private fun rightOf(clause: scala.util.Either<scala.collection.immutable.List<Symbols.TermSymbol>, *>) =
        (clause as scala.util.Right<*, *>).value() as scala.collection.immutable.List<*>

    /**
     * The call's argument lists, or null (with the cause noted for [pkg]) when a clause is context parameters or a parameter is
     * outside the table. A type-parameter clause is instantiated with `Any` and marks the call as widened.
     */
    private fun argumentClauses(term: Symbols.TermSymbol, pkg: String): Rendered? = try {
        renderClauses(term, pkg)
    } catch (e: Exception) {
        note(pkg, "tasty-unreadable:${e.javaClass.simpleName}")
        null
    }

    private fun renderClauses(term: Symbols.TermSymbol, pkg: String): Rendered? {
        widening = false
        blocker = null
        val clauses = term.paramSymss().toKotlinList()
        val rendered = mutableListOf<String>()
        for (clause in clauses) {
            if (clause.isRight()) {
                widening = true
                rendered += List(rightOf(clause).length()) { "Any" }.joinToString(", ", "[", "]")
                continue
            }
            val parameters = leftOf(clause).toKotlinList()
            if (parameters.any { it.isGivenOrUsing() }) {
                note(pkg, "context-parameters")
                return null
            }
            val text = argumentClause(parameters)
            if (text == null) {
                note(pkg, blocker ?: "param-type-outside-table:unknown")
                return null
            }
            rendered += text
        }
        return Rendered(rendered.joinToString(""), widening)
    }

    private fun argumentClause(parameters: List<Symbols.TermSymbol>): String? {
        val arguments = mutableListOf<String>()
        for ((index, parameter) in parameters.withIndex()) {
            val declared = parameter.declaredType()
            if (declared is Types.RepeatedType && index == parameters.lastIndex) continue
            arguments += expressionFor(declared, 0) ?: return null
        }
        return arguments.joinToString(", ", "(", ")")
    }

    /** The expression for a parameter of [declared]: the closed table first, then a widening (type parameter as `Any`, object, constructible class). */
    private fun expressionFor(declared: Types.TypeOrMethodic, depth: Int): String? {
        DerivedSurfaceSmoke.synthesize(paramTypeOf(declared))?.let { return it }
        val type = declared as? Types.Type
        if (type == null) {
            blocker = "param-type-outside-table:method-type"
            return null
        }
        return try {
            widenedInstance(type, depth)
        } catch (e: Exception) {
            blocker = "param-type-outside-table:tasty-unreadable:${e.javaClass.simpleName}"
            null
        }
    }

    private fun widenedInstance(type: Types.Type, depth: Int): String? {
        if (type is Types.ByNameType) return expressionFor(type.resultType(), depth)
        if (type is Types.RepeatedType) {
            blocker = "param-type-outside-table:vararg-not-last"
            return null
        }
        val dealiased = try {
            type.dealias(context)
        } catch (_: Exception) {
            blocker = "param-type-outside-table:unresolvable"
            return null
        }
        if (dealiased !is Types.TypeRef) {
            blocker = "param-type-outside-table:${describe(dealiased)}"
            return null
        }
        val symbol = dealiased.optSymbol(context)
        if (symbol.isDefined() && symbol.get() is Symbols.TypeParamSymbol) {
            widening = true
            return "new Object()"
        }
        if (!dealiased.isClass(context)) {
            blocker = "param-type-outside-table:${describe(dealiased)}"
            return null
        }
        return classInstance(dealiased.asClass(context), depth)
    }

    private fun classInstance(cls: Symbols.ClassSymbol, depth: Int): String? {
        val name = cls.displayFullName()
        return when {
            cls.isModuleClass() -> name.also { widening = true }

            cls.isTrait() || cls.isAbstractClass() -> {
                blocker = "param-type-outside-table:interface-or-abstract:$name"
                null
            }

            cls.isEnum() || cls.typeParams().length() > 0 -> {
                blocker = "param-type-outside-table:$name"
                null
            }

            depth >= 2 -> {
                blocker = "param-type-outside-table:$name (nesting)"
                null
            }

            else -> constructInstance(cls, name, depth)
        }
    }

    private fun constructInstance(
        cls: Symbols.ClassSymbol,
        name: String,
        depth: Int
    ): String? {
        val constructors = publicTerms(cls).filter { it.name().toString() == "<init>" }
        val saved = blocker
        for (constructor in constructors) {
            if (constructor.paramSymss().toKotlinList().any { it.isRight() }) continue
            val clauses = constructor.paramSymss().toKotlinList()
            val rendered = mutableListOf<String>()
            var failed = false
            for (clause in clauses) {
                val parameters = leftOf(clause).toKotlinList()
                if (parameters.any { it.isGivenOrUsing() }) {
                    failed = true
                    break
                }
                val arguments = parameters.map { expressionFor(it.declaredType(), depth + 1) }
                if (arguments.any { it == null }) {
                    failed = true
                    break
                }
                rendered += arguments.joinToString(", ", "(", ")")
            }
            if (!failed) {
                widening = true
                blocker = saved
                return "new $name${rendered.joinToString("")}"
            }
        }
        blocker = "param-type-outside-table:no-constructible-constructor:$name"
        return null
    }

    private fun describe(type: Types.Type): String = when (type) {
        is Types.AppliedType ->
            "applied:" +
                (type.tycon() as? Types.TypeRef)?.takeIf { it.isClass(context) }?.asClass(context)?.displayFullName()

        is Types.TypeRef -> type.name().toString()

        else -> type.javaClass.simpleName
    }

    private fun paramTypeOf(declared: Types.TypeOrMethodic): DerivedSurfaceSmoke.ParamType = try {
        when (declared) {
            is Types.Type -> paramTypeOfType(declared)
            else -> resolveFailure
        }
    } catch (_: Exception) {
        resolveFailure
    }

    private fun paramTypeOfType(type: Types.Type): DerivedSurfaceSmoke.ParamType {
        val dealiased = type.dealias(context)
        return when (dealiased) {
            is Types.TypeRef -> {
                val symbol = dealiased.optSymbol(context)
                if (dealiased.isClass(context)) {
                    DerivedSurfaceSmoke.ParamType.Named(dealiased.asClass(context).displayFullName())
                } else if (symbol.isDefined() && symbol.get() is Symbols.TypeParamSymbol) {
                    widening = true
                    DerivedSurfaceSmoke.ParamType.Named("scala.Any")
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
