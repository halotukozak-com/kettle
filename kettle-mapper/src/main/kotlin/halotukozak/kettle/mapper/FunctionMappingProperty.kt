@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("FunctionMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nullable

// An abstract or overriding read-only property keeps a non-null generic value class boxed too: its real
// getter is the mangled one, and the runtime backing adds the typed getter beside it and, for an abstract
// member, makes the mangled one a default over the typed one.
private fun KPropertyDecl.ownsAccessor(ownerIsValueClass: Boolean): Boolean = !ownerIsValueClass &&
    (jvmGetterName != null || jvmFieldName == null) &&
    ((!isAbstract && !isOverride) || (!isMutable && type.isBridgedGenericValueClass))

/**
 * The underlying type of a non-generic value class this property returns, or null when its getter is not bridged. A
 * value class keeps a constructor property of a value class boxed too: its real getter is mangled and returns the
 * underlying type.
 */
private fun KPropertyDecl.bridgedValueClassUnderlying(
    hasOwnAccessor: Boolean,
    ownerIsValueClass: Boolean,
    isConstructorProperty: Boolean,
): Scala3TypeRef? = ifOrNull(
    (hasOwnAccessor || (ownerIsValueClass && isConstructorProperty)) && type.isBridgedNonGenericValueClass,
) { type.bridgedUnderlying }

/** Kotlin callers of an open value-class-typed property read a mangled getter a Scala override cannot replace. */
private fun KPropertyDecl.refusesScalaOverride(callsMangledGetter: Boolean): Boolean =
    !isAbstract && (isFinal || callsMangledGetter)

/**
 * kotlinc mangles the getter of a `Result` member and erases its type to `Object`. A constructor property is left
 * alone: its constructor stores the box Scala passes, which a bridged getter would box a second time.
 */
private fun KPropertyDecl.hasMangledResultGetter(ownerIsValueClass: Boolean, isConstructorProperty: Boolean): Boolean =
    !ownerIsValueClass && !isConstructorProperty && jvmGetterName != null && type.isDirectResult

context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KPropertyDecl.refuseAbstractNullableResult(fullName: NonEmptyString, ownerIsValueClass: Boolean) {
    if (!ownerIsValueClass && isAbstract && type.isResult && type.isNullable) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.VALUE_CLASS,
            "property",
            fullName,
            "an abstract property of a nullable kotlin.Result has no bridge to its name-mangled JVM getter",
        )
    }
}

context(mapper: KotlinToScala3Mapper)
internal fun KPropertyDecl.toScala3(
    ownerFullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean = true,
    ownerIsValueClass: Boolean = false,
    eraseValueClass: Boolean = false,
    abstractAccessorBridged: Boolean = false,
    isConstructorProperty: Boolean = false,
): Scala3ValDef? = nullable {
    context(location) {
        // kotlinc erases a table-stakes value class at a class property's field and accessors.
        val erased = ifOrNull(eraseValueClass) { Scala3TypeMapping.tableStakesValueClassUnderlying(type) }
        val hasOwnAccessor = erased == null && ownsAccessor(ownerIsValueClass)
        // kotlinc's accessors of a value class property take and return the underlying type.
        val underlying = bridgedValueClassUnderlying(hasOwnAccessor, ownerIsValueClass, isConstructorProperty)
        val bridgedGetter = underlying != null || hasMangledResultGetter(ownerIsValueClass, isConstructorProperty) ||
            (hasOwnAccessor && type.isBridgedGenericValueClass)
        refuseAbstractNullableResult(ownerFullName dot name, ownerIsValueClass)
        if (erased == null) {
            val boxedGetter =
                !isMutable && !isAbstract && !isOverride && !ownerIsValueClass && type.isBoxedGenericValueClass
            mapper.refuseAndAbortIfUnrepresentable(
                type,
                "property",
                ownerFullName dot name,
                bridgedGetter || boxedGetter,
            )
        }
        // Mirrors KFunctionDecl.map's own `valueClassMemberBridge` computation -- a property getter
        // has no params/receiver/suspend shape to gap-check (unlike a method), so this is simply
        // "owned by a value class AND no real instance-dispatchable getter form exists".
        Scala3ValDef(
            name,
            erased ?: type.toScala3(),
            jvmOwnerInternalName = jvmOwnerInternalName,
            jvmOwnerIsStatic = jvmOwnerIsStatic,
            isMutable = isMutable,
            isAbstract = isAbstract,
            isProtected = visibility == KVisibility.PROTECTED,
            isFinal = refusesScalaOverride(callsMangledGetter = bridgedGetter || erased != null),
            jvmGetterName = jvmGetterName,
            jvmFieldName = jvmFieldName,
            // Abstract property: alias to the real JVM accessor name, or overrides go unimplemented.
            // Also extended to a CONCRETE property that itself overrides something (e.g. a kotlinc
            // DELEGATED_MEMBER forwarder implementing an interface member) -- @targetName does not
            // propagate from an abstract declaration to its override, so the override needs the SAME
            // alias or scalac treats the two as unrelated, ambiguous members (measured: delegated
            // `var cursor`). NOT extended to concrete properties in general -- measured regression
            // (Arrow Either/Option, JvmStaticObjectMember, ValueClass, TypeAlias): a concrete property
            // that overrides nothing has no real accessor name to match, so aliasing it to the naive
            // getX convention creates a spurious duplicate/ambiguous overload instead.
            // A fresh abstract property of a top-level class is the exception: dotc makes every Scala
            // override repeat an inherited @targetName (E164), so it stays unaliased and the emitter
            // patches a two-way name bridge onto the class instead (RuntimeBackingSpec's
            // propertyNameBridges). An abstract OVERRIDE keeps the alias -- bridging it could shadow
            // a final accessor kotlinc already generated higher up (AbstractList.size).
            // An erased value class property has no alias: its real getter is the name-mangled one, which the
            // emitter reaches through a name bridge instead.
            targetName = ifOrNull(
                ((isAbstract && !abstractAccessorBridged) || isOverride) && !bridgedGetter && erased == null,
            ) {
                jvmGetterName
            },
            valueClassMemberBridge = ownerIsValueClass && !hasDispatchableTwin,
            directBridgeGetter = bridgedGetter,
            directBridgeUnderlying = underlying,
        )
    }
}

