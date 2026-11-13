package halotukozak.kettle.emitter.testing

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import java.nio.file.Files
import java.nio.file.Path

/** Some forwarder carries [name]; the failure text lists the names present or the offenders. */
fun haveForwarderNamed(name: NonEmptyString): Matcher<Collection<RuntimeBackingSpec.Forwarder>> =
    Matcher { forwarders ->
        val named = forwarders.filter { it.name == name }
        MatcherResult(
            named.isNotEmpty(),
            { "expected a forwarder named $name but the forwarders were: ${forwarders.map { it.name }}" },
            { "expected no forwarder named $name but found ${named.size}: $named" },
        )
    }

/** Asserts some forwarder carries [name]. */
@IgnorableReturnValue
infix fun <C : Collection<RuntimeBackingSpec.Forwarder>> C.shouldHaveForwarderNamed(name: NonEmptyString): C =
    apply { this should haveForwarderNamed(name) }

/** Asserts no forwarder carries [name]. */
@IgnorableReturnValue
infix fun <C : Collection<RuntimeBackingSpec.Forwarder>> C.shouldNotHaveForwarderNamed(name: NonEmptyString): C =
    apply { this shouldNot haveForwarderNamed(name) }

/** No instruction line starts with [prefix]; the failure text carries the offenders and the whole body. */
fun haveNoInstructionStartingWith(prefix: String): Matcher<List<String>> = Matcher { instructions ->
    val offenders = instructions.filter { it.startsWith(prefix) }
    MatcherResult(
        offenders.isEmpty(),
        { "expected no instruction starting with \"$prefix\" but found $offenders, body was: $instructions" },
        { "expected an instruction starting with \"$prefix\" but none did, body was: $instructions" },
    )
}

/** Asserts no instruction line starts with [prefix]. */
@IgnorableReturnValue
infix fun <C : List<String>> C.shouldHaveNoInstructionStartingWith(prefix: String): C =
    apply { this should haveNoInstructionStartingWith(prefix) }

/** The sidecar file is gone after the pass ran. */
fun beConsumedByPass(): Matcher<Path> = Matcher { sidecar ->
    MatcherResult(
        !Files.exists(sidecar),
        { "expected the sidecar $sidecar to be deleted by the pass but it still exists" },
        { "expected the sidecar $sidecar to survive the pass but it was deleted" },
    )
}

/** Asserts the pass deleted the sidecar. */
@IgnorableReturnValue
fun Path.shouldBeConsumedByPass(): Path = apply { this should beConsumedByPass() }
