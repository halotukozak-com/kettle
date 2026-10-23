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
