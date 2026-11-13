package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun KFunctionDecl.describe(): String = "function $name (jvmMethodName=${jvmMethodName ?: "<same as name>"})"

/** The function has a real instance method it can be dispatched to. */
fun haveDispatchableTwin(): Matcher<KFunctionDecl> = Matcher { function ->
    MatcherResult(
        function.hasDispatchableTwin,
        { "${function.describe()} should have a dispatchable twin but hasDispatchableTwin was false" },
        { "${function.describe()} should have no dispatchable twin but hasDispatchableTwin was true" },
    )
}

/** Asserts the function has a dispatchable twin. */
@IgnorableReturnValue
fun KFunctionDecl.shouldHaveDispatchableTwin(): KFunctionDecl = apply { this should haveDispatchableTwin() }

/** Asserts the function has no dispatchable twin. */
@IgnorableReturnValue
fun KFunctionDecl.shouldNotHaveDispatchableTwin(): KFunctionDecl = apply { this shouldNot haveDispatchableTwin() }

/** The type has [overridesPrimitiveGenericSupertypeMember] equal to [expected]; a null type never matches. */
fun haveOverridesPrimitiveGenericSupertypeMember(expected: Boolean): Matcher<KTypeRef?> = Matcher { type ->
    val actual = type?.overridesPrimitiveGenericSupertypeMember
    MatcherResult(
        actual == expected,
        { "type $type should have overridesPrimitiveGenericSupertypeMember=$expected but was ${actual ?: "null"}" },
        { "type $type should not have overridesPrimitiveGenericSupertypeMember=$expected" },
    )
}

/** Asserts the type carries the box flag; a null type fails. */
@IgnorableReturnValue
fun KTypeRef?.shouldOverridePrimitiveGenericSupertypeMember(): KTypeRef? =
    apply { this should haveOverridesPrimitiveGenericSupertypeMember(true) }

/** Asserts the type does not carry the box flag; a null type fails. */
@IgnorableReturnValue
fun KTypeRef?.shouldNotOverridePrimitiveGenericSupertypeMember(): KTypeRef? =
    apply { this should haveOverridesPrimitiveGenericSupertypeMember(false) }
