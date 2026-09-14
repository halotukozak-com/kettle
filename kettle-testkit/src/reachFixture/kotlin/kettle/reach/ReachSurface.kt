package kettle.reach

/**
 * Phase 24 / 24-05-PLAN.md (CPARITY-06, the XS-S v1.1 fidelity-reach batch): the `reachFixture` surface as
 * a plain, un-Kettled Kotlin library -- NO `dev.kettle` anywhere (`ReachFixtureHygieneTest` grep-asserts
 * this). Every construct here is layered onto the consumer path from a SINGLE plain-kotlinc jar and run
 * rung-3 (real Scala 3 consumer, `-Werror`, real JVM execution) on BOTH matrix legs by
 * `FidelityReachProofTest`, with `FidelityReachDifferentialTest` proving the metadata front-end produces
 * the same normalized `KModule` as the shipped IR-plugin oracle for every one.
 *
 * Per the falsifiable "refuse more, ship less" framing: a construct that clears the rung-3 bar is SHIPPED;
 * one that does not becomes a LOCATED skip-with-warning + Java-interop fallback, recorded per-construct in
 * `24-05-SUMMARY.md` -- never a silent gap.
 *
 * Package `kettle.reach` is deliberately distinct from every prior fixture package (`kettle.sample`,
 * `kettle.core`, `kettle.dataenum`, `kettle.extctx`, `kettle.signed`, `kettle.mrjar`, `kettle.nested`,
 * `kettle.skew`) so all fixture jars can coexist on one classpath.
 */

// --- 1. Nullable types / nullable-primitive boxing (FIDELITY-03) --------------------------------------
// KmType.isNullable is first-class and per-position. The mapper maps reference `T?` -> `T` and a nullable
// primitive (`Int?`) -> the boxed `java.lang.Integer`. Top-level plain-class accessors are proven to work
// (24-04): `NullableHolder.name` compiles to `getName()`.
class NullableHolder(val name: String?, val count: Int?)

/** Nullable parameter + nullable reference return on a top-level function (no `kotlin.collections` use). */
fun firstNonBlank(a: String?, b: String?): String? = when {
    a != null && a.isNotBlank() -> a
    b != null && b.isNotBlank() -> b
    else -> null
}

// --- 6. Monomorphic typealias (TYPEALIAS-01/02) -----------------------------------------------------
// KmTypeAlias is native; MetadataTypeMapper reads `.classifier` (the expanded target). Monomorphic only.
typealias Name = String

sealed class Tree {
    class Leaf(val n: Int) : Tree()

    class Branch(val l: Tree, val r: Tree) : Tree()
}

/** Alias-to-nested-type -- the 24-01-dependent case: `Tree.Leaf`'s dot-joined metadata classifier routes
 *  through the `MetadataTypeMapper.classifierRef` normalization 24-01 landed. */
typealias LeafAlias = Tree.Leaf

/** A top-level function whose parameter and return are the monomorphic alias `Name` -- proves the alias
 *  resolves transparently where `String` is expected. */
fun greetByName(who: Name): Name = "hi $who"

// --- 7. Interface delegation (DELEG-01) -------------------------------------------------------------
// The IR path is literally zero production code -- kotlinc's DELEGATED_MEMBER forwarders are ordinary
// members with real bodies; the synthetic `$$delegate_0` field is not a Kotlin source property so it is
// naturally absent from KmClass.properties. The metadata path should be zero-code too.
interface Repo {
    fun get(k: String): Int
}

class CachingRepo(private val backing: Repo) : Repo by backing

/** Generic-supertype delegation (`by GRepo<Int>`) -- per 24-RESEARCH.md #7 row 7 this hits the pre-existing
 *  applied-parent `APPLIEDtpt`/162 pickler gap and is expected to be REFUSED (located), NOT fixed. */
interface GRepo<T> {
    fun of(): T
}

class IntRepo(private val g: GRepo<Int>) : GRepo<Int> by g

// --- 2. Class-member operator fun (FIDELITY-02) ---------------------------------------------------
// KmFunction.isOperator is read by MetadataMemberExtractor (~127). Phase 22 shipped only the EXTENSION
// operator alias; the class-member alias is RuntimeBackingKind.OPERATOR_ALIAS patched onto the root class
// -- a front-end spec-population question, not a mapper/emitter change.
data class Vec(val x: Int, val y: Int) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y)
}

// --- 3. Delegated & mutable properties (FIDELITY-04) --------------------------------------------
// KmProperty.isVar -> isMutable. A delegated property is an ordinary KmProperty; kotlinc's synthetic
// `$$delegate_0` field is not a Kotlin source property so it is naturally absent from KmClass.properties.
class Config {
    var level: Int = 1

    val label: String by lazy { "L" + level }
}

// --- 4. Companion factory methods (FIDELITY-05) ------------------------------------------------
// A `companion object { operator fun invoke }` is #2's invoke->apply alias on a companion member.
class Widget private constructor(val id: Int) {
    companion object {
        operator fun invoke(id: Int) = Widget(id)

        fun blank() = Widget(0)
    }
}

// --- 5. Default arguments (DEFARG / FIDELITY-01) ------------------------------------------------
// KmValueParameter.declaresDefaultValue -> hasDefault. Metadata carries the flag, not the expression --
// all Kettle needs. Top-level classes only; nested-class default args stay refused (the v1.1 boundary).
data class Prefs(
    val theme: String = "dark",
    val fontSize: Int = 14,
    val compact: Boolean = false,
)

/**
 * `loud` is deliberately BEFORE the trailing `greeting` so `greet("K", loud = true)` is a genuine
 * *non-trailing* value kept while a later defaulted parameter is omitted -- the exact shape
 * `FidelityReachProofTest` exercises. Kettle's shipped default-omission set (14-DEFARG-VERDICT.md /
 * `CopyPartialApplicationAcceptanceTest`) is: full arity, every trailing-suffix drop, and every SINGLE
 * non-final-parameter drop. `greet("K", loud = true)` keeps `[name, loud]` and drops the trailing
 * `greeting` -- a trailing-suffix drop, in scope.
 */
fun greet(
    name: String,
    loud: Boolean = false,
    greeting: String = "Hello",
): String {
    val base = "$greeting, $name"
    return if (loud) base.uppercase() else base
}

/** A NESTED class with defaulted constructor parameters -- per 24-RESEARCH.md #7 row 5 this stays REFUSED
 *  (nested-class default args are out of v1.1 scope). `FidelityReachProofTest` asserts the located refusal. */
class DefaultsOuter {
    class Nested(val v: Int = 5, val w: Int = 7)
}