context(mapper: KotlinToScala3Mapper, ownerLocation: KSourceLocation)
internal fun KTypeParam.toScala3(
    ownerFullName: NonEmptyString,
    ownerIsClass: Boolean = false,
    ownerIsMethod: Boolean = false,
    erasureBacked: Boolean = false,
    boundIsBoxed: Boolean = false,
): Scala3TypeParam? = nullable {
    // Real kotlinc always erases a multi-bound type parameter with a class bound first, regardless of
    // `where`-clause declaration order -- interface bounds keep their relative declaration order after
    // it (ground-truth kotlinc+javap check). `sortedBy` is a stable sort, so this only moves a class
    // bound forward; interface-only or class-only bound lists are unaffected. A bound that is itself a type
    // parameter (`C : CharSequence, C : R` in `ifBlank`) is no class, so it keeps its declared place.
    val remainingBounds = upperBounds
        .filter { bound ->
            mapper
                .refuseAndAbortIfUnrepresentable(
                    bound,
                    "type parameter",
                    ownerFullName dot name,
                    direct = !boundIsBoxed,
                )
            bound.toScala3().dottedName != NES("java.lang.Object")
        }.sortedBy { it.isInterface || it.isTypeParameterRef }

    // A type parameter with 2+ representable upper bounds becomes a Scala 3
    // intersection bound (`T <: A & B`) -- the first bound in `upperBound`, bounds 2..n in
    // `additionalUpperBounds`. The `0 -> Any` and `1 -> single` behaviours fall straight out: `drop(1)`
    // on a 0- or 1-element list is empty. The per-bound `unrepresentableReason` refusal in the
    // `remainingBounds` filter above still refuses a multi-bound with one unrepresentable bound.
    val mapped = remainingBounds.map { it.toScala3() }

    // A class-level applied bound is pickled with address-based references by the class-level type-parameter
    // writer, whether it is self-referencing, names a sibling type parameter, or is one of several bounds.
    //
    // Several interface-only bounds, one of them applied, are refused unless the first declared bound is the
    // one Scala erases to. kotlinc erases such a parameter to the first bound as declared; dotc's `erasedGlb`
    // picks the interface with the lowest internal name whatever the declaration order (measured: `Serializable`
    // beats `Comparable`, `CharSequence` beats `Comparable`, `Comparable` beats `Runnable`, in both orders). When
    // they differ, as in `where T : Comparable<T>, T : Serializable`, Scala's constructor and member descriptors
    // name `Serializable` while the host class only has the `Comparable` ones, and a Scala caller fails with
    // NoSuchMethodError. Reconciling that would need constructor, accessor and member overloads on the host class,
    // and a Scala override of such a member would not be reached by calls made from Kotlin. A class bound listed
    // first, or an interface first in Scala's order (`where T : Serializable, T : Comparable<T>`), ships.
    val scalaBound = scalaInterfaceErasure(mapped)
    if (ownerIsClass && remainingBounds.size > 1 && remainingBounds.all { it.isInterface } &&
        mapped.any { it.isApplied } && scalaBound != mapped.first()
    ) {
        val scalaFirst = scalaBound?.let { JvmErasure.internalNameOf(it) }
        mapper.refuseAndAbort(
            UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND,
            "type parameter",
            ownerFullName dot name,
            "the class type parameter has several interface bounds, one of them applied, and the first one " +
                "(${JvmErasure.internalNameOf(mapped.first())}) is not the one Scala erases to ($scalaFirst, " +
                "the lowest internal name); the host class lacks the constructor and member descriptors a " +
                "Scala caller links against. Listing $scalaFirst first derives it",
        )
    }

    // A METHOD-level type parameter whose own upper bound transitively references itself
    // (`fun <T : Comparable<T>> maxOf(...)`) is supported when it has a SINGLE bound: the bound-aware
    // `JvmErasure.descriptorOf`, fed `def.typeParams.associate { it.name to it.upperBound }` at
    // `VarargOverloadDisambiguation`'s method-forwarder call site, erases it to that bound's OWN raw
    // erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
    // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor.
    //
    // The MULTI-bound case (`where T : Comparable<T>, T : Serializable`) erases differently on the two
    // sides: kotlinc takes the FIRST bound, dotc's `erasedGlb` picks one interface by its own rule. A member
    // whose owner gets a facade forwarder reconciles that by declaring the Scala erasure on the forwarder
    // ([Scala3TypeParam.scalaErasure]); a concrete class member gets an overload with the Scala erasure added
    // to the host class. Any other member stays refused.
    //
    // A SIBLING-typed bound (Arrow's `Atomic.update <V, U: V, R>` -- U's bound is V, not U) is NOT
    // self-referential and must NOT be refused; `referencesTypeParam` only matches when `name` itself
    // appears, transitively, inside one of the parameter's own upper bounds' type arguments.
    if (ownerIsMethod && !erasureBacked && remainingBounds.size > 1 &&
        remainingBounds.any { it.referencesTypeParam(name) }
    ) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER,
            "type parameter",
            ownerFullName dot name,
            "the member's type parameter has MULTIPLE upper bounds and one of them references itself; " +
                "Kotlin erases a multi-bound to its FIRST bound while Scala's TypeErasure.erasedGlb " +
                "picks one by its own rule, and this member has neither a forwarder nor a host overload " +
                "to reconcile the two descriptors; only the single-bound case is supported.",
        )
    }

    // A method type parameter bounded by an enclosing class type parameter needs no refusal:
    // Scala3TreePickler.defDef threads its real enclosing Scala3ClassDef through
    // selfAwareConstructorLevelTypeParam, emitting a TYPEREF -> THIS -> TYPEREF <owner> chain.

    val scalaErasure = scalaErasureOf(mapped, remainingBounds, ownerIsMethod && erasureBacked)

    return Scala3TypeParam(
        name = name,
        variance = variance.toScala3(),
        upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
        additionalUpperBounds = mapped.drop(1),
        scalaErasure = scalaErasure,
    )
}

