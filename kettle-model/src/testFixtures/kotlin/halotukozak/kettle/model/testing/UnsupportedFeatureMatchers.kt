package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.intermediate.UnsupportedFeature
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private fun Iterable<UnsupportedFeature>.rendered(): List<String> = map { it.render() }

/** Exactly one feature with [construct] is present. */
fun haveSingleRefusal(construct: UnsupportedConstruct): Matcher<Iterable<UnsupportedFeature>> = Matcher { features ->
    val found = features.count { it.construct == construct }
    MatcherResult(
        found == 1,
        {
            "expected exactly one refusal with construct $construct but found $found\n" +
                "refusals were: ${features.rendered()}"
        },
        { "expected not exactly one refusal with construct $construct\nrefusals were: ${features.rendered()}" },
    )
}

/** Exactly [count] features with [construct] are present. */
fun haveRefusals(construct: UnsupportedConstruct, count: Int,): Matcher<Iterable<UnsupportedFeature>> =
    Matcher { features ->
        val found = features.count { it.construct == construct }
        MatcherResult(
            found == count,
            {
                "expected $count refusal(s) with construct $construct but found $found\n" +
                    "refusals were: ${features.rendered()}"
            },
            { "expected not $count refusal(s) with construct $construct\nrefusals were: ${features.rendered()}" },
        )
    }

/** No feature is present. */
fun haveNoRefusals(): Matcher<Iterable<UnsupportedFeature>> = Matcher { features ->
    val rendered = features.rendered()
    MatcherResult(
        rendered.isEmpty(),
        { "expected no refusals but found ${rendered.size}:\n${rendered.joinToString("\n")}" },
        { "expected at least one refusal but there were none" },
    )
}

/** The feature has [construct]. */
fun haveConstruct(construct: UnsupportedConstruct): Matcher<UnsupportedFeature> = Matcher { feature ->
    MatcherResult(
        feature.construct == construct,
        { "expected construct $construct but was ${feature.construct}:\n${feature.render()}" },
        { "expected construct other than $construct:\n${feature.render()}" },
    )
}

/** The feature is located at [location]. */
fun beLocatedAt(location: KSourceLocation): Matcher<UnsupportedFeature> = Matcher { feature ->
    MatcherResult(
        feature.location == location,
        { "expected location $location but was ${feature.location}:\n${feature.render()}" },
        { "expected location other than $location:\n${feature.render()}" },
    )
}

/** Asserts exactly one feature has [construct] and returns it. */
@IgnorableReturnValue
infix fun Iterable<UnsupportedFeature>.shouldHaveSingleRefusal(construct: UnsupportedConstruct): UnsupportedFeature {
    this should haveSingleRefusal(construct)
    return single { it.construct == construct }
}

/** Asserts exactly [count] features have [construct]. */
fun Iterable<UnsupportedFeature>.shouldHaveRefusals(construct: UnsupportedConstruct, count: Int) {
    this should haveRefusals(construct, count)
}

/** Asserts there are no features. */
fun Iterable<UnsupportedFeature>.shouldHaveNoRefusals() {
    this should haveNoRefusals()
}

/** Asserts the feature has [construct]. */
@IgnorableReturnValue
infix fun UnsupportedFeature.shouldHaveConstruct(construct: UnsupportedConstruct): UnsupportedFeature =
    apply { this should haveConstruct(construct) }

/** Asserts the feature is located at [location]. */
@IgnorableReturnValue
infix fun UnsupportedFeature.shouldBeLocatedAt(location: KSourceLocation): UnsupportedFeature =
    apply { this should beLocatedAt(location) }
