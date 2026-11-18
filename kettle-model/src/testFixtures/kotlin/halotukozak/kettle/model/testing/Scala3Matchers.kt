package halotukozak.kettle.model.testing

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefDefSynthesis
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private fun Scala3DefDef.paramTypes(): List<Scala3TypeRef> = params.map { it.type }

private fun Scala3DefaultForward.describe(): String = "mask $mask dropping ${droppedParams.map { it.name.toString() }}"

private fun Scala3DefDefSynthesis?.describe(): String = when (this) {
    null -> "an ordinary method"
    is Scala3DefaultForward -> describe()
    else -> this::class.simpleName.orEmpty()
}

private fun Scala3DefDef.forwardMask(): Int? = (synthesis as? Scala3DefaultForward)?.mask

/** The method has exactly these parameter types and return type. */
fun haveSignature(paramTypes: List<Scala3TypeRef>, returnType: Scala3TypeRef): Matcher<Scala3DefDef> = Matcher { def ->
    MatcherResult(
        def.paramTypes() == paramTypes && def.returnType == returnType,
        {
            "${def.name} should have parameter types $paramTypes and return type $returnType " +
                "but had parameter types ${def.paramTypes()} and return type ${def.returnType}"
        },
        { "${def.name} should not have parameter types $paramTypes and return type $returnType" },
    )
}

/** The method has exactly these parameter types. */
fun haveParamTypes(types: List<Scala3TypeRef>): Matcher<Scala3DefDef> = Matcher { def ->
    MatcherResult(
        def.paramTypes() == types,
        { "${def.name} should have parameter types $types but had ${def.paramTypes()}" },
        { "${def.name} should not have parameter types $types" },
    )
}

/** The method has this return type. */
fun haveReturnType(type: Scala3TypeRef): Matcher<Scala3DefDef> = Matcher { def ->
    MatcherResult(
        def.returnType == type,
        { "${def.name} should have return type $type but had ${def.returnType}" },
        { "${def.name} should not have return type $type" },
    )
}

/** The method is a default-argument forwarder with this mask that drops exactly these parameters, in order. */
fun beDefaultForward(mask: Int, droppedParamNames: List<String>): Matcher<Scala3DefDef> = Matcher { def ->
    val forward = def.synthesis as? Scala3DefaultForward
    MatcherResult(
        forward != null &&
            forward.mask == mask &&
            forward.droppedParams.map { it.name.toString() } == droppedParamNames,
        {
            "${def.name} should be a default-argument forwarder with mask $mask dropping $droppedParamNames " +
                "but was ${def.synthesis.describe()}"
        },
        { "${def.name} should not be a default-argument forwarder with mask $mask dropping $droppedParamNames" },
    )
}

/** The method is a default-argument forwarder with this mask. */
fun beDefaultForwardWithMask(mask: Int): Matcher<Scala3DefDef> = Matcher { def ->
    MatcherResult(
        def.forwardMask() == mask,
        { "${def.name} should be a default-argument forwarder with mask $mask but was ${def.synthesis.describe()}" },
        { "${def.name} should not be a default-argument forwarder with mask $mask" },
    )
}

/** The methods' default-forward masks, in order, with null for a method that is not a forwarder. */
fun haveDefaultForwardMasks(masks: List<Int?>): Matcher<Iterable<Scala3DefDef>> = Matcher { defs ->
    val actual = defs.map { it.forwardMask() }
    MatcherResult(
        actual == masks,
        { "default-forward masks should be $masks but were $actual" },
        { "default-forward masks should not be $masks" },
    )
}

/** The method forwards to this JVM owner. */
fun haveJvmOwner(internalName: JvmInternalName): Matcher<Scala3DefDef> = Matcher { def ->
    MatcherResult(
        def.jvmOwnerInternalName == internalName,
        { "${def.name} should have JVM owner $internalName but was ${def.jvmOwnerInternalName}" },
        { "${def.name} should not have JVM owner $internalName" },
    )
}

/** The value forwards to this JVM owner. */
fun haveValueJvmOwner(internalName: JvmInternalName): Matcher<Scala3ValDef> = Matcher { value ->
    MatcherResult(
        value.jvmOwnerInternalName == internalName,
        { "${value.name} should have JVM owner $internalName but was ${value.jvmOwnerInternalName}" },
        { "${value.name} should not have JVM owner $internalName" },
    )
}

/** Exactly one method is named [name]. */
fun haveSingleMethodNamed(name: NonEmptyString): Matcher<Iterable<Scala3DefDef>> = Matcher { defs ->
    val found = defs.count { it.name == name }
    MatcherResult(
        found == 1,
        { "expected exactly one method named $name but found $found among ${defs.map { it.name.toString() }}" },
        { "expected not exactly one method named $name" },
    )
}

/** Asserts the method has these parameter types and return type. */
@IgnorableReturnValue
fun Scala3DefDef.shouldHaveSignature(paramTypes: List<Scala3TypeRef>, returnType: Scala3TypeRef): Scala3DefDef =
    apply { this should haveSignature(paramTypes, returnType) }

/** Asserts the method has these parameter types. */
@IgnorableReturnValue
infix fun Scala3DefDef.shouldHaveParamTypes(types: List<Scala3TypeRef>): Scala3DefDef =
    apply { this should haveParamTypes(types) }

/** Asserts the method has this return type. */
@IgnorableReturnValue
infix fun Scala3DefDef.shouldHaveReturnType(type: Scala3TypeRef): Scala3DefDef =
    apply { this should haveReturnType(type) }

/** Asserts the method is a default-argument forwarder with this mask dropping exactly these parameters. */
@IgnorableReturnValue
fun Scala3DefDef.shouldBeDefaultForward(mask: Int, droppedParamNames: List<String>): Scala3DefDef =
    apply { this should beDefaultForward(mask, droppedParamNames) }

/** Asserts the method is a default-argument forwarder with this mask. */
@IgnorableReturnValue
infix fun Scala3DefDef.shouldBeDefaultForwardWithMask(mask: Int): Scala3DefDef =
    apply { this should beDefaultForwardWithMask(mask) }

/** Asserts each method's default-forward mask in order, null standing for a method that is not a forwarder. */
infix fun Iterable<Scala3DefDef>.shouldHaveDefaultForwardMasks(masks: List<Int?>) {
    this should haveDefaultForwardMasks(masks)
}

/** Asserts the method forwards to this JVM owner. */
@IgnorableReturnValue
infix fun Scala3DefDef.shouldHaveJvmOwner(internalName: JvmInternalName): Scala3DefDef =
    apply { this should haveJvmOwner(internalName) }

/** Asserts the value forwards to this JVM owner. */
@IgnorableReturnValue
infix fun Scala3ValDef.shouldHaveJvmOwner(internalName: JvmInternalName): Scala3ValDef =
    apply { this should haveValueJvmOwner(internalName) }

/** Asserts exactly one method is named [name] and returns it. */
@IgnorableReturnValue
infix fun Iterable<Scala3DefDef>.shouldHaveSingleMethodNamed(name: NonEmptyString): Scala3DefDef {
    this should haveSingleMethodNamed(name)
    return single { it.name == name }
}