/** True when this type transitively refers to the type parameter named [paramName] in one of its own type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.referencesTypeParam(paramName: NonEmptyString): Boolean =
    referencesTypeParamRecursive(this, paramName, mapper)

private val referencesTypeParamRecursive =
    DeepRecursiveFunction3<KTypeRef, NonEmptyString, KotlinToScala3Mapper, Boolean> { (ref, paramName, mapper) ->
        ref.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName == paramName) || callRecursive(arg, paramName, mapper)
        }
    }

/** True when [this@boundReferencesOtherTypeParam] transitively refers to a type parameter other than [paramName] in its type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.referencesOtherTypeParam(paramName: NonEmptyString): Boolean =
    referencesOtherTypeParamRecursive(this, paramName, mapper)

private val referencesOtherTypeParamRecursive =
    DeepRecursiveFunction3<KTypeRef, NonEmptyString, KotlinToScala3Mapper, Boolean> { (ref, paramName, mapper) ->
        ref.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName != paramName) || callRecursive(arg, paramName, mapper)
        }
    }

internal fun KVariance.toScala3(): Scala3Variance = when (this) {
    KVariance.INVARIANT -> Scala3Variance.INVARIANT
    KVariance.IN -> Scala3Variance.CONTRAVARIANT
    KVariance.OUT -> Scala3Variance.COVARIANT
}

/** The interface dotc's `erasedGlb` erases an interface-only intersection to: the one with the lowest internal name. */
private fun scalaInterfaceErasure(mapped: List<Scala3TypeRef>): Scala3TypeRef? =
    mapped.minByOrNull { JvmErasure.internalNameOf(it).toString() }

/**
 * The bound dotc erases a multi-bound method type parameter to when it is not kotlinc's first bound, or null when both
 * agree. Several interface bounds: dotc picks the lexicographically smallest erased name, kotlinc the first. An
 * intersection with a type-parameter bound (`C : CharSequence, C : R`) erases to Object in dotc while kotlinc keeps
 * `CharSequence`, so the forwarder declares Object and casts to the host's parameter.
 */
private fun scalaErasureOf(
    mapped: List<Scala3TypeRef>,
    bounds: List<KTypeRef>,
    forwarderBacked: Boolean,
): Scala3TypeRef? {
    val erasure = when {
        !forwarderBacked -> null
        bounds.all { it.isInterface } -> scalaInterfaceErasure(mapped)
        bounds.size > 1 && bounds.any { it.isTypeParameterRef } -> Scala3TypeRef.ANY
        else -> null
    }
    return erasure?.takeIf { it != mapped.first() }
}
