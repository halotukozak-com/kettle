package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 TASTY shapes real Arrow source forces Kettle to emit for the first time. Measured directly
 * from the pinned `scala3-compiler_3` in this repo -- never from recollection or from `08-RESEARCH.md`.
 * Consumed by 08-06 (applied generics, method-level type parameters) and 08-07 (nested classes). If one of
 * these fails after a Scala 3 bump, the pickler -- not this test -- is what has to change.
 *
 * ### Measured: an applied generic type in a signature position (`Applied.scala`, `unwrap`'s PARAM `b`)
 *
 * ```
 * PARAM(134) name="b"
 *   APPLIEDtpt(162) len=14
 *     IDENTtpt(111) name="Box"
 *       TYPEREF(117) name="Box"
 *         TERMREFpkg(64) name="kettle.ref"
 *     IDENTtpt(111) name="String"
 *       TYPEREF(117) name="String"
 *         TERMREF(115) name="Predef"
 *           SHAREDtype(61)              -- back-reference to java.lang.String, interned earlier
 * ```
 * The head tag is `162` (`APPLIEDtpt`) -- IDENTICAL to `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`'s own
 * head tag, confirming the DISCRIMINATOR this task exists to settle: a general signature-position applied
 * type uses the exact same node kind as the enum companion's `values: Array[Color]` result type. The one
 * real difference is that real scalac wraps each tycon/argument component in an `IDENTtpt(name)` sugar
 * node (preserving the identifier the programmer literally wrote) around the semantic `TYPEREF`, whereas
 * Kettle's existing `Scala3TreePickler.appliedType()`/`typeRef()` writer emits a bare `TYPEREF` with no
 * `IDENTtpt` wrapper. This is not a new shape 08-06 must add: it is the SAME kind of deliberate,
 * real-scalac-accepted simplification already established for constructor parameters (04-04's own class
 * KDoc: "constructor parameter types stay TYPEREF, not IDENTtpt"). No fixture in this file exercises
 * whether dotc rejects the unwrapped form; 08-06 inherits that same accepted-simplification precedent
 * rather than re-deriving it.
 *
 * A nested applied argument (`nested`'s `b: Box[Box[Int]]`) proves recursion: the inner `Box[Int]` argument
 * is a second, un-wrapped `APPLIEDtpt` (an applied compound expression never gets the `IDENTtpt` sugar
 * wrapper reserved for bare identifiers).
 *
 * ### Measured: a method-level type parameter on a DEFDEF (`Poly.scala`, `identity[A]`)
 *
 * ```
 * DEFDEF(130) name="identity"
 *   TYPEPARAM(133) name="A"
 *     TYPEBOUNDStpt(164)
 *       TYPEREF(117) name="Nothing"
 *       TYPEREF(117) name="Any"
 *   PARAM(134) name="a"
 *     ...
 * ```
 * No `PRIVATE`/`LOCAL`/variance flags -- this is byte-for-byte `Scala3TreePickler.constructorLevelTypeParam`'s
 * shape (`TYPEPARAM name TYPEBOUNDStpt(lo, hi)`, no flags), NOT `classLevelTypeParam`'s (which carries
 * `PRIVATE LOCAL [variance]`). `Scala3TreePickler.defDef()` already calls `constructorLevelTypeParam` for
 * `def.typeParams` -- so 08-06 needs no new pickler branch for this shape, only a mapper that actually
 * populates `Scala3DefDef.typeParams` for a Kotlin generic function. `TYPEPARAM` sits BEFORE `PARAM` in the
 * DEFDEF's child list, confirming `defDef`'s existing "name, then typeParams, then receiver, then clause"
 * order matches real scalac.
 *
 * A bounded parameter (`bounded[A <: CharSequence]`) uses the identical shape with the upper bound wrapped
 * in `IDENTtpt(CharSequence)` (the literally-written bound gets the same identifier sugar as `unwrap`'s
 * `Box`/`String`); the compiler-defaulted `Any` upper bound never gets that wrapper.
 *
 * An extension's OWN type parameter (`extension [A](a: A) def boxed: Box[A] = Box(a)`, compiled into the
 * file's `Poly$package` facade) combines a `TYPEPARAM` with a receiver clause for the first time:
 * ```
 * DEFDEF(130) name="boxed"
 *   TYPEPARAM(133) name="A"          -- identical shape/position rule: typeParams before the receiver
 *   PARAM(134) name="a"              -- the receiver clause
 *   APPLIEDtpt(162) ...              -- return type Box[A] -- NOTE: no EMPTYCLAUSE
 *   ...                              -- body
 *   EXTENSION(36)
 * ```
 * `boxed` is written parens-free (`def boxed:`, no `()`), so its own clause is `ExtensionGroundTruthTest`'s
 * `PARENS_FREE_EXTENSION_CLAUSE_TAGS` shape (bare `PARAM`, no trailing `EMPTYCLAUSE`) -- this measurement
 * additionally confirms the `TYPEPARAM` sits BEFORE that receiver `PARAM`, exactly mirroring the plain-method
 * ordering above.
 *
 * ### Measured: a nested class inside a class body (`Outer.scala`)
 *
 * `sealed abstract class Outer[+A, +B]` with nested `case class Inner[+A](value: A) extends Outer[A,
 * Nothing]` and `case class Other[+B](value: B) extends Outer[Nothing, B]` compiled cleanly as WRITTEN in
 * the plan (no fixture adjustment was needed for the declaration itself). Real scalac places `Inner`'s
 * ENTIRE `TYPEDEF` -- including its own synthesized companion `VALDEF`+`TYPEDEF(Inner$)` pair -- directly
 * inside `Outer`'s own `TEMPLATE`, immediately after the primary constructor `DEFDEF(<init>)`:
 * ```
 * TYPEDEF(131) name="Outer"
 *   TEMPLATE(156)
 *     TYPEPARAM(133) name="A"
 *     TYPEPARAM(133) name="B"
 *     APPLY(136) ...                  -- super() call
 *     DEFDEF(130) name="<init>"
 *     TYPEDEF(131) name="Inner"       -- the nested class itself
 *       TEMPLATE(156) ... (own members: copy, equals, productElement, MirroredMonoType, ...)
 *     VALDEF(129) name="Inner"        -- Inner's OWN companion value
 *     TYPEDEF(131) name="Inner$"      -- Inner's OWN companion module class
 *     TYPEDEF(131) name="Other"       -- the second nested class, same shape
 *     VALDEF(129) name="Other"
 *     TYPEDEF(131) name="Other$"
 *   SEALED(11)
 *   ABSTRACT(9)
 *   ANNOTATION(173) ... SourceFile
 *   ANNOTATION(173) ... Child (Inner)
 *   ANNOTATION(173) ... Child (Other)
 * ```
 * **File layout (the single most important fact this task measures):** listing every file scalac wrote for
 * `Outer.scala` shows exactly ONE `.tasty` file, `kettle/ref/Outer.tasty`, containing `Outer` AND both
 * nested classes AND both their companions. Separate `.class` files exist per JVM requirement
 * (`Outer.class`, `Outer$Inner.class`, `Outer$Inner$.class`, `Outer$Other.class`, `Outer$Other$.class`) but
 * there is NO `Outer$Inner.tasty` or `Outer$Other.tasty`. Confirmed identical on both matrix legs (3.3.8,
 * 3.8.4). This means `Scala3SourceUnit`'s one-`.tasty`-per-unit shape does NOT need to change for 08-07;
 * only `Scala3ClassDef` needs a new recursive field (e.g. `nestedClasses: List<Scala3ClassDef>`).
 *
 * **Cross-file reference.** `Outer.Inner[String]` (the plan's originally-proposed syntax) does NOT compile
 * from a sibling top-level class: `Outer` is a plain class with no companion object, so it has no stable
 * singleton path for member-selection (`.`) syntax -- real dotc rejects it with "Expected a term, but found
 * a type: Outer". The minimal accepted fixture correction is Scala's TYPE PROJECTION syntax,
 * `Outer[_, _]#Inner[String]`, which real scalac accepts and pickles as:
 * ```
 * PARAM(134) name="i"
 *   APPLIEDtpt(162)
 *     SELECTtpt(113) name="Inner"
 *       APPLIEDtpt(162)
 *         IDENTtpt(111) name="Outer"
 *         TYPEBOUNDStpt(164)     -- the `_` wildcard for A
 *         TYPEBOUNDStpt(164)     -- the `_` wildcard for B
 *     IDENTtpt(111) name="String"
 * ```
 * This is a genuinely DIFFERENT node shape from `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`'s
 * existing `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` chain (that shape is for a
 * member of an OBJECT, reached via a stable `THIS` path) -- `SELECTtpt` over an applied (wildcarded) `Outer`
 * type has no `THIS`/owner-module machinery in it at all. `NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME` is
 * therefore `false`: the measured cross-reference shape does NOT reuse the existing owner-qualified
 * `OBJECTCLASS` chain. See the class-level feasibility verdict in `08-03-SUMMARY.md`.
 *
 * ### Measured: a `@Child` argument naming a nested class child
 *
 * Both `@Child` annotations on `Outer`'s `TYPEDEF` (one per nested case class) were captured as
 * `SHAREDtype` back-references in this exact fixture -- dotc had already interned an owner-qualified
 * reference to `Inner`/`Other` earlier in the file (their own `copy`/`fromProduct`/self-type machinery)
 * and reused it by address rather than writing a fresh node at the `@Child` site. This means the FRESH
 * byte shape of a nested-class `@Child` argument is not directly observed in this run; per
 * `Scala3TreePickler`'s own invariant 1 (it never writes address back-references, always by name), Kettle's
 * own pickler cannot reuse dotc's `SHAREDtype` shortcut regardless. Structurally, a nested child's `@Child`
 * argument tag differs from `SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS` (`TYPEREF -> TERMREFpkg`) in
 * the one case where dotc's OWN choice of shape is visible elsewhere in this file (the cross-reference
 * above): a nested type has no simple package-qualified name, only an owner-qualified or projected one.
 */
class ArrowShapeGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-arrow-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    /** Compiles [source] and returns the relative paths of every file scalac wrote under the output dir. */
    private fun compileAndListFiles(fileName: String, source: String): List<String> {
        val out = Files.createTempDirectory("kettle-arrow-layout")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        return Files.walk(out).use { paths ->
            paths.filter { Files.isRegularFile(it) }.map { out.relativize(it).toString() }.toList()
        }
    }

    /** Preorder flattened tag list of the whole subtree rooted at [node] -- the cheapest shape assertion. */
    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()

        fun visit(n: AstNode) {
            into += n.tag
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    /** Depth-first search for the single DEFDEF named [defName] anywhere in [roots]. */
    private fun defDefNamed(roots: List<AstNode>, defName: String): AstNode {
        val found = mutableListOf<AstNode>()

        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found.singleOrNull() ?: error("expected exactly one DEFDEF named '$defName', found ${found.size}")
    }

    private fun findTypeDefNamed(roots: List<AstNode>, name: String): AstNode {
        val found = mutableListOf<AstNode>()

        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.TYPEDEF() && n.name == name) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found.singleOrNull() ?: error("expected exactly one TYPEDEF named '$name', found ${found.size}")
    }

    /** All non-null `.name` values reachable from [node], including through nested children. */
    private fun collectNames(node: AstNode): List<String> {
        val into = mutableListOf<String>()

        fun visit(n: AstNode) {
            n.name?.let { into += it }
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    companion object {
        //language=Scala
        private val APPLIED_SOURCE =
            """
            package kettle.ref

            class Box[+A](val value: A)

            class Applied:
              def unwrap(b: Box[String]): String = b.value
              def rewrap(b: Box[Int]): Box[Int] = b
              def nested(b: Box[Box[Int]]): Box[Int] = b.value
            """.trimIndent()

        //language=Scala
        private val POLY_SOURCE =
            """
            package kettle.ref

            class Box[+A](val value: A)

            class Poly:
              def identity[A](a: A): A = a
              def wrap[A](a: A): Box[A] = Box(a)
              def bounded[A <: CharSequence](a: A): A = a

            extension [A](a: A) def boxed: Box[A] = Box(a)
            """.trimIndent()

        /**
         * Deliberately deviates from the plan's originally-proposed `Outer.Inner[String]` cross-reference:
         * real scalac rejects that syntax ("Expected a term, but found a type: Outer") because `Outer` is a
         * plain class with no companion, so it has no stable path for `.`-selection into a member type.
         * The minimal scalac-accepted correction is a TYPE PROJECTION, `Outer[_, _]#Inner[String]` -- see
         * this class's own KDoc "Cross-file reference" section for the measured consequence.
         */
        //language=Scala
        private val OUTER_SOURCE =
            """
            package kettle.ref

            sealed abstract class Outer[+A, +B]:
              case class Inner[+A](value: A) extends Outer[A, Nothing]
              case class Other[+B](value: B) extends Outer[Nothing, B]

            class User:
              def take(o: Outer[String, Int]): Int = 0
              def takeInner(i: Outer[_, _]#Inner[String]): String = i.value
            """.trimIndent()

        /** Marks a `scala.annotation.internal.Child` annotation constructor selection, however it is referenced. */
        private const val CHILD_CTOR_MARKER: String = "scala.annotation.internal.Child"

        /** The literal measured head tag for a declared applied generic type. Assert against 04-01's own constant too. */
        const val APPLIED_TPT_TAG: Int =
            162 // TastyFormat.APPLIEDtpt() -- Scala3TreePickler.APPLIED_TYPE_TAG hardcodes 162

        /**
         * `unwrap(b: Box[String])`'s PARAM `b` type-tree subtree, preorder-flattened: `APPLIEDtpt` over an
         * `IDENTtpt`-wrapped tycon (`Box`) and an `IDENTtpt`-wrapped argument (`String`, resolved through
         * `Predef` to a `SHAREDtype` back-reference to `java.lang.String`). See this class's own KDoc for
         * the full annotated dump.
         */
        val APPLIED_SIGNATURE_PARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREFpkg(),
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREF(),
                TastyFormat.SHAREDtype(),
            )

        /** `rewrap(b: Box[Int]): Box[Int]`'s return-type tree, preorder-flattened -- same head tag, argument via `Int`. */
        val APPLIED_SIGNATURE_RETURN_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(), // Box, already interned by unwrap's own PARAM
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(), // Int, already interned inside unwrap's body
            )

        /**
         * `nested(b: Box[Box[Int]])`'s PARAM type-tree: proves recursion -- the inner `Box[Int]` argument is
         * itself a bare (non-`IDENTtpt`-wrapped) `APPLIEDtpt`, never a further compound-expression wrapper.
         */
        val APPLIED_NESTED_ARGUMENT_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
                TastyFormat.APPLIEDtpt(), // the nested Box[Int] argument -- no IDENTtpt wrapper
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
            )

        /**
         * `identity[A](a: A)`'s TYPEPARAM subtree: `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` -- NO `PRIVATE`/
         * `LOCAL`/variance flags. Matches `Scala3TreePickler.constructorLevelTypeParam`'s shape exactly, not
         * `classLevelTypeParam`'s (which carries `PRIVATE LOCAL [variance]`).
         */
        val METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.TYPEREF(), // Nothing
                TastyFormat.SHAREDtype(), // Nothing's own qualifier -- "scala" already interned by <init>'s own Unit
                TastyFormat.TYPEREF(), // Any
                TastyFormat.SHAREDtype(), // Any's own qualifier
            )

        /**
         * A method-level TYPEPARAM's flag set differs from a class-level one (`classLevelTypeParam` writes
         * `PRIVATE LOCAL [variance]`; a method-level TYPEPARAM writes none of those). 08-06 must therefore
         * use `constructorLevelTypeParam` for `Scala3DefDef.typeParams`, which `Scala3TreePickler.defDef()`
         * already does — no new pickler branch needed, only a mapper that populates the field.
         */
        const val METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL: Boolean = true

        /** Index of the TYPEPARAM node among `identity`'s DEFDEF children -- it comes before the PARAM clause. */
        const val METHOD_TYPEPARAM_POSITION: Int = 0

        /** `bounded[A <: CharSequence]`'s TYPEPARAM -- same shape, upper bound wrapped in IDENTtpt(CharSequence). */
        val BOUNDED_METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.SHAREDtype(), // Nothing, already interned
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREFpkg(),
            )

        /** `extension [A](a: A) def boxed`'s own TYPEPARAM -- identical shape to a plain method's. */
        val EXTENSION_METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.SHAREDtype(),
                TastyFormat.TYPEREF(),
                TastyFormat.SHAREDtype(),
            )

        /**
         * The FULL measured clause-marker order for `boxed`'s DEFDEF: TYPEPARAM before the receiver PARAM,
         * and — because `boxed` is written parens-free (no `()`) — no EMPTYCLAUSE at all, matching
         * `ExtensionGroundTruthTest.PARENS_FREE_EXTENSION_CLAUSE_TAGS`'s own bare-PARAM shape.
         */
        val EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS: List<Int> =
            listOf(TastyFormat.TYPEPARAM(), TastyFormat.PARAM())

        /**
         * The nested `Inner`/`Other` TYPEDEFs (plus their own companion VALDEF+TYPEDEF pairs) sit directly
         * as children of `Outer`'s own TEMPLATE, positioned after the primary constructor DEFDEF. This is
         * the ordered tag sequence of TEMPLATE's own direct children for `Outer`.
         */
        val NESTED_CLASS_TYPEDEF_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(), // A
                TastyFormat.TYPEPARAM(), // B
                TastyFormat.APPLY(), // super() call
                TastyFormat.DEFDEF(), // <init>
                TastyFormat.TYPEDEF(), // Inner (the nested class itself)
                TastyFormat.VALDEF(), // Inner's own companion value
                TastyFormat.TYPEDEF(), // Inner$ (Inner's own companion module class)
                TastyFormat.TYPEDEF(), // Other (the second nested class)
                TastyFormat.VALDEF(), // Other's own companion value
                TastyFormat.TYPEDEF(), // Other$
            )

        /**
         * Every file scalac wrote for `Outer.scala`. **The single most important fact this task measures**:
         * exactly ONE `.tasty` file exists (`kettle/ref/Outer.tasty`) carrying `Outer` AND both nested
         * classes AND both nested companions; separate `.class` files exist (JVM requires one class file
         * per nested class) but there is NO separate `.tasty` per nested class. Confirmed identical on both
         * matrix legs. This means `Scala3SourceUnit`'s one-`.tasty`-per-unit shape is UNCHANGED by 08-07;
         * only `Scala3ClassDef` needs a new recursive field.
         */
        val NESTED_CLASS_TASTY_FILE_LAYOUT: List<String> =
            listOf(
                "kettle/ref/Outer.tasty",
                "kettle/ref/Outer.class",
                "kettle/ref/Outer\$Inner.class",
                "kettle/ref/Outer\$Inner\$.class",
                "kettle/ref/Outer\$Other.class",
                "kettle/ref/Outer\$Other\$.class",
                // OUTER_SOURCE also declares User (the cross-file reference site) in the same physical file --
                // it gets its own, entirely separate .tasty, exactly like any other top-level class.
                "kettle/ref/User.tasty",
                "kettle/ref/User.class",
            )

        /**
         * `User.takeInner(i: Outer[_, _]#Inner[String])`'s PARAM type tree -- a TYPE PROJECTION
         * (`SELECTtpt` over an applied, wildcarded `Outer`), genuinely different from
         * `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`'s existing `TYPEREF -> THIS -> TYPEREF
         * <owner>$ -> TERMREFpkg` chain (that shape needs a stable singleton `THIS` path, which a plain
         * class -- as opposed to an object -- does not have).
         */
        val NESTED_CLASS_REFERENCE_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.SELECTtpt(), // Inner
                TastyFormat.APPLIEDtpt(), // Outer[_, _]
                TastyFormat.IDENTtpt(), // Outer
                TastyFormat.SHAREDtype(),
                TastyFormat.TYPEBOUNDStpt(), // the `_` wildcard for A
                TastyFormat.TYPEREF(), // Nothing
                TastyFormat.SHAREDtype(),
                TastyFormat.TYPEREF(), // Any
                TastyFormat.SHAREDtype(),
                TastyFormat.TYPEBOUNDStpt(), // the `_` wildcard for B
                TastyFormat.SHAREDtype(), // Nothing, already interned
                TastyFormat.SHAREDtype(), // Any, already interned
                TastyFormat.IDENTtpt(), // String
                TastyFormat.SHAREDtype(),
            )

        /**
         * The measured cross-reference shape (see [NESTED_CLASS_REFERENCE_TAGS]) does NOT reuse the
         * existing owner-qualified `OBJECTCLASS` (`<owner>$`) chain `ownerModuleTypeRef` already writes for
         * a member of an OBJECT: a `SELECTtpt` type projection over an applied `Outer` has no `THIS`/module
         * reference in it anywhere. 08-07 cannot reuse `ownerReference`/`ownerModuleTypeRef` unmodified for
         * a class-nested (non-companion) reference.
         */
        const val NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME: Boolean = false

        /**
         * Both `@Child` annotations on `Outer`'s own TYPEDEF, as measured in this exact fixture, are
         * `SHAREDtype` back-references (dotc had already interned an owner-qualified reference to
         * `Inner`/`Other` earlier in the file, via their own `copy`/self-type machinery, and reused it by
         * address). Per `Scala3TreePickler`'s own invariant 1 (never write an address back-reference,
         * always write the referenced node fresh by name), Kettle's own pickler cannot reuse dotc's
         * shortcut here regardless of what byte tag it happens to be -- it needs a genuinely fresh,
         * by-name-only nested-class argument shape, which -- per [NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME]
         * -- is not simply `ownerModuleTypeRef` reused. This constant records the OBSERVED tag (a
         * back-reference), not a shape 08-07 can target directly; see 08-03-SUMMARY.md's feasibility
         * verdict for what 08-07 should build instead.
         */
        val NESTED_CHILD_ARGUMENT_TAGS: List<Int> = listOf(TastyFormat.SHAREDtype())
    }

    @Test
    fun `an applied generic type in a signature position`() {
        val c = compile("Applied.scala", APPLIED_SOURCE, "kettle/ref/Applied.tasty")
        val unwrap = defDefNamed(c.tree, "unwrap")
        val paramB = unwrap.childrenWith(TastyFormat.PARAM()).single { it.name == "b" }
        val paramType = paramB.children.single()
        assertEquals(
            APPLIED_TPT_TAG,
            paramType.tag,
            "applied type in signature position drifted from measured tag:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals(
            162,
            APPLIED_TPT_TAG,
            "Scala3TreePickler.APPLIED_TYPE_TAG hardcodes 162; if scalac moved it, the pickler must move too",
        )
        assertEquals(
            APPLIED_SIGNATURE_PARAM_TAGS,
            flatTags(paramType),
            "unwrap's PARAM b type-tree shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val rewrap = defDefNamed(c.tree, "rewrap")
        val returnType = rewrap.children.first { it.tag != TastyFormat.PARAM() }
        assertEquals(
            APPLIED_SIGNATURE_RETURN_TAGS,
            flatTags(returnType),
            "rewrap's return-type shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val nested = defDefNamed(c.tree, "nested")
        val nestedParamType = nested.childrenWith(TastyFormat.PARAM()).single { it.name == "b" }.children.single()
        assertEquals(
            APPLIED_NESTED_ARGUMENT_TAGS,
            flatTags(nestedParamType),
            "nested's PARAM b type-tree shape (recursion) drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        // The discriminator: identical head tag to the enum companion's already-measured applied result type.
        assertEquals(
            EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG,
            paramType.tag,
            "a signature-position applied type must use the SAME node kind as the enum companion's " +
                "values: Array[Color] result type -- if this fails, appliedType() needs a genuinely new shape:\n" +
                AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `a method-level type parameter on a DEFDEF`() {
        val c = compile("Poly.scala", POLY_SOURCE, "kettle/ref/Poly.tasty")
        val identity = defDefNamed(c.tree, "identity")
        val typeParam = identity.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            METHOD_TYPEPARAM_TAGS,
            flatTags(typeParam),
            "identity's TYPEPARAM shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(
            typeParam.hasFlag(TastyFormat.PRIVATE()) || typeParam.hasFlag(TastyFormat.LOCAL()),
            "a method-level TYPEPARAM must carry no PRIVATE/LOCAL flags (unlike a class-level one):\n" +
                AstDecoder.render(c.asts, c.names),
        )
        assertTrue(
            METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL,
            "recorded finding: method-level TYPEPARAM flags differ from class-level",
        )

        assertEquals(
            METHOD_TYPEPARAM_POSITION,
            identity.children.indexOf(typeParam),
            "TYPEPARAM must be the first child of the DEFDEF, before the PARAM clause:\n" +
                AstDecoder.render(c.asts, c.names),
        )
        val paramIndex = identity.children.indexOfFirst { it.tag == TastyFormat.PARAM() }
        assertTrue(
            identity.children.indexOf(typeParam) < paramIndex,
            "TYPEPARAM must precede PARAM in defDef's own child order:\n" + AstDecoder.render(c.asts, c.names),
        )

        val bounded = defDefNamed(c.tree, "bounded")
        val boundedTypeParam = bounded.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            BOUNDED_METHOD_TYPEPARAM_TAGS,
            flatTags(boundedTypeParam),
            "bounded's TYPEPARAM shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        // The top-level `extension` clause compiles into the file's own $package facade, a SEPARATE
        // .tasty from the class Poly (exactly the shape ExtensionGroundTruthTest already measured for a
        // top-level extension) -- decoded here as a second file.
        val pkg = compile("Poly.scala", POLY_SOURCE, "kettle/ref/Poly\$package.tasty")
        val boxed = defDefNamed(pkg.tree, "boxed")
        val boxedTypeParam = boxed.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            EXTENSION_METHOD_TYPEPARAM_TAGS,
            flatTags(boxedTypeParam),
            "extension boxed's own TYPEPARAM shape drifted:\n" + AstDecoder.render(pkg.asts, pkg.names),
        )
        assertEquals(
            EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS,
            boxed.children.map { it.tag }.filter {
                it == TastyFormat.TYPEPARAM() || it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() ||
                    it == TastyFormat.SPLITCLAUSE()
            },
            "extension boxed's full clause-marker order (TYPEPARAM before receiver, no EMPTYCLAUSE for the " +
                "parens-free shape) drifted:\n" + AstDecoder.render(pkg.asts, pkg.names),
        )
        assertEquals(TastyFormat.EXTENSION(), boxed.children.last().tag, "EXTENSION must still be the last child")
    }

    @Test
    fun `a nested class declared inside a class body`() {
        val c = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/Outer.tasty")
        val outerTypeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Outer", outerTypeDef.name)
        val template = outerTypeDef.child(TastyFormat.TEMPLATE())!!

        assertEquals(
            NESTED_CLASS_TYPEDEF_TAGS,
            template.children.map { it.tag },
            "Outer's TEMPLATE direct-child order drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val innerTypeDef = template.childrenWith(TastyFormat.TYPEDEF()).first { it.name == "Inner" }
        assertTrue(
            innerTypeDef.child(TastyFormat.TEMPLATE()) != null,
            "nested Inner must itself be a full class TYPEDEF with its own TEMPLATE:\n" +
                AstDecoder.render(c.asts, c.names),
        )
        val innerCompanionModule = template.childrenWith(TastyFormat.TYPEDEF()).first { it.name == "Inner\$" }
        assertTrue(
            innerCompanionModule.child(TastyFormat.TEMPLATE()) != null,
            "Inner's own companion module class must also sit inside Outer's TEMPLATE:\n" +
                AstDecoder.render(c.asts, c.names),
        )

        val actualLayout = compileAndListFiles("Outer.scala", OUTER_SOURCE).sorted()
        assertEquals(
            NESTED_CLASS_TASTY_FILE_LAYOUT.sorted(),
            actualLayout,
            "Outer.scala's file layout drifted -- this is the fact 08-07's Scala3SourceUnit-vs-Scala3ClassDef " +
                "scope decision hinges on",
        )
        // Two top-level declarations (Outer, User) in one physical file -> two .tasty files, one per
        // top-level declaration. The load-bearing fact is that NEITHER nested class (Inner, Other) gets
        // its own .tasty -- both live entirely inside Outer's.
        assertEquals(
            2,
            actualLayout.count { it.endsWith(".tasty") },
            "expected exactly one .tasty per TOP-LEVEL declaration (Outer, User) -- nested classes share " +
                "Outer's, got: $actualLayout",
        )
        assertFalse(
            actualLayout.any { it.endsWith(".tasty") && (it.contains("Inner") || it.contains("Other")) },
            "no nested class may have its own .tasty file, got: $actualLayout",
        )

        // Cross-file reference from a DIFFERENT top-level class -- User has its own .tasty (see above).
        val u = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/User.tasty")
        val userTypeDef = findTypeDefNamed(u.tree, "User")
        val takeInner = userTypeDef.child(TastyFormat.TEMPLATE())!!.childrenWith(TastyFormat.DEFDEF()).single {
            it.name ==
                "takeInner"
        }
        val paramI = takeInner.childrenWith(TastyFormat.PARAM()).single { it.name == "i" }
        val paramType = paramI.children.single()
        assertEquals(
            NESTED_CLASS_REFERENCE_TAGS,
            flatTags(paramType),
            "User.takeInner's cross-file nested-class reference shape drifted:\n" + AstDecoder.render(u.asts, u.names),
        )
        val hasSelectTpt = flatTags(paramType).contains(TastyFormat.SELECTtpt())
        assertTrue(hasSelectTpt, "expected a SELECTtpt type-projection node, not an owner-qualified TYPEREF chain")
        assertFalse(
            NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME,
            "recorded finding: the measured cross-reference shape does not reuse ownerModuleTypeRef's OBJECTCLASS chain",
        )
    }

    @Test
    fun `a Child argument naming a nested class child`() {
        val c = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/Outer.tasty")
        val outerTypeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val childAnnotations =
            outerTypeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
                collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
            }
        assertEquals(
            2,
            childAnnotations.size,
            "expected one @Child annotation per nested case class (Inner, Other):\n" +
                AstDecoder.render(c.asts, c.names),
        )

        for (ann in childAnnotations) {
            val typeApply = ann.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
            val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }
            assertEquals(
                NESTED_CHILD_ARGUMENT_TAGS,
                listOf(argNode.tag),
                "nested-class @Child argument tag drifted from the measured (back-referenced) shape:\n" +
                    AstDecoder.render(c.asts, c.names),
            )
        }

        // Compared against 05-01's top-level CLASS_CHILD_ARGUMENT_TAGS -- a nested child's argument is
        // NOT the plain TYPEREF -> TERMREFpkg shape a top-level case-class child uses, because it has no
        // simple package-qualified name.
        assertFalse(
            NESTED_CHILD_ARGUMENT_TAGS == SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS,
            "a nested-class @Child argument must differ from the top-level class-child shape (05-01) -- " +
                "05-01 never measured a nested child:\n" + AstDecoder.render(c.asts, c.names),
        )
    }
}
