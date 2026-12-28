@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("FunctionMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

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
 * A `var` of an ordinary type. Its abstract declaration is unaliased, so a Scala `var` implements it, and an override
 * carries no alias either, which would make a second member next to the abstract one. A `var` of a type parameter, a
 * value class or `Nothing` keeps the alias on the getter, and so does every override of it.
 */
internal val KPropertyDecl.isPlainVar: Boolean
    get() = isMutable && !overridesAliasedVar && !type.isTypeParameterRef && !type.isValueClass &&
        type.simpleName.toString() != "Nothing"

/**
 * The underlying type of a non-generic value class this property returns, or null when its getter is not bridged. A
 * value class keeps a constructor property of a value class boxed too: its real getter is mangled and returns the
 * underlying type.
 */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.bridgedValueClassUnderlying(
    hasOwnAccessor: Boolean,
    ownerIsValueClass: Boolean,
    isConstructorProperty: Boolean,
): Scala3TypeRef? = ifOrNull(
    (hasOwnAccessor || (ownerIsValueClass && isConstructorProperty)) && type.isBridgedNonGenericValueClass,
) { type.bridgedUnderlying }

/** The static getter of a value class returns the underlying type of a value-class-typed property. */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.staticGetterUnderlying(ownerIsValueClass: Boolean): Scala3TypeRef? =
    ifOrNull(ownerIsValueClass && !hasDispatchableTwin && type.isBridgedNonGenericValueClass) { type.bridgedUnderlying }

/** Kotlin callers of an open value-class-typed property read a mangled getter a Scala override cannot replace. */
private fun KPropertyDecl.refusesScalaOverride(callsMangledGetter: Boolean): Boolean =
    !isAbstract && (isFinal || callsMangledGetter)

/**
 * kotlinc mangles the getter of a `Result` member and erases its type to `Object`. A constructor property too: the
 * constructor Scala calls unboxes the `Result` into the erased one, so the getter boxes it back.
 */
private fun KPropertyDecl.hasMangledResultGetter(ownerIsValueClass: Boolean): Boolean =
    !ownerIsValueClass && jvmGetterName != null && type.isDirectResult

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

/**
 * Refuses a mutable property of a class derived as `AnyVal` with a static owner, whose setter name
 * is mangled and has no instance forwarder.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KPropertyDecl.refuseUnsupportedAnyValProperty(fullName: NonEmptyString, jvmOwnerIsStatic: Boolean) {
    if (!type.isAnyValValueClass()) return
    val shape = when {
        isMutable && jvmOwnerIsStatic -> "a mutable property, whose setter name is mangled"
        else -> null
    }
    if (shape != null) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.VALUE_CLASS,
            "property",
            fullName,
            "is a value class derived as a Scala AnyVal class in a position that is not supported yet: $shape",
        )
    }
}

/** An AnyVal-typed var that overrides an aliased var repeats the alias, or scalac sees an unrelated second var. */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.repeatsAliasedAnyValVar(): Boolean =
    isMutable && isOverride && overridesAliasedVar && !type.isNullable && type.isAnyValValueClass()

/**
 * A non-AnyVal value-class var that overrides an aliased var keeps the value class as its Scala type, like the
 * interface var does; the runtime backing adds the boxed accessors over kotlinc's name-mangled ones.
 */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.keepsBoxedAliasedVar(): Boolean =
    isMutable && isOverride && overridesAliasedVar && !type.isNullable && type.isValueClass &&
        !type.isAnyValValueClass()

context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.erasedPropertyType(eraseValueClass: Boolean): Scala3TypeRef? = when {
    type.isAnyValValueClass() -> type.anyValReference()
    keepsBoxedAliasedVar() -> null
    else -> ifOrNull(eraseValueClass) { Scala3TypeMapping.tableStakesValueClassUnderlying(type) }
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
        refuseUnsupportedAnyValProperty(ownerFullName dot name, jvmOwnerIsStatic)
        // kotlinc erases a table-stakes value class at a class property's field and accessors.
        val erased = erasedPropertyType(eraseValueClass)
        val hasOwnAccessor = erased == null && ownsAccessor(ownerIsValueClass)
        // kotlinc's accessors of a value class property take and return the underlying type.
        val underlying = bridgedValueClassUnderlying(hasOwnAccessor, ownerIsValueClass, isConstructorProperty)
        val bridgedGetter = underlying != null || hasMangledResultGetter(ownerIsValueClass) ||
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
                !isPlainVar && ((isAbstract && !abstractAccessorBridged) || isOverride) && !bridgedGetter &&
                    (erased == null || repeatsAliasedAnyValVar()),
            ) {
                jvmGetterName
            },
            valueClassMemberBridge = ownerIsValueClass && !hasDispatchableTwin,
            directBridgeGetter = bridgedGetter,
            directBridgeUnderlying = underlying ?: staticGetterUnderlying(ownerIsValueClass),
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
            if (bound.isAnyValValueClass()) {
                mapper.refuseAndAbort(
                    UnsupportedConstruct.VALUE_CLASS,
                    "type parameter",
                    ownerFullName dot name,
                    "is bounded by a value class derived as a Scala AnyVal class, which is not supported yet",
                )
            }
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

    // A METHOD-level type parameter whose own upper bound transitively references itself
    // (`fun <T : Comparable<T>> maxOf(...)`) is supported when it has a SINGLE bound: the bound-aware
    // `JvmErasure.descriptorOf`, fed `def.typeParams.associate { it.name to it.upperBound }` at
    // `VarargOverloadDisambiguation`'s method-forwarder call site, erases it to that bound's OWN raw
    // erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
    // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor.
    //
    // A multi-bound type parameter (`where T : Comparable<T>, T : Serializable`) erases differently on the two
    // sides: kotlinc takes the FIRST bound, dotc's `erasedGlb` picks one interface by its own rule. A member
    // whose owner gets a facade forwarder reconciles that by declaring the Scala erasure on the forwarder
    // ([Scala3TypeParam.scalaErasure]); a concrete class member gets an overload with the Scala erasure added
    // to the host class. Such a type parameter is also marked ([Scala3TypeParam.needsScala2Erasure]) so that the
    // emitter flags the file as Scala 2 sourced, which makes Scala 3.5+ erase it to the first bound as kotlinc does;
    // the forwarders and overloads with the Scala erasure serve Scala 3.3, which ignores the mark. A
    // vararg or defaulted class member has no such overload, so it links on Scala 3.5+ only.
    //
    // A method type parameter bounded by an enclosing class type parameter needs no refusal:
    // Scala3TreePickler.defDef threads its real enclosing Scala3ClassDef through
    // selfAwareConstructorLevelTypeParam, emitting a TYPEREF -> THIS -> TYPEREF <owner> chain.

    val dotcErasure = dotcErasureOf(mapped, remainingBounds, ownerIsClass)
    val scalaErasure = dotcErasure?.takeIf { ownerIsClass || (ownerIsMethod && erasureBacked) }

    return Scala3TypeParam(
        name = name,
        variance = variance.toScala3(),
        upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
        additionalUpperBounds = mapped.drop(1),
        scalaErasure = scalaErasure,
        needsScala2Erasure = dotcErasure != null,
    )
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
 * The bound dotc erases a multi-bound class or method type parameter to when it is not kotlinc's first bound, or null
 * when both agree. Several interface bounds: dotc picks the lexicographically smallest erased name, kotlinc the first. An
 * intersection with a type-parameter bound (`C : CharSequence, C : R`) erases to Object in dotc while kotlinc keeps
 * `CharSequence`, so the forwarder declares Object and casts to the host's parameter.
 */
private fun dotcErasureOf(
    mapped: List<Scala3TypeRef>,
    bounds: List<KTypeRef>,
    ownerIsClass: Boolean,
): Scala3TypeRef? {
    val erasure = when {
        bounds.all { it.isInterface } -> scalaInterfaceErasure(mapped)
        !ownerIsClass && bounds.size > 1 && bounds.any { it.isTypeParameterRef } -> Scala3TypeRef.ANY
        else -> null
    }
    return erasure?.takeIf { it != mapped.first() }
}
