package kettle.nested

/**
 * Phase 24 / 24-01-PLAN.md: the nested-classifier fixture. Three shapes that all route a DOT-joined
 * metadata classifier name through `MetadataTypeMapper.classifierRef`'s resolve call site
 * (24-RESEARCH.md §5), the same shape Arrow's real `Either.Left`/`Ior.Both` nested sealed subclasses force:
 *
 *  1. A nested sealed-subclass hierarchy (`Tree.Leaf`/`Tree.Branch`) -- the Either/Ior shape.
 *  2. A nested class (`Node.Impl`) used as a declared supertype of a top-level class (`Wrapper`).
 *  3. A monomorphic `typealias` to a nested type (`Alias = Tree.Leaf`).
 *
 * A plain, un-Kettled kotlinc-built library -- no `dev.kettle` anywhere (`NestedClassifierFixtureHygieneTest`
 * grep-asserts this).
 */

interface Node {
    /** A nested (non-inner) class implementing its own enclosing interface -- `open` so [Wrapper] below can
     *  extend it, exercising a NESTED class used as a DECLARED SUPERTYPE. */
    open class Impl(val value: Int) : Node
}

/** Extends the NESTED `Node.Impl`, not the top-level `Node` -- `MetadataClassExtractor.extractClass`'s
 *  supertype partition resolves `Node.Impl`'s dot-joined metadata name, and building this class's own
 *  `superClass` `KTypeRef` routes through `MetadataTypeMapper.classifierRef`'s resolve call site. */
class Wrapper(value: Int) : Node.Impl(value) {
    fun describe(): String = "wrapped($value)"
}

/** A nested sealed-subclass hierarchy -- structurally identical to Arrow's `Either.Left`/`Either.Right`
 *  (`Ior.Left`/`Ior.Right`/`Ior.Both`): both leaves are declared INSIDE the sealed parent, so
 *  `KmClass.sealedSubclasses` reports them dot-joined (`"kettle/nested/Tree.Leaf"`). */
sealed class Tree {
    class Leaf(val value: Int) : Tree()

    class Branch(val left: Tree, val right: Tree) : Tree()
}

/** A monomorphic `typealias` to a NESTED type -- its `expandedType.classifier` is the SAME dot-joined
 *  `"kettle/nested/Tree.Leaf"` name, routing through the identical `classifierRef` resolve call site. */
typealias Alias = Tree.Leaf
