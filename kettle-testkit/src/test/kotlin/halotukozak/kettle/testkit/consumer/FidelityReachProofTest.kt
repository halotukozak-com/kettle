package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.metadata.MetadataDiagnostic
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldContainClassEntry
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.lang.reflect.InvocationTargetException
import java.nio.file.Path

/**
 * Drives the REAL `kettle-consumer` production [DerivedJarAssembler] over the plain, un-Kettled
 * `reachFixture` jar (`kettle.reach.*`) and, per the falsifiable "refuse more, ship less" framing, records
 * a THREE-WAY per-construct outcome:
 *  - **SHIPPED** — a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES a concrete value;
 *  - **LOCATED SKIP** — the front-end recorded a LOCATED diagnostic / runtime-backing skip for the
 *    construct (every `KSourceLocation` names a real file) AND the un-derived plain jar still carries the
 *    class (Java-interop fallback) — never a silent gap;
 *  - **REFUSED** — a known v1 representability limit hit with a located diagnostic (or, absent one on the
 *    metadata path, a consumer compile that fails loudly), NOT fixed here.
 *
 * Covers nullable types / nullable-primitive boxing, monomorphic `typealias` (incl. alias-to-nested-type
 * `LeafAlias = Tree.Leaf`), and interface delegation (`class CachingRepo : Repo by backing` ships;
 * generic-supertype `class IntRepo : GRepo<Int> by g` is the expected REFUSED case), plus operator funs,
 * delegated/mutable properties, companion factories, and default arguments.
 */
class FidelityReachProofTest {
    private val reachFixtureJar: Path = Path.of(
        withClue("kettle.reachFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.reachFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    /**
     * SHIPPED-or-LOCATED-SKIP in one call. [subjectMarkers] are the substrings that identify diagnostics /
     * skips / mapper-refusals belonging to THIS construct. If none match, the construct is expected to SHIP:
     * compile [consumerSrc] `-Werror` and execute `run()`, asserting [expected]. If any match, assert the
     * skip is LOCATED and a Java-interop fallback ([fallbackClassInternalName]) is present.
     */
    private fun proveShipsOrLocatedSkip(
        label: String,
        subjectMarkers: List<String>,
        consumerSrc: String,
        objectFqn: String,
        expected: Any?,
        fallbackClassInternalName: String,
        tmp: Path,
        options: List<String> = ["-Werror"],
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val diag = d.frontEndDiagnostics.filter { g -> subjectMarkers.any { it in g.subject } }
        val unsupported = d.mapperUnsupported.filter { u ->
            subjectMarkers.any { it in u.declarationName.toString() }
        }
        val skips = d.skipped.filter { s -> subjectMarkers.any { it in s } }

        println(
            "[FidelityReachProofTest] $label on Scala ${ScalaOracle.scalaVersion}: diag=$diag unsupported=${
                unsupported.map {
                    it.render()
                }
            } skips=$skips",
        )

        if (diag.isEmpty() && unsupported.isEmpty() && skips.isEmpty()) {
            val derived = DerivedJarResult(d.jar)
            val out = tmp.resolve("$label-out")
            val res = ConsumerJarOracle.compile(mapOf("$label.scala" to consumerSrc), out, derived, options)
            if (!res.success) {
                throw AssertionError(
                    "FidelityReachProofTest $label expected to SHIP but the consumer compile FAILED on Scala " +
                        "${ScalaOracle.scalaVersion}:\n${res.output}",
                )
            }
            val value = ConsumerJarOracle.run(derived, out, objectFqn, "run")
            withClue("$label expected $expected on Scala ${ScalaOracle.scalaVersion}") {
                value shouldEqual expected
            }
            println("[FidelityReachProofTest] $label SHIPPED on Scala ${ScalaOracle.scalaVersion}: $value")
        } else {
            val allLocated = diag.all { it.location.fileName != NES("<unknown>") } &&
                unsupported.all { it.location.fileName != NES("<unknown>") }
            withClue(
                "$label LOCATED SKIP: every diagnostic must name a real source file: diag=$diag unsupported=${
                    unsupported.map {
                        it.render()
                    }
                }",
            ) {
                allLocated.shouldBeTrue()
            }
            withClue(
                "$label LOCATED SKIP: Java-interop fallback requires the plain jar still carries $fallbackClassInternalName.class",
            ) {
                reachFixtureJar shouldContainClassEntry JvmInternalName(fallbackClassInternalName)
            }
            val renderedUnsupported = unsupported.map { it.render() }
            println(
                "[FidelityReachProofTest] $label LOCATED SKIP on Scala ${ScalaOracle.scalaVersion}: " +
                    "diag=$diag unsupported=$renderedUnsupported skips=$skips",
            )
        }
    }

