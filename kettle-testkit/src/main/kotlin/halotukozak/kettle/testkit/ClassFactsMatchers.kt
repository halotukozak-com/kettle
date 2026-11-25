package halotukozak.kettle.testkit

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun DeclaredMember.methodSignature(): String = "$name$descriptor"

private fun DeclaredMember.fieldSignature(): String = "$name:$descriptor"

fun haveMethod(name: String, descriptor: String): Matcher<ClassFacts> = Matcher { facts ->
    val declared = facts.methods.map { it.methodSignature() }.sorted()
    MatcherResult(
        facts.hasMethod(NES(name), Descriptor(descriptor)),
        { "${facts.internalName} should declare method $name$descriptor; declared methods were: $declared" },
        { "${facts.internalName} should not declare method $name$descriptor; declared methods were: $declared" },
    )
}

fun haveField(name: String, descriptor: String): Matcher<ClassFacts> = Matcher { facts ->
    val declared = facts.fields.map { it.fieldSignature() }.sorted()
    MatcherResult(
        facts.hasField(NES(name), Descriptor(descriptor)),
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

private fun DeclaredMember.hex(): String = "0x${access.toString(16)}"

fun haveInternalName(name: JvmInternalName): Matcher<ClassFacts> = Matcher { facts ->
    MatcherResult(
        facts.internalName == name,
        { "class should be named $name but was ${facts.internalName}" },
        { "class should not be named $name" },
    )
}

fun haveSuperName(superName: JvmInternalName?): Matcher<ClassFacts> = Matcher { facts ->
    MatcherResult(
        facts.superName == superName,
        { "${facts.internalName} should extend $superName but extended ${facts.superName}" },
        { "${facts.internalName} should not extend $superName" },
    )
}

fun haveAccessFlag(flag: Int): Matcher<DeclaredMember> = Matcher { member ->
    val flagHex = "0x${flag.toString(16)}"
    MatcherResult(
        member.access and flag == flag,
        { "${member.methodSignature()} should have access flag $flagHex but access was ${member.hex()}" },
        { "${member.methodSignature()} should not have access flag $flagHex but access was ${member.hex()}" },
    )
}

/** Asserts the class's own internal name. */
@IgnorableReturnValue
infix fun ClassFacts.shouldHaveInternalName(name: JvmInternalName): ClassFacts =
    apply { this should haveInternalName(name) }

/** Asserts the direct super class internal name; null means no super class. */
@IgnorableReturnValue
infix fun ClassFacts.shouldHaveSuperName(superName: JvmInternalName?): ClassFacts =
    apply { this should haveSuperName(superName) }

/** Asserts every bit of [flag] is set in the member's raw access flags. */
@IgnorableReturnValue
infix fun DeclaredMember.shouldHaveAccessFlag(flag: Int): DeclaredMember = apply { this should haveAccessFlag(flag) }

/** Asserts [flag] is not fully set in the member's raw access flags. */
@IgnorableReturnValue
infix fun DeclaredMember.shouldNotHaveAccessFlag(flag: Int): DeclaredMember =
    apply { this shouldNot haveAccessFlag(flag) }
