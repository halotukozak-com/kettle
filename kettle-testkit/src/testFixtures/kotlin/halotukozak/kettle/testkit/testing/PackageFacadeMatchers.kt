package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.MemberRef
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private const val FACADE_SUFFIX = $$"$package$"

/** Every reference is owned by a derived package facade, an owner whose internal name ends in `$package$`. */
fun resolveToPackageFacade(): Matcher<Collection<MemberRef>> = Matcher { refs ->
    val bypassing = refs.filterNot { it.ownerInternalName.toString().endsWith(FACADE_SUFFIX) }
    MatcherResult(
        bypassing.isEmpty(),
        {
            "every reference should resolve to a package facade (owner ending in $FACADE_SUFFIX) but " +
                "${bypassing.size} of ${refs.size} bypass it: $bypassing"
        },
        { "no reference should resolve to a package facade but all ${refs.size} do" },
    )
}

/** Asserts every reference resolves to a derived package facade; an empty collection passes. */
@IgnorableReturnValue
fun <C : Collection<MemberRef>> C.shouldAllResolveToPackageFacade(): C = apply { this should resolveToPackageFacade() }
