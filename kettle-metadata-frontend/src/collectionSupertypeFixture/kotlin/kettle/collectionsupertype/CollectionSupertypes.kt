package kettle.collectionsupertype

/** Zero local members -- every member (isEmpty/contains/get/size/...) is inherited SOLELY through the
 *  unresolved `kotlin.collections.List` supertype classifier. Generalizes the bug beyond
 *  kotlinx-collections-immutable's own exercised List/MutableList/Collection/Map classifiers to List itself. */
interface BareListSupertype<E> : List<E>

/** Same shape, a DIFFERENT named classifier -- kotlinx-collections-immutable itself never exercises
 *  Set/MutableSet. */
interface BareSetSupertype<E> : Set<E>

/** Negative control: an explicitly, directly declared member on the SAME supertype shape must stay visible,
 *  correctly flagged as a genuine override, and not duplicated/shadowed by any later fix. */
interface ExplicitOverrideOnBareListSupertype<E> : List<E> {
    override val size: Int
}

/** A class whose superclass is the compiler built-in `kotlin.Throwable`. */
class ThrowableSubclass(message: String) : Throwable(message)

/** A class implementing the compiler built-in function type `kotlin.Function1`. */
class FunctionSubclass : (Int) -> String {
    override fun invoke(p1: Int): String = p1.toString()
}
