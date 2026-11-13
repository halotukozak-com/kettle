package halotukozak.kettle.mapper.testing

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun Iterable<Scala3DefDef>.names(): List<String> = map { it.name.toString() }

/** At least one method is named [name]. */
fun declareMethodNamed(name: NonEmptyString): Matcher<Iterable<Scala3DefDef>> = Matcher { methods ->
    MatcherResult(
        methods.any { it.name == name },
        { "expected a method named $name but methods were: ${methods.names()}" },
        { "expected no method named $name but methods were: ${methods.names()}" },
    )
}

/** Asserts at least one method is named [name]. */
infix fun Iterable<Scala3DefDef>.shouldDeclareMethodNamed(name: NonEmptyString) {
    this should declareMethodNamed(name)
}

/** Asserts no method is named [name]. */
infix fun Iterable<Scala3DefDef>.shouldHaveNoMethodNamed(name: NonEmptyString) {
    this shouldNot declareMethodNamed(name)
}
