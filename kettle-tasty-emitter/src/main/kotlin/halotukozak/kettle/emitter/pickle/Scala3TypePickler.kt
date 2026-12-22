package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.invoke

/**
 * Pickles the TASTY type-reference and type-parameter nodes [Scala3TreePickler] and [Scala3MemberPickler]
 * assemble their declarations from: by-name type references, applied types, owner qualifiers, class-level and
 * constructor-level type parameters, and the address-patched self references. Stateless apart from the
 * shared [names] table.
 */
internal class Scala3TypePickler(private val names: NameTableWriter) {
    /**
     * The hi-bound tree for a type parameter — a single `TYPEREF` when [Scala3TypeParam.upperBound] is the
     * only bound, or a left-nested `ANDtype` (tag 165) intersection `A & B [& C ...]` when
     * [Scala3TypeParam.additionalUpperBounds] is non-empty.
     *
     * Measured shape: `andtype hi-position: other` /
     * `andtype nesting: left-associative`. Operands are written BARE (no `IDENTtpt` sugar), matching the
     * class-level `TYPEBOUNDS` native encoding and this file's established simplification for every other
     * bound; real scalac unpickles a bare `ANDtype` in the `TYPEBOUNDStpt` slot too
     * (proof: `IntersectionBoundShapeAcceptanceTest`).
     */
    private fun upperBoundTree(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = if (param.additionalUpperBounds.isEmpty()) {
        typeRef(param.upperBound, owner, semantic)
    } else {
        andType(listOf(param.upperBound) + param.additionalUpperBounds, owner, semantic)
    }

    /** Left-nested `ANDtype(ANDtype(A, B), C)` fold over [refs] (2+ elements), bare operands. */
    private fun andType(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = refs.drop(1).fold(typeRef(refs.first(), owner, semantic)) { acc, r ->
        lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner, semantic))
    }

