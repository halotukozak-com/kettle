package dev.kettle.testkit

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun DeclaredMember.methodSignature(): String = "$name$descriptor"

private fun DeclaredMember.fieldSignature(): String = "$name:$descriptor"

fun haveMethod(name: String, descriptor: String): Matcher<ClassFacts> = Matcher { facts ->
    val declared = facts.methods.map { it.methodSignature() }.sorted()
    MatcherResult(
        facts.hasMethod(name, descriptor),
        { "${facts.internalName} should declare method $name$descriptor; declared methods were: $declared" },
        { "${facts.internalName} should not declare method $name$descriptor; declared methods were: $declared" },
    )
}

fun haveField(name: String, descriptor: String): Matcher<ClassFacts> = Matcher { facts ->
    val declared = facts.fields.map { it.fieldSignature() }.sorted()
    MatcherResult(
        facts.hasField(name, descriptor),
        { "${facts.internalName} should declare field $name:$descriptor; declared fields were: $declared" },
        { "${facts.internalName} should not declare field $name:$descriptor; declared fields were: $declared" },
    )
}

@IgnorableReturnValue
infix fun ClassFacts.shouldHaveMethod(signature: Pair<String, String>): ClassFacts =
    shouldHaveMethod(signature.first, signature.second)

@IgnorableReturnValue
fun ClassFacts.shouldHaveMethod(name: String, descriptor: String): ClassFacts =
    apply { this should haveMethod(name, descriptor) }

@IgnorableReturnValue
infix fun ClassFacts.shouldNotHaveMethod(signature: Pair<String, String>): ClassFacts =
    shouldNotHaveMethod(signature.first, signature.second)

@IgnorableReturnValue
fun ClassFacts.shouldNotHaveMethod(name: String, descriptor: String): ClassFacts =
    apply { this shouldNot haveMethod(name, descriptor) }

@IgnorableReturnValue
infix fun ClassFacts.shouldHaveField(signature: Pair<String, String>): ClassFacts =
    shouldHaveField(signature.first, signature.second)

@IgnorableReturnValue
fun ClassFacts.shouldHaveField(name: String, descriptor: String): ClassFacts =
    apply { this should haveField(name, descriptor) }

@IgnorableReturnValue
infix fun ClassFacts.shouldNotHaveField(signature: Pair<String, String>): ClassFacts =
    shouldNotHaveField(signature.first, signature.second)

@IgnorableReturnValue
fun ClassFacts.shouldNotHaveField(name: String, descriptor: String): ClassFacts =
    apply { this shouldNot haveField(name, descriptor) }
