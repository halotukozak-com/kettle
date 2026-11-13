package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

/** The forwarder is vararg-shaped, so it carries the element type; the failure text carries the forwarder. */
fun haveVarargElement(): Matcher<RuntimeBackingSpec.Forwarder> = Matcher { forwarder ->
    MatcherResult(
        forwarder.varargElementInternalName != null,
        { "expected a vararg element internal name but it was null, forwarder was: $forwarder" },
        {
            "expected no vararg element internal name but it was ${forwarder.varargElementInternalName}, " +
                "forwarder was: $forwarder"
        },
    )
}

/** Asserts the forwarder carries a vararg element internal name. */
@IgnorableReturnValue
fun RuntimeBackingSpec.Forwarder.shouldHaveVarargElement(): RuntimeBackingSpec.Forwarder =
    apply { this should haveVarargElement() }

/** Asserts the forwarder carries no vararg element internal name. */
@IgnorableReturnValue
fun RuntimeBackingSpec.Forwarder.shouldHaveNoVarargElement(): RuntimeBackingSpec.Forwarder =
    apply { this shouldNot haveVarargElement() }