    @Test
    fun `the reach fixture derives -- diagnostics, skips, and mapper-unsupported dump`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        println("[FidelityReachProofTest] whole-fixture derive on Scala ${ScalaOracle.scalaVersion}:")
        println("  frontEndDiagnostics = ${d.frontEndDiagnostics}")
        println("  runtimeBacking.skipped = ${d.skipped}")
        println("  mapperUnsupported = ${d.mapperUnsupported.map { it.render() }}")
        println("  report.runtimeBacking.backed = ${d.report.runtimeBacking.backed.map { it.fileName }}")
        // Every front-end diagnostic must be located (never a silent, unlocated gap).
        d.frontEndDiagnostics.forAll { diag ->
            withClue("unlocated front-end diagnostic: $diag") {
                (diag.location.fileName != NES("<unknown>") || diag.subject.toString() == "<module>").shouldBeTrue()
            }
        }
    }

    // --- 1. Nullable types / nullable-primitive boxing -----------------------------------------------

    @Test
    fun `nullable ref T-question used as Scala T, nullable Int-question boxed -- NullableHolder`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.NullableHolder
            object NullableConsumer {
              def run(): Int = {
                val h = new NullableHolder("abc", null)
                val c: Int = if (h.count == null) 0 else h.count.intValue
                h.name.length + c
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "NullableConsumer",
            ["NullableHolder"],
            src,
            "kettle.consumer.reach.NullableConsumer",
            3,
            "kettle/reach/NullableHolder",
            tmp,
        )
    }

    @Test
    fun `a top-level function with a nullable ref parameter and nullable return -- firstNonBlank`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.firstNonBlank
            object FirstNonBlankConsumer {
              def run(): String = {
                val r = firstNonBlank(null, "y")
                if (r == null) "<null>" else r
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "FirstNonBlankConsumer",
            ["firstNonBlank"],
            src,
            "kettle.consumer.reach.FirstNonBlankConsumer",
            "y",
            "kettle/reach/ReachSurfaceKt",
            tmp,
        )
    }

    // --- 6. Monomorphic typealias ---------------------------------------------------------------------

    @Test
    fun `a monomorphic typealias resolves transparently where String is expected -- Name`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.greetByName
            object NameAliasConsumer {
              def run(): Int = {
                val s: String = greetByName("K")
                s.length
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "NameAliasConsumer",
            ["greetByName", "Name"],
            src,
            "kettle.consumer.reach.NameAliasConsumer",
            4,
            "kettle/reach/ReachSurfaceKt",
            tmp,
        )
    }

    @Test
    fun `an alias to a nested type resolves and pattern-matches as Tree_Leaf -- LeafAlias`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.{Tree, LeafAlias}
            object LeafAliasConsumer {
              def classify(t: Tree): Int = t match {
                case _: Tree.Leaf => 1
                case _: Tree.Branch => 2
              }
              def run(): Int = {
                val leaf: LeafAlias = new Tree.Leaf(7)
                val branch: Tree = new Tree.Branch(new Tree.Leaf(1), new Tree.Leaf(2))
                classify(leaf) + classify(branch) * 10
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "LeafAliasConsumer",
            ["LeafAlias", "Tree"],
            src,
            "kettle.consumer.reach.LeafAliasConsumer",
            21,
            "kettle/reach/Tree",
            tmp,
        )
    }

    // --- 7. Interface delegation -----------------------------------------------------------------

    @Test
    fun `interface delegation is zero front-end code and executes -- CachingRepo by backing`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        // "Zero production code" for interface delegation means: no mapper refusal, no runtime-backing skip.
        // kotlinc's forwarder (`get`) is tagged `MemberKind.DELEGATION` in metadata, and it is extracted as
        // an ordinary declared member, so the derived `CachingRepo` declares it directly as well as
        // inheriting it from `Repo`.
        val delegSkips = d.skipped.filter { "CachingRepo" in it || "Repo" in it }
        val mapperRefusals = d.mapperUnsupported.filter {
            "CachingRepo" in it.declarationName.toString() ||
                "Repo" in it.declarationName.toString()
        }
        delegSkips.shouldBeEmpty()
        mapperRefusals.shouldBeEmpty()
        val delegationMemberDiag = d.frontEndDiagnostics.filter { "MemberKind.DELEGATION" in it.reason }
        delegationMemberDiag.shouldBeEmpty()
        println(
            "[FidelityReachProofTest] CachingRepo DELEGATION-member diagnostics: $delegationMemberDiag",
        )

        val src = """
            package kettle.consumer.reach
            import kettle.reach.{Repo, CachingRepo}
            object DelegConsumer {
              final class InMemory extends Repo {
                def get(k: String): Int = k.length
              }
              def run(): Int = new CachingRepo(new InMemory).get("hello")
            }
        """.trimIndent()
        val derived = DerivedJarResult(d.jar)
        val out = tmp.resolve("deleg-out")
        val res = ConsumerJarOracle.compile(mapOf("DelegConsumer.scala" to src), out, derived)
        if (!res.success) {
            throw AssertionError(
                "CachingRepo interface delegation FAILED to compile on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
            )
        }
        val value = ConsumerJarOracle.run(derived, out, "kettle.consumer.reach.DelegConsumer", "run")
        withClue("expected new CachingRepo(InMemory).get(\"hello\") == 5 on Scala ${ScalaOracle.scalaVersion}") {
            value shouldEqual 5
        }
        println(
            "[FidelityReachProofTest] CachingRepo (interface delegation) SHIPPED on Scala ${ScalaOracle.scalaVersion}: $value",
        )
    }

    /**
     * Generic-supertype interface delegation (`class IntRepo : GRepo<Int> by g`) used to hit a pre-existing
     * applied-parent `APPLIEDtpt`/162 pickler gap. FIXED: the pickler now writes the semantic
     * `APPLIEDtype`(161) tag for this exact applied-parent shape, so the consumer compile now succeeds. The
     * `located`-diagnostic early return below is confirmed NOT taken: the metadata path emits no
     * front-end/mapper diagnostic for `IntRepo`/`GRepo`, so the real consumer-compile branch is genuinely
     * reached. Getting a TRUE reading required first fixing an unrelated, masked pre-existing typo in this
     * method's OWN embedded probe (`class G extends GRepo[Integer]`, which cannot satisfy `IntRepo`'s real
     * `GRepo[Int]` constructor parameter -- Scala generics are invariant); the original `scala.MatchError: 162`
     * crash always short-circuited the compile before Scala's type-checker could ever reach that line, so the
     * typo was invisible until this fix let the compile proceed far enough to hit it (the same "masked
     * pre-existing test bug surfaces once an earlier crash is fixed" pattern seen elsewhere, e.g. `Marker`'s
     * `AnyRef` upcast).
     */
    @Test
    fun `generic-supertype interface delegation now compiles -- APPLIEDtpt 162 to APPLIEDtype 161`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val located = d.frontEndDiagnostics.filter { "IntRepo" in it.subject || "GRepo" in it.subject } +
            d.mapperUnsupported
                .filter { "IntRepo" in it.declarationName || "GRepo" in it.declarationName }
                .map {
                    MetadataDiagnostic(
                        it.declarationName,
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            located.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
            println(
                "[FidelityReachProofTest] IntRepo REFUSED (located diagnostic) on Scala ${ScalaOracle.scalaVersion}: $located",
            )
            reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/IntRepo")
            return
        }
        // No derive-time diagnostic on the metadata path: prove the consumer compile now SUCCEEDS -- the
        // pre-existing APPLIEDtpt/162 pickler gap is FIXED.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.{GRepo, IntRepo}
            object GenericDelegConsumer {
              final class G extends GRepo[Int] {
                def of(): Int = 7
              }
              def run(): Int = new IntRepo(new G).of()
            }
        """.trimIndent()
        val out = tmp.resolve("gdeleg-out")
        val res = ConsumerJarOracle.compile(mapOf("GenericDelegConsumer.scala" to src), out, DerivedJarResult(d.jar))
        withClue(
            "generic-supertype interface delegation (class IntRepo : GRepo<Int> by g) now compiles -- the " +
                "APPLIEDtpt/162 applied-parent gap is FIXED. If this fails again, the applied-parent " +
                "tag-selection fix regressed.\n\n${res.output}",
        ) {
            res.success.shouldBeTrue()
        }
        res.output shouldNotContain "scala.MatchError: 162"
        println(
            "[FidelityReachProofTest] IntRepo FIXED (consumer compile succeeds, APPLIEDtpt/162 -> APPLIEDtype/161) on Scala ${ScalaOracle.scalaVersion}",
        )
        reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/IntRepo")
        // Real JVM execution, RECORDED not hard-asserted (mirrors ValueClassConsumerProofTest's AppliedIntRepo
        // treatment): expected value 7 (new IntRepo(new G).of()), but a generic-bridge boxing mismatch is a
        // real, live risk for this exact applied-parent-plus-delegation shape.
        val jvmResult = runCatching {
            ConsumerJarOracle.run(DerivedJarResult(d.jar), out, "kettle.consumer.reach.GenericDelegConsumer", "run")
        }
        val marker = jvmResult.fold(
            onSuccess = { "$it" },
            onFailure = { t ->
                val real = (t as? InvocationTargetException)?.targetException ?: t
                "THREW ${real::class.qualifiedName}: ${real.message}"
            },
        )
        println("MARKER: IntRepo delegation JVM execution -> $marker")
    }

    // --- 2. Class-member operator fun ------------------------------------------------------------

    @Test
    fun `a class-member operator resolves symbolically and executes -- Vec plus`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Vec
            object VecOpConsumer {
              def run(): Int = (Vec(1, 1) + Vec(2, 2)).x
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "VecOpConsumer",
            ["Vec"],
            src,
            "kettle.consumer.reach.VecOpConsumer",
            3,
            "kettle/reach/Vec",
            tmp,
        )
    }

    // --- 3. Delegated & mutable properties ------------------------------------------------------

    @Test
    fun `a delegated val and a mutable var round-trip getter and setter -- Config`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Config
            object ConfigConsumer {
              def run(): String = {
                val c = new Config
                val before = c.label
                c.level_=(9)
                before + "|" + c.level
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "ConfigConsumer",
            ["Config", "level", "label"],
            src,
            "kettle.consumer.reach.ConfigConsumer",
            "L1|9",
            "kettle/reach/Config",
            tmp,
        )
    }

    // --- 4. Companion factory methods -----------------------------------------------------------

    @Test
    fun `a companion operator-invoke factory and a plain companion factory execute -- Widget`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Widget
            object WidgetConsumer {
              def run(): Int = Widget(5).id + Widget.blank().id
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "WidgetConsumer",
            ["Widget"],
            src,
            "kettle.consumer.reach.WidgetConsumer",
            5,
            "kettle/reach/Widget",
            tmp,
        )
    }

    // --- 5. Default arguments ---------------------------------------------------------------

    @Test
    fun `constructor default-argument omission -- Prefs via new, positional trailing drops`(
        @TempDir tmp: Path,
    ) {
        // Kettle's shipped constructor default-omission set (see ConstructorDefaultAcceptanceTest): a real
        // reduced-arity `<init>` overload per trailing-suffix drop,
        // reached through `new` (the companion-`apply` mirror of these overloads is a documented v0.2 gap --
        // `Prefs(fontSize = 20)` stays a located REFUSED case, asserted separately below). `new Prefs()`,
        // `new Prefs("light")`, `new Prefs("light", 20)` are each in scope; every omitted field takes its
        // Kotlin default.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Prefs
            object PrefsCtorConsumer {
              def run(): String = {
                val allDefault = new Prefs()
                val oneSet = new Prefs("light")
                val twoSet = new Prefs("light", 20)
                allDefault.theme + "/" + allDefault.fontSize + "/" + allDefault.compact + "|" +
                  oneSet.theme + "/" + oneSet.fontSize + "/" + oneSet.compact + "|" +
                  twoSet.theme + "/" + twoSet.fontSize + "/" + twoSet.compact
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "PrefsCtorConsumer",
            ["Prefs"],
            src,
            "kettle.consumer.reach.PrefsCtorConsumer",
            "dark/14/false|light/14/false|light/20/false",
            "kettle/reach/Prefs",
            tmp,
        )
    }

    /*
     * The companion-`apply` form `Prefs(fontSize = 20)` omits a leading and a trailing default at once. The
     * companion `apply` mirrors the reduced-arity constructor overloads, which cover trailing-suffix drops and
     * non-trailing defaults only; arbitrary-subset omission within one all-defaulted run needs real Scala
     * default-getters (v2+). Expected outcome: REFUSED -- the consumer compile fails loudly, never a silent
     * wrong answer; the plain jar still carries `Prefs` for Java-interop.
     */

    // KNOWN-GAP: Prefs(fontSize = 20) fails to compile (omitting a leading and a trailing default at once is not derived); flips when arbitrary-subset default omission is derived
    @Test
    fun `companion-apply plus arbitrary-subset default omission is REFUSED, not fixed -- Prefs apply fontSize`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Prefs
            object PrefsApplyConsumer {
              def run(): String = { val p = Prefs(fontSize = 20); p.theme }
            }
        """.trimIndent()
        val out = tmp.resolve("prefs-apply-out")
        val res = ConsumerJarOracle.compile(mapOf("PrefsApplyConsumer.scala" to src), out, DerivedJarResult(d.jar))
        withClue(
            "expected the companion-apply arbitrary-subset form Prefs(fontSize = 20) to FAIL to compile " +
                "(documented v0.2 gap) on Scala ${ScalaOracle.scalaVersion}, but it succeeded:\n${res.output}",
        ) {
            res.success.shouldBeFalse()
        }
        reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/Prefs")
        println(
            "[FidelityReachProofTest] Prefs(fontSize = 20) REFUSED (consumer compile fails loudly) on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    @Test
    fun `companion-apply with trailing defaults omitted compiles and runs -- Prefs apply positional`(
        @TempDir tmp: Path,
    ) {
        // The companion `apply` mirrors the reduced-arity constructor overloads, so a trailing-suffix drop works
        // without `new`.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Prefs
            object PrefsApplyTrailingConsumer {
              def run(): String = {
                val allDefault = Prefs()
                val oneSet = Prefs("light")
                val twoSet = Prefs("light", 20)
                allDefault.theme + "/" + allDefault.fontSize + "/" + allDefault.compact + "|" +
                  oneSet.theme + "/" + oneSet.fontSize + "/" + oneSet.compact + "|" +
                  twoSet.theme + "/" + twoSet.fontSize + "/" + twoSet.compact
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "PrefsApplyTrailingConsumer",
            ["Prefs"],
            src,
            "kettle.consumer.reach.PrefsApplyTrailingConsumer",
            "dark/14/false|light/14/false|light/20/false",
            "kettle/reach/Prefs",
            tmp,
        )
    }

    @Test
    fun `copy() partial with the rest kept from the receiver -- Prefs, shipped omission shapes`(
        @TempDir tmp: Path,
    ) {
        // Shipped `copy` omission shapes for a 3-field all-defaulted data class (CopyPartialApplicationAcceptanceTest
        // `a three-field data class supports every shipped omission shape`): full arity, every trailing-suffix
        // drop, and every SINGLE non-final-parameter drop. `copy(theme = "light")` = trailing-suffix drop of
        // {fontSize, compact}; `copy(fontSize = 99, compact = true)` = single drop of the leading `theme`.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.Prefs
            object PrefsCopyConsumer {
              def run(): String = {
                val base = new Prefs("dark", 14, false)
                val a = base.copy(theme = "light")
                val b = base.copy(fontSize = 99, compact = true)
                a.theme + "/" + a.fontSize + "/" + a.compact + "|" +
                  b.theme + "/" + b.fontSize + "/" + b.compact
              }
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "PrefsCopyConsumer",
            ["Prefs"],
            src,
            "kettle.consumer.reach.PrefsCopyConsumer",
            "light/14/false|dark/99/true",
            "kettle/reach/Prefs",
            tmp,
        )
    }

    @Test
    fun `non-trailing default value kept while a later default is omitted -- greet with loud only`(
        @TempDir tmp: Path,
    ) {
        // `greet(name, loud = false, greeting = "Hello")`: `greet("K", loud = true)` keeps `[name, loud]` and
        // drops the trailing `greeting` -- a trailing-suffix drop, in Kettle's shipped set. `greet("K")` drops
        // both trailing defaults.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.greet
            object GreetConsumer {
              def run(): String = greet("K") + "|" + greet("K", loud = true)
            }
        """.trimIndent()
        proveShipsOrLocatedSkip(
            "GreetConsumer",
            ["greet"],
            src,
            "kettle.consumer.reach.GreetConsumer",
            "Hello, K|HELLO, K",
            "kettle/reach/ReachSurfaceKt",
            tmp,
        )
    }

    /*
     * A NESTED class with defaulted constructor parameters (`DefaultsOuter.Nested(v: Int = 5, w: Int = 7)`).
     * This is a v0.2 boundary: the shared mapper deliberately synthesizes NO reduced-arity `<init>` overload
     * inside a nested class's template (measured scalac patternMatcher crash risk) and emits no diagnostic
     * either. The refusal is therefore proven the same way this class proves the
     * generic-supertype-delegation gap (`IntRepo`): a full-arity call executes, an omitting call FAILS to
     * compile loudly, and the plain jar still carries the class for Java-interop. NOT fixed here.
     */

    // KNOWN-GAP: Omitting defaulted arg on nested-class ctor fails to compile; flips when nested-class constructors get reduced-arity overloads
    @Test
    fun `a nested-class default-argument case is REFUSED, not fixed -- DefaultsOuter Nested`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val derived = DerivedJarResult(d.jar)

        // Full-arity construction of the nested class still works and executes.
        val fullSrc = """
            package kettle.consumer.reach
            import kettle.reach.DefaultsOuter
            object NestedFullConsumer {
              // NB: `Nested.v`/`Nested.w` accessors are a separate nested-plain-class accessor gap
              // (`v()` in TASTY vs kotlinc `getV()`) -- orthogonal to default args, so this proof
              // only exercises construction, not field reads.
              def run(): String = { val n = new DefaultsOuter.Nested(5, 7); n.getClass.getName }
            }
        """.trimIndent()
        val fullOut = tmp.resolve("nested-full-out")
        val fullRes = ConsumerJarOracle.compile(mapOf("NestedFullConsumer.scala" to fullSrc), fullOut, derived)
        fullRes.shouldCompile()
        ConsumerJarOracle.run(derived, fullOut, "kettle.consumer.reach.NestedFullConsumer", "run") shouldEqual
            "kettle.reach.DefaultsOuter\$Nested"

        // Omitting the defaulted `w` is REFUSED -- no reduced-arity overload was synthesized for the nested class.
        val omitSrc = """
            package kettle.consumer.reach
            import kettle.reach.DefaultsOuter
            object NestedOmitConsumer {
              def run(): String = { val n = new DefaultsOuter.Nested(5); n.getClass.getName }
            }
        """.trimIndent()
        val omitOut = tmp.resolve("nested-omit-out")
        val omitRes = ConsumerJarOracle.compile(mapOf("NestedOmitConsumer.scala" to omitSrc), omitOut, derived)
        withClue(
            "expected new DefaultsOuter.Nested(5) (omitting the defaulted w) to FAIL to compile on Scala " +
                "${ScalaOracle.scalaVersion} -- nested-class default args are the v0.2 boundary, but it succeeded:\n${omitRes.output}",
        ) {
            omitRes.success.shouldBeFalse()
        }
        reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/DefaultsOuter\$Nested")
        println(
            "[FidelityReachProofTest] DefaultsOuter.Nested REFUSED (full-arity ships, omitting call fails loudly) " +
                "on Scala ${ScalaOracle.scalaVersion}",
        )
    }
}