    private fun upperBoundTreePicked(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = if (param.additionalUpperBounds.isEmpty()) {
        selfAwareTypeRef(param.upperBound, owner, methodTypeParamLabels)
    } else {
        andTypePicked(listOf(param.upperBound) + param.additionalUpperBounds, owner, methodTypeParamLabels)
    }

    /**
     * [andType]'s `Picked` counterpart — routes each operand through [selfAwareTypeRef] as a semantic type:
     * an `ANDtype` node holds types, so an applied operand is written as `APPLIEDtype`, not `APPLIEDtpt`.
     */
    private fun andTypePicked(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val operands = refs.map { selfAwareTypeRef(it, owner, methodTypeParamLabels, semantic = true) }
        return operands.reduce { acc, operand ->
            lengthFramedPicked(TastyFormat.ANDtype(), concatPicked([acc, operand]))
        }
    }

    /**
     * `ORtype(left, right)` — [andTypePicked]'s union-type counterpart, used ONLY for a suspend-derived
     * DEFDEF's return type (`T | CoroutineSuspended`). Both operands go through [selfAwareTypeRef] with
     * `semantic = true`. Exactly two operands, never a fold.
     */
    internal fun orTypePicked(
        left: Scala3TypeRef,
        right: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = lengthFramedPicked(
        TastyFormat.ORtype(),
        concatPicked(
            [
                selfAwareTypeRef(left, owner, methodTypeParamLabels, semantic = true),
                selfAwareTypeRef(right, owner, methodTypeParamLabels, semantic = true),
            ],
        ),
    )

    /**
     * `TYPEPARAM name TYPEBOUNDS(lo, hi) PRIVATE LOCAL [COVARIANT|CONTRAVARIANT]`.
     *
     * **Intern order matters here.** The name must be interned BEFORE the bounds — the golden name-table
     * indices intern the type parameter's own name first, then its lower and upper bounds. Computing `bounds`
     * before the name buffer would shift every later index, so the name ref is captured up front.
     *
     * A self-referencing bound (`Sorter<T : Comparable<T>>`, `Builder<T : Builder<T>>`) routes through
     * [selfBoundType] instead of the plain [typeRef]/[upperBoundTree] chain: the by-name form needs this
     * class's own symbol fully resolved while still completing its own bound, which cycles real dotc's
     * unpickler (`E046`). [selfLabel] labels this node's own start so a sibling self-reference can address
     * it; [classLabel] is this class's own TYPEDEF label, already set by [pickleClass].
     */
    internal fun classLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        classLabel: String,
        selfLabel: String,
    ): Picked {
        val nameRef = names.utf8(param.name.toString())
        val node = if (!boundNeedsAddressReferences(param, owner)) {
            plainClassLevelTypeParam(param, owner, nameRef)
        } else {
            selfBoundClassLevelTypeParam(param, owner, classLabel, nameRef)
        }
        return node.copy(labels = node.labels + (selfLabel to 0))
    }

    private fun plainClassLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        nameRef: Int
    ): Picked = plain(
        lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { writeNat(nameRef) } + lengthFramed(
                TastyFormat.TYPEBOUNDS(),
                typeRef(param.lowerBound, owner, semantic = true) + upperBoundTree(
                    param,
                    owner,
                    semantic = true,
                ),
            ) + classLevelTypeParamFlags(param),
        ),
    )

    private fun selfBoundClassLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        classLabel: String,
        nameRef: Int,
    ): Picked {
        val typeParamLabels = owner.typeParams.associate { it.name to "$classLabel:${it.name}" }
        val bounds = lengthFramedPicked(
            TastyFormat.TYPEBOUNDS(),
            concatPicked(
                [
                    plain(typeRef(param.lowerBound, owner, semantic = true)),
                    selfBoundIntersection(param, owner, classLabel, typeParamLabels),
                ],
            ),
        )
        return lengthFramedPicked(
            TastyFormat.TYPEPARAM(),
            concatPicked(
                [plain(buffer { writeNat(nameRef) }), bounds, plain(classLevelTypeParamFlags(param))],
            ),
        )
    }

    private fun classLevelTypeParamFlags(param: Scala3TypeParam): ByteArray = buffer {
        writeByte(TastyFormat.PRIVATE())
        writeByte(TastyFormat.LOCAL())
        when (param.variance) {
            Scala3Variance.COVARIANT -> writeByte(TastyFormat.COVARIANT())
            Scala3Variance.CONTRAVARIANT -> writeByte(TastyFormat.CONTRAVARIANT())
            Scala3Variance.INVARIANT -> Unit // invariance is the ABSENCE of a flag
        }
    }

    /**
     * True when [param]'s own bound (or an additional bound) self-references [param] itself, names
     * [owner] directly (the CRTP head-position shape, `Builder<T : Builder<T>>`), or applies a type to a
     * SIBLING class type parameter (`Paired<A, B : Comparable<A>>`) — the class-level shapes real dotc
     * requires an address-based `TYPEREFsymbol` for.
     */
    private fun boundNeedsAddressReferences(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean =
        boundReferencesSelf(param, owner) || boundAppliesSiblingTypeParam(param, owner)

    private fun boundAppliesSiblingTypeParam(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean {
        val siblings = owner.typeParams.mapTo(mutableSetOf()) { it.name }
        val refs = DeepRecursiveFunction<Scala3TypeRef, Boolean> { ref ->
            (ref.isTypeParamRef && ref.simpleName in siblings) || ref.typeArguments.any { callRecursive(it) }
        }
        return (listOf(param.upperBound) + param.additionalUpperBounds).any { it.isApplied && refs(it) }
    }

    private fun boundReferencesSelf(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean {
        val refs = DeepRecursiveFunction<Scala3TypeRef, Boolean> { ref ->
            (ref.isTypeParamRef && ref.simpleName == param.name) || namesOwnerClass(
                ref,
                owner,
            ) || ref.typeArguments.any { callRecursive(it) }
        }
        return refs(param.upperBound) || param.additionalUpperBounds.any { refs(it) }
    }

    private fun namesOwnerClass(ref: Scala3TypeRef, owner: Scala3ClassDef): Boolean =
        !ref.isTypeParamRef && ref.packageName == owner.packageName && ref.simpleName == owner.simpleName &&
            ref.owner == owner.owner

    /**
     * [typeRef]'s `Picked` twin for a self-referencing class-level bound: a plain reference stays by-name,
     * but a reference to [selfName] (the type parameter being defined) or to [owner] itself becomes an
     * address-based `TastyFormat.TYPEREFsymbol`. Recurses into an applied type's own head and arguments so
     * both `Comparable<T>` (argument self-reference) and `Builder<T>` (head self-reference) resolve.
     */
    private fun selfBoundType(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef,
        classLabel: String,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked = selfBoundTypeFunction(ref, owner, SelfBoundLabels(classLabel, typeParamLabels))

    private fun selfBoundIntersection(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        classLabel: String,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked = (listOf(param.upperBound) + param.additionalUpperBounds)
        .map { selfBoundType(it, owner, classLabel, typeParamLabels) }
        .reduce { acc, operand ->
            lengthFramedPicked(TastyFormat.ANDtype(), concatPicked([acc, operand]))
        }

    private data class SelfBoundLabels(val classLabel: String, val typeParamLabels: Map<NonEmptyString, String>)

    private val selfBoundTypeFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef, SelfBoundLabels, Picked> =
        DeepRecursiveFunction { (ref, owner, labels) ->
            val classLabel = labels.classLabel
            if (ref.isTypeParamRef) {
                labels.typeParamLabels[ref.simpleName]?.let { typeParamLabel ->
                    return@DeepRecursiveFunction classTypeParamSymbolRef(owner, classLabel, typeParamLabel)
                }
            }
            if (ref.isApplied) {
                requireSupportedReference(ref)
                val head = ref.withTypeArguments([])
                return@DeepRecursiveFunction lengthFramedPicked(
                    Scala3TreePickler.SEMANTIC_APPLIED_TYPE_TAG,
                    concatPicked(
                        listOf(
                            callRecursive(
                                head,
                                owner,
                                labels,
                            ),
                        ) + ref.typeArguments.map { callRecursive(it, owner, labels) },
                    ),
                )
            }
            if (namesOwnerClass(ref, owner)) {
                return@DeepRecursiveFunction classSymbolRef(owner, classLabel)
            }
            plain(typeRef(ref, owner, semantic = true))
        }

    /**
     * [constructorLevelTypeParam], but aware that [param]'s own bound may reference ANOTHER of the SAME
     * DEFDEF's type parameters — real Arrow source does exactly this (`arrow.atomic.Atomic.update`'s
     * `<V, U: V, R>`, found against the real vendored subset): `U`'s
     * upper bound is bare `V`, which needs the SAME [selfReference] address-patch machinery a receiver/
     * parameter/return-type self-reference already uses (`selfAwareTpt`/[defDef]'s own KDoc) — a class
     * type parameter's bound has a nameable owner-qualified path ([typeRef]'s existing `owner` chain), but
     * a METHOD type parameter's bound, like a method type parameter's own USE, has none. Used by both
     * [defDef] and [primaryConstructor].
     *
     * [owner] threads the REAL enclosing [Scala3ClassDef] so a bound naming an
     * ENCLOSING class's own type parameter (http4k's `class LensInjector<IN, OUT> { fun <R : OUT>
     * invoke(...) }`) resolves through [typeRef]'s `TYPEREF -> THIS -> TYPEREF <owner>` writer instead of
     * throwing. [defDef] passes its own real `owner`; [primaryConstructor] DELIBERATELY passes `owner = null`.
     * Bounds are written UNWRAPPED (no [identTpt] sugar).
     */
    internal fun selfAwareConstructorLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val bounds = lengthFramedPicked(
            TastyFormat.TYPEBOUNDStpt(),
            concatPicked(
                [
                    selfAwareTypeRef(param.lowerBound, owner, methodTypeParamLabels),
                    upperBoundTreePicked(param, owner, methodTypeParamLabels),
                ],
            ),
        )
        return lengthFramedPicked(
            TastyFormat.TYPEPARAM(),
            concatPicked([plain(buffer { writeNat(names.utf8(param.name.toString())) }), bounds]),
        )
    }

    // ---- types --------------------------------------------------------------------------------

    /**
     * A declared type in tree position.
     *
     * A reference to an enclosing class's type parameter is written as `IDENTtpt` over a by-name
     * `TYPEREF <param> -> THIS -> TYPEREF <owner> -> TERMREFpkg <ownerPkg>` chain. dotc writes
     * `TYPEREFdirect` with a byte address here; the by-name form was measured accepted by scalac 3.3.8
     * and 3.8.4 and by tasty-query, with covariance still enforced at the consumer's typecheck.
     */
    internal fun tpt(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray =
        if (ref.isTypeParamRef) identTpt(ref, owner) else typeRef(ref, owner)

    /** The type `THIS` stands for inside [owner]: its own class, which must not be generic. */
    internal fun thisType(owner: Scala3ClassDef): ByteArray = typeRef(owner.selfRef(), owner = null)

    internal fun identTpt(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray = buffer {
        writeByte(TastyFormat.IDENTtpt())
        writeNat(names.utf8(ref.simpleName.toString()))
    } + typeRef(ref, owner, semantic = true)

    internal fun typeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = typeRefFunction(ref, owner, semantic).toByteArray()

    /** Frames [this] with [tag] and its length without copying it; the bytes are copied once, by `toByteArray`. */
    private fun ByteRope.framedAs(tag: Int): ByteRope = lengthFramedPicked(tag, Picked(this)).content

    /**
     * Builds a [ByteRope] rather than a [ByteArray] so that a level adds its own few bytes and a reference to its
     * children instead of copying everything below it; a nested type-argument chain would otherwise copy its
     * whole tail once per level.
     */
    private val typeRefFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, Boolean, ByteRope> =
        DeepRecursiveFunction { (ref, owner, semantic) ->
            requireSupportedReference(ref)
            if (ref.isApplied) return@DeepRecursiveFunction callRecursive(appliedTypeFunction, ref, owner, semantic)
            return@DeepRecursiveFunction when (ref) {
                is Scala3TypeRef.Nested -> {
                    ByteRope(
                        buffer {
                            writeByte(TastyFormat.TYPEREF())
                            writeNat(names.utf8(ref.simpleName.toString()))
                        } + ownerReference(ref.owner),
                    )
                }

                // A use-site reference to a top-level alias: TYPEREF <alias name>, qualified EITHER by a
                // TERMREF to its own declaring <Base>$package module value (same-package —
                // GT-ALIAS-REF-PREFIX: package-module) or, when aliasModule is absent, by a bare TERMREFpkg
                // (cross-package — GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package). Never the expansion's own name.
                is Scala3TypeRef.Alias, is Scala3TypeRef.EmptyPackageAlias -> {
                    val aliasModule = ref.aliasModule
                    ByteRope(
                        buffer {
                            writeByte(TastyFormat.TYPEREF())
                            writeNat(names.utf8(ref.simpleName.toString()))
                        } + if (aliasModule != null) {
                            buffer {
                                writeByte(TastyFormat.TERMREF())
                                writeNat(names.utf8(aliasModule))
                                writeByte(TastyFormat.TERMREFpkg())
                                writeNat(names.qualified(ref.packageName))
                            }
                        } else {
                            buffer {
                                writeByte(TastyFormat.TERMREFpkg())
                                writeNat(names.qualified(ref.packageName))
                            }
                        },
                    )
                }

                is Scala3TypeRef.TopLevel, is Scala3TypeRef.EmptyPackageTopLevel -> {
                    if (ref is Scala3TypeRef.TopLevel && ref.isNullableAnyVal) {
                        return@DeepRecursiveFunction ByteRope(
                            [
                                callRecursive(ref.copy(orNull = false), owner, true),
                                callRecursive(Scala3TypeRef.NULL, owner, true),
                            ],
                        ).framedAs(TastyFormat.ORtype())
                    }
                    ByteRope(
                        buffer {
                            writeByte(TastyFormat.TYPEREF())
                            writeNat(names.utf8(ref.simpleName.toString()))
                            writeByte(TastyFormat.TERMREFpkg())
                            writeNat(names.qualified(ref.packageName))
                        },
                    )
                }

                // `X.type` of a Kotlin object: `SINGLETONtpt` over `TERMREF <object>` qualified by its package (or by
                // its owner chain when nested), which is what scalac itself pickles for `Registry.type`. Where the
                // semantic reader resolves a type there is no tree wrapper, only the `TERMREF`.
                is Scala3TypeRef.ModuleSingleton -> {
                    val termRef = buffer {
                        writeByte(TastyFormat.TERMREF())
                        writeNat(names.utf8(ref.simpleName.toString()))
                    } + qualifier(ref.objectRef)
                    ByteRope(if (semantic) termRef else buffer { writeByte(TastyFormat.SINGLETONtpt()) } + termRef)
                }

                // A wildcard type argument is a bounds node in place of a type: `TYPEBOUNDStpt(<lower>, <upper>)` in
                // tree position and `TYPEBOUNDS` where the semantic reader resolves the argument.
                is Scala3TypeRef.BoundedWildcard -> {
                    ByteRope(
                        [
                            callRecursive(ref.lowerBound, owner, semantic),
                            callRecursive(ref.upperBound, owner, semantic),
                        ],
                    ).framedAs(if (semantic) TastyFormat.TYPEBOUNDS() else TastyFormat.TYPEBOUNDStpt())
                }

                is Scala3TypeRef.TypeParam -> {
                    val enclosing =
                        // guard on a type parameter bound shape that an unsupported input can violate
                        @Suppress("ForbiddenMethodCall")
                        requireNotNull(owner) {
                            "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
                        }
                    // The enclosing qualifier routes through the EXISTING typeRef()/ownerReference() writers
                    // rather than a hardcoded package-rooted pair, so a NESTED enclosing class (Either.Left)
                    // resolves too: `TYPEREF A -> THIS -> TYPEREF Left -> THIS -> TYPEREF Either$ -> TERMREFpkg
                    // arrow.core`.
                    val enclosingRef = enclosing.selfRef()
                    val param = ByteRope(
                        [
                            ByteRope(
                                buffer {
                                    writeByte(TastyFormat.TYPEREF())
                                    writeNat(names.utf8(ref.simpleName.toString()))
                                } + buffer { writeByte(TastyFormat.THIS()) },
                            ),
                            callRecursive(enclosingRef, null, false),
                        ],
                    )
                    if (ref.andAnyRef) {
                        ByteRope([param, callRecursive(Scala3TypeRef.ANY_REF, null, true)])
                            .framedAs(TastyFormat.ANDtype())
                    } else {
                        param
                    }
                }
            }
        }

    /** [owner]'s own [Scala3TypeRef] self reference — [Scala3TypeRef.Nested] under [Scala3ClassDef.owner]
     *  when nested, otherwise the flat top-level factory (which [Scala3ClassDef.packageName] being
     *  nullable here still needs, unlike [Scala3TypeRef.TopLevel]'s own non-null field). */
    private fun Scala3ClassDef.selfRef(): Scala3TypeRef =
        owner?.let { Scala3TypeRef.Nested(it, simpleName) } ?: Scala3TypeRef.inPackage(packageName, simpleName)

    /**
     * `APPLIEDtpt(tycon, arg*)` / `APPLIEDtype(tycon, arg*)` — an applied generic type such as
     * `scala.Array[Color]`. `APPLIEDtpt` is the tag a *declared* result type uses
     * (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`).
     *
     * Real dotc reads a type child through one of TWO readers depending on the surrounding TASTY grammar
     * production, never on whether the reference is applied: `readTpt()`/`readTree()` (the tree reader) has
     * an explicit `case APPLIEDtpt` (162) and is
     * used for genuine tree positions; `readType()` (the semantic reader) has a case for `APPLIEDtype`
     * (161) and NO case for 162 at all, and is used for a handful of positions always resolved as a
     * computed Type — an `IDENTtpt` node's own trailing type, a class-level (non-`tpt`) `TYPEBOUNDS`'s
     * lo/hi, and (transitively, through [selfAwareApplied]) a primary-constructor value parameter's
     * applied type. [semantic] says which reader position is being written; it recurses into the type constructor AND
     * every type argument so a nested applied argument (`Map<String, List<Int>>`) gets the correct tag.
     */
    private val appliedTypeFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, Boolean, ByteRope> =
        DeepRecursiveFunction { (ref, owner, semantic) ->
            val head = ref.withTypeArguments([])
            val tag = if (semantic) Scala3TreePickler.SEMANTIC_APPLIED_TYPE_TAG else Scala3TreePickler.APPLIED_TYPE_TAG
            ByteRope(
                [callRecursive(typeRefFunction, head, owner, semantic)] +
                    ref.typeArguments.map { callRecursive(typeRefFunction, it, owner, semantic) },
            ).framedAs(tag)
        }

    /**
     * `THIS -> TYPEREF <owner>$ -> (THIS -> TYPEREF <outer>$ -> ... -> TERMREFpkg <pkg>)` — the owner's own
     * module-class reference, recursively owner-qualified while it is nested and package-qualified once it is
     * top-level. Written in one pass into a single buffer, so the cost is linear in the chain length.
     *
     * Every [Scala3TypeRef.owner] this pickler ever sees denotes an OBJECT (a Kotlin nested class is
     * modelled as a companion-object member — see `Scala3Tree.kt`'s own KDoc paragraph and
     * `Scala3ObjectDef.nestedClasses`), so the OBJECTCLASS `<name>$` name-table form is the only shape ever
     * needed here, with no "owner is an object" discriminator flag. A CLASS owner does NOT reuse this shape,
     * so it never routes through here
     * (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false`).
     */
    internal fun ownerReference(owner: Scala3TypeRef): ByteArray = buffer {
        tailrec fun findCurrent(current: Scala3TypeRef,): Scala3TypeRef {
            val moduleNameRef = names.objectClass(names.utf8(current.simpleName.toString()))
            writeByte(TastyFormat.THIS())
            writeByte(TastyFormat.TYPEREF())
            writeNat(moduleNameRef)
            return if (current !is Scala3TypeRef.Nested) {
                current
            } else {
                findCurrent(current.owner)
            }
        }

        val current = findCurrent(owner)
        val rootBytes = rootQualifier(current)
        writeBytes(rootBytes, rootBytes.size)
    }

    /**
     * The package-or-owner qualifier that follows a bare `TYPEREF <name>`: [ownerReference] (`THIS ->
     * ...`) for a [Scala3TypeRef.Nested] ref, otherwise a `TERMREFpkg` over its own package. Shared by
     * [ownerModuleTypeRef] and [classSymbolRef] (through [Scala3ClassDef.selfRef]) so both write the same
     * qualifier shape for the same logical owner.
     */
    internal fun qualifier(ref: Scala3TypeRef): ByteArray =
        if (ref is Scala3TypeRef.Nested) ownerReference(ref.owner) else rootQualifier(ref)

    /** The qualifier of a ref that has no owner of its own: its package, the empty package, or an error. */
    private fun rootQualifier(ref: Scala3TypeRef): ByteArray = when (ref) {
        is Scala3TypeRef.Nested -> {
            error("a nested ref '${ref.simpleName}' has an owner qualifier, not a root one")
        }

        is Scala3TypeRef.PackageRooted -> {
            buffer {
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(ref.packageName))
            }
        }

        is Scala3TypeRef.EmptyPackageTopLevel, is Scala3TypeRef.EmptyPackageAlias -> {
            buffer {
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(null))
            }
        }

        is Scala3TypeRef.TypeParam -> {
            error("a type-parameter ref '${ref.simpleName}' has no package or owner qualifier")
        }

        is Scala3TypeRef.BoundedWildcard -> {
            error("a wildcard type argument has no package or owner qualifier")
        }

        is Scala3TypeRef.ModuleSingleton -> {
            error("a module singleton '${ref.simpleName}' is qualified through its object reference")
        }
    }

    /**
     * Applied types are legal (see [appliedType]); only an applied *type-parameter* reference has no
     * measured TASTY form and stays unsupported (higher-kinded types are not supported).
     */
    internal fun requireSupportedReference(ref: Scala3TypeRef) {
        require(!(ref.isTypeParamRef && ref.typeArguments.isNotEmpty())) {
            "applied type-parameter reference '$ref' has no measured TASTY form; higher-kinded types are out " +
                "of scope for v1"
        }
    }

    // ---- address-based self-references ----

    /**
     * Like [tpt], but aware that [ref] may reference one of [methodTypeParamLabels]' keys — [defDef]'s OWN
     * type parameter(s) (e.g. the `A` in `fun <A> identity(a: A): A`, or Arrow's own `fun <A> A.left():
     * Either<A, Nothing>`), a shape [tpt] cannot handle: it has no enclosing [Scala3ClassDef] to qualify
     * such a reference by name, because a method type parameter is not a class member. [methodTypeParamLabels]
     * maps each such parameter's bare name to a label UNIQUE to the current [defDef] call (never just the
     * bare name — see [defDef]'s own KDoc for why two sibling generic methods sharing a parameter name
     * would otherwise collide). Used ONLY for a DEFDEF's own receiver/parameter/return types; every other
     * call site keeps calling [tpt] directly.
     */
    internal fun selfAwareTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        if (ref.isTypeParamRef) {
            methodTypeParamLabels[ref.simpleName]?.let { label ->
                return selfReference(ref, label, wrapInIdentTpt = true)
            }
        }
        if (ref.isApplied) return selfAwareApplied(ref, owner, methodTypeParamLabels)
        return plain(tpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s primary-constructor-only counterpart. [primaryConstructor]'s own value-parameter
     * PARAM type always uses [identTpt] UNCONDITIONALLY, even for a plain `Int` — real scalac's own
     * primary-constructor idiosyncrasy (proof: tastyDumpFixtures/scala-case-class-constructor-params) —
     * unlike [selfAwareTpt] (used by [defDef]'s ordinary method params), which only wraps [identTpt] when
     * [ref] is itself a type-param reference. Reusing [selfAwareTpt] for [primaryConstructor] would drop that
     * unconditional wrap for every non-type-param-typed constructor value parameter
     * (`class Circle(val radius: Double)`). A fresh ctor `TYPEPARAM` self-reference resolves via
     * [selfReference], and an applied ctor-param type's own type ARGUMENTS route through [selfAwareApplied]
     * (not measured, not exercised by any test).
     */
    internal fun selfAwareCtorParamTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        ctorTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        if (ref.isTypeParamRef) {
            ctorTypeParamLabels[ref.simpleName]?.let { label ->
                return selfReference(ref, label, wrapInIdentTpt = true)
            }
        }
        if (ref.isApplied) {
            val identPrefix = plain(
                buffer {
                    writeByte(TastyFormat.IDENTtpt())
                    writeNat(names.utf8(ref.simpleName.toString()))
                },
            )
            return concatPicked([identPrefix, selfAwareApplied(ref, owner, ctorTypeParamLabels, semantic = true)])
        }
        return plain(identTpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s nested-argument-position counterpart, mirroring [typeRef] vs [tpt]'s own split: a
     * nested applied-type argument never gets the [identTpt] sugar wrapper (the established
     * simplification — "constructor parameter types stay TYPEREF, not IDENTtpt" — extended here to any
     * nested argument position), self-referencing or not.
     */
    internal fun selfAwareTypeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
        semantic: Boolean = false,
    ): Picked = selfAwareTypeRefFunction(ref, owner, SelfAwareMode(methodTypeParamLabels, semantic))

    private data class SelfAwareMode(val methodTypeParamLabels: Map<NonEmptyString, String>, val semantic: Boolean)

    private val selfAwareTypeRefFunction:
        DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, SelfAwareMode, Picked> =
        DeepRecursiveFunction { (ref, owner, mode) ->
            if (ref.isTypeParamRef) {
                mode.methodTypeParamLabels[ref.simpleName]?.let { label ->
                    val param = selfReference(ref, label, wrapInIdentTpt = false)
                    return@DeepRecursiveFunction if (ref is Scala3TypeRef.TypeParam && ref.andAnyRef) {
                        lengthFramedPicked(
                            TastyFormat.ANDtype(),
                            concatPicked([param, plain(typeRef(Scala3TypeRef.ANY_REF, owner, semantic = true))]),
                        )
                    } else {
                        param
                    }
                }
            }
            if (ref is Scala3TypeRef.BoundedWildcard) {
                // A wildcard bound can name a method type parameter (`Column[? >: S]`), so both bounds recurse here.
                return@DeepRecursiveFunction lengthFramedPicked(
                    if (mode.semantic) TastyFormat.TYPEBOUNDS() else TastyFormat.TYPEBOUNDStpt(),
                    concatPicked(
                        [
                            callRecursive(selfAwareTypeRefFunction, ref.lowerBound, owner, mode),
                            callRecursive(selfAwareTypeRefFunction, ref.upperBound, owner, mode),
                        ],
                    ),
                )
            }
            if (ref.isApplied) {
                return@DeepRecursiveFunction callRecursive(selfAwareAppliedFunction, ref, owner, mode)
            }
            plain(typeRef(ref, owner, mode.semantic))
        }

    /** [appliedType], but recursing through [selfAwareTypeRef] so a self-referencing argument (`Box[A]`) resolves too. */
    private fun selfAwareApplied(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
        semantic: Boolean = false,
    ): Picked = selfAwareAppliedFunction(ref, owner, SelfAwareMode(methodTypeParamLabels, semantic))

    private val selfAwareAppliedFunction:
        DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, SelfAwareMode, Picked> =
        DeepRecursiveFunction { (ref, owner, mode) ->
            requireSupportedReference(ref)
            val head = ref.withTypeArguments([])
            val inner = concatPicked(
                listOf(
                    callRecursive(
                        selfAwareTypeRefFunction,
                        head,
                        owner,
                        mode,
                    ),
                ) + ref.typeArguments.map { callRecursive(selfAwareTypeRefFunction, it, owner, mode) },
            )
            val tag = if (mode.semantic) {
                Scala3TreePickler.SEMANTIC_APPLIED_TYPE_TAG
            } else {
                Scala3TreePickler.APPLIED_TYPE_TAG
            }
            lengthFramedPicked(tag, inner)
        }

    /**
     * The measured shape (a real-scalac 3.3.8 ground-truth spike over `identity[A](a: A): A` — see
     * `defDef()`'s own KDoc) for a reference to a method's own type parameter: `IDENTtpt(name) ->
     * TYPEREFdirect(<address of the TYPEPARAM's own tag byte>)`. Kettle always writes a FRESH
     * `TYPEREFdirect` for every occurrence — never dotc's own `SHAREDtype` de-duplication for a second
     * reference to the same parameter. [label] is the
     * SCOPED label (see [defDef]'s own KDoc) this reference's patch targets, never the bare parameter name.
     */
    private fun selfReference(
        ref: Scala3TypeRef,
        label: String,
        wrapInIdentTpt: Boolean,
    ): Picked {
        val identPrefix = if (wrapInIdentTpt) {
            buffer {
                writeByte(TastyFormat.IDENTtpt())
                writeNat(names.utf8(ref.simpleName.toString()))
            }
        } else {
            ByteArray(0)
        }
        val refTag = buffer { writeByte(TastyFormat.TYPEREFdirect()) }
        val placeholderOffset = identPrefix.size + refTag.size
        val bytes = identPrefix + refTag + addrPlaceholder()
        return Picked(bytes, patches = [Patch(placeholderOffset, label)])
    }

    /**
     * `TYPEREFsymbol(<address of [owner]'s own TYPEDEF>) -> qual_Type` — an address-based reference to a
     * class's own not-yet-complete symbol, qualified by nothing but its enclosing package or module. This
     * is the CRTP bound-HEAD shape (`Builder<T : Builder<T>>`'s own `Builder`): real dotc needs no `THIS`
     * indirection here, unlike [classTypeParamSymbolRef]'s own argument-position prefix.
     */
    private fun classSymbolRef(owner: Scala3ClassDef, classLabel: String): Picked {
        val refTag = buffer { writeByte(TastyFormat.TYPEREFsymbol()) }
        val placeholderOffset = refTag.size
        val qual = qualifier(owner.selfRef())
        return Picked(refTag + addrPlaceholder() + qual, patches = [Patch(placeholderOffset, classLabel)])
    }

    /**
     * `TYPEREFsymbol(<address of the TYPEPARAM labelled [selfLabel]>) -> THIS -> classSymbolRef` — the
     * argument-position self-reference shape (`Comparable<T>`'s inner `T`, or `Builder<T>`'s own `T`): an
     * address to the type parameter's own symbol, prefixed by the enclosing class reached through [owner]'s
     * own not-yet-complete symbol. Matches real dotc's measured `TYPEREFsymbol -> THIS -> TYPEREFsymbol ->
     * TERMREFpkg` shape.
     */
    private fun classTypeParamSymbolRef(
        owner: Scala3ClassDef,
        classLabel: String,
        selfLabel: String,
    ): Picked {
        val refTag = buffer { writeByte(TastyFormat.TYPEREFsymbol()) }
        val selfRef = Picked(refTag + addrPlaceholder(), patches = [Patch(refTag.size, selfLabel)])
        val thisTag = plain(buffer { writeByte(TastyFormat.THIS()) })
        return concatPicked([selfRef, thisTag, classSymbolRef(owner, classLabel)])
    }
}
