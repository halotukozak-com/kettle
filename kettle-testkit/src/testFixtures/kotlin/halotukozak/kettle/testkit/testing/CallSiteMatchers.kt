package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.MemberRef
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** At least one reference targets exactly `owner.name` with the given descriptor. */
fun referenceMember(
    ownerInternalName: String,
    name: String,
    descriptor: String
): Matcher<Collection<MemberRef>> = Matcher { refs ->
    MatcherResult(
        refs.any {
            it.ownerInternalName.toString() == ownerInternalName &&
                it.name.toString() == name &&
                it.descriptor.toString() == descriptor
        },
        {
            "references should include $ownerInternalName.$name$descriptor but none of the " +
                "${refs.size} references does: $refs"
        },
        { "references should not include $ownerInternalName.$name$descriptor but one does" },
    )
}

/** No reference is owned by [ownerInternalName]. */
fun referenceNoMemberOf(ownerInternalName: String): Matcher<Collection<MemberRef>> = Matcher { refs ->
    val hits = refs.filter { it.ownerInternalName.toString() == ownerInternalName }
    MatcherResult(
        hits.isEmpty(),
        { "no reference should target $ownerInternalName but ${hits.size} of ${refs.size} do: $hits" },
        { "some reference should target $ownerInternalName but none of the ${refs.size} does" },
    )
}

/** Asserts a reference targets exactly `owner.name` with [descriptor]. */
@IgnorableReturnValue
fun <C : Collection<MemberRef>> C.shouldReferenceMember(
    ownerInternalName: String,
    name: String,
    descriptor: String,
): C = apply { this should referenceMember(ownerInternalName, name, descriptor) }

/** Asserts no reference is owned by [ownerInternalName]. */
@IgnorableReturnValue
infix fun <C : Collection<MemberRef>> C.shouldNotReferenceOwner(ownerInternalName: String): C =
    apply { this should referenceNoMemberOf(ownerInternalName) }
