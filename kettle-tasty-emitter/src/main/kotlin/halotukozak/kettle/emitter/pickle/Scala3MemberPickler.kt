package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.classfile.usingLastJvmName
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3CapturedSuperclassInline
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultGetter
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3KTypeInline
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3SuspendAdapter
import halotukozak.kettle.model.scala3.Scala3SuspendLambdaInline
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Pickles member `DEFDEF`/`VALDEF` nodes for [Scala3TreePickler]: methods with their clause layout, mutable
 * setters, plain values and the `@targetName` annotation. Name-table intern order is part of the contract,
 * so the calls inside [defDef] stay in the order they had when this lived in [Scala3TreePickler].
 */
internal class Scala3MemberPickler(
    private val names: NameTableWriter,
    private val types: Scala3TypePickler,
    private val patchScopes: PatchScopes,
) {
    /**
     * `@scala.annotation.targetName("...")` on a DEFDEF -- the real JVM name
     * [halotukozak.kettle.emitter.VarargOverloadDisambiguation.targetNames] chose for a same-erasure vararg
     * overload, in the byte shape measured from real scalac: `ANNOTATION -> TYPEREF(targetName) -> APPLY ->
     * SELECTin(<init>) -> STRINGconst`. Unlike [annotation] (which has no constructor argument at all, or a
     * type argument in TYPEAPPLY position), this constructor takes a single `java.lang.String` value
     * argument -- no `TYPEAPPLY`, a `STRINGconst` directly inside `APPLY`.
     */
    private fun targetNameAnnotation(targetName: String): ByteArray = stringAnnotation(NES("targetName"), targetName)

    /** `@scala.annotation.<simpleName>("<text>")`, an annotation whose only constructor argument is a string. */
    private fun stringAnnotation(simpleName: NonEmptyString, text: String): ByteArray {
        val tpe = Scala3TypeRef.TopLevel(NES("scala.annotation"), simpleName)
        val typeTree = types.typeRef(tpe, owner = null)
        val ctorRef = names.signedRef(
            names.utf8(CONSTRUCTOR_NAME.toString()),
            names.qualified(tpe.dottedName),
            [names.qualified(Scala3TypeRef.STRING.dottedName)],
        )
        val selectIn = buffer {
            writeNat(ctorRef)
            writeByte(TastyFormat.NEW())
        } + typeTree + typeTree
        val ctorSelect = lengthFramed(TastyFormat.SELECTin(), selectIn)
        val arg = buffer {
            writeByte(TastyFormat.STRINGconst())
            writeNat(names.utf8(text))
        }
        return lengthFramed(TastyFormat.ANNOTATION(), typeTree + lengthFramed(TastyFormat.APPLY(), ctorSelect + arg))
    }

    /**
     * A method: `DEFDEF <name> <typeParams> [<contextParams> [SPLITCLAUSE]] [<receiverParam>]
     * [SPLITCLAUSE] (<params> | EMPTYCLAUSE | nothing) <returnType> [EXTENSION]`.
     *
     * A leading `using` clause matches real scalac:
     *   `def f(using x: T): R`         -> PARAM(GIVEN), no separator
     *   `def f(using x: T)(y: U): R`   -> PARAM(GIVEN), SPLITCLAUSE, PARAM
     *   `def f(using x: T)(): R`       -> PARAM(GIVEN), EMPTYCLAUSE (Kettle's own always-parenthesized shape)
     * `GIVEN` is written INSIDE each context PARAM's own length-framed body, right after its type tree —
     * NOT in the trailing-flags slot where `EXTENSION` lives. An empty `contextParams` emits zero new
     * bytes, so this is a pure additive change; a context clause plus an extension receiver combines the
     * same way (`[PARAM(GIVEN), SPLITCLAUSE, PARAM]`).
     *
     * Extension methods match real scalac too:
     *   receiver + zero own params -> PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION
     *   receiver + N own params    -> PARAM(receiver), SPLITCLAUSE, PARAM x N, <returnType>, EXTENSION
     * `SPLITCLAUSE` separates the receiver clause from a NON-EMPTY own clause only; `EMPTYCLAUSE` needs no
     * separator. `EXTENSION` is written LAST, after the return type — the same trailing-flags slot
     * `pickleClass()` uses for CASE/ENUM/SEALED/TRAIT/ABSTRACT. A null `receiverParam` emits neither byte.
     *
     * A method's OWN declared type parameters (`fun <A> identity(a: A): A`) reuse
     * [constructorLevelTypeParam]'s flag set exactly (no `PRIVATE`/`LOCAL`/variance), unlike
     * [Scala3TypePickler.classLevelTypeParam]'s, and are written FIRST, before the receiver/own-parameter clauses.
     * An extension whose receiver mentions none of them writes them after the receiver clause instead
     * ([typeParamsCanFollowReceiver], [namesWithLeadingTypeClause]), with no `SPLITCLAUSE` next to them.
     *
     * Once a method declares its own type parameter, its receiver/parameter/return types can reference
     * that same parameter (`fun <A> A.left(): Either<A, Nothing>`). Such a reference pickles as
     * `IDENTtpt(name) -> TYPEREFdirect(<address>)`, where the address is the exact byte offset of the
     * `TYPEPARAM` node's own tag relative to the start of the `ASTs` section — the one narrow address
     * back-reference this pickler ever writes (class KDoc, invariant 1), because a method type parameter
     * is not a class member and so has no by-name owner chain to qualify it. Every such address is a
     * small, purely LOCAL patch resolved before [defDef] returns (see [resolvePatches]); a
     * [Scala3DefDef] with no `typeParams` writes no address patch
     * (`selfAwareTpt`/`selfAwareTypeRef` degrade to a no-op wrapper around [Scala3TypePickler.tpt]/[Scala3TypePickler.typeRef]).
     */
    internal fun defDef(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        targetName: String? = null,
        enclosingThisType: ByteArray? = null,
        typeClauseFollowsReceiver: Boolean = false,
    ): Picked {
        // Labels are keyed by a STRING unique to this one defDef() call, not by the bare type-parameter
        // name: two independent generic methods sharing the SAME owner (e.g. two sibling members of one
        // object, both declaring their own "A") would otherwise collide once concatPicked merges every
        // sibling's labels into one flat map -- the LAST "A" written would silently win, and an EARLIER
        // method's patch would resolve to a LATER method's TYPEPARAM address. `patchScopeCounter` (an
        // instance field, since one Scala3TreePickler instance pickles exactly one Scala3SourceUnit — see
        // the class KDoc/every call site) guarantees a fresh scope per DEFDEF regardless of sibling names.
        val scopeId = patchScopes.next()
        val methodTypeParamLabels = def.typeParams.associate { it.name to "defdef$scopeId:${it.name}" }

        val typeParamsAfterReceiver = typeClauseFollowsReceiver && def.typeParamsCanFollowReceiver()
        val reifiedAfterReceiver = typeClauseFollowsReceiver && def.reifiedParamsCanFollowReceiver()
        val curriedBody = pickleInlineTwin(
            def,
            owner,
            enclosingThisType,
            scopeId,
            methodTypeParamLabels,
            typeParamsAfterReceiver,
        )

        val clauses = curriedBody?.clauses
            ?: pickleParamClauses(def, owner, methodTypeParamLabels, typeParamsAfterReceiver || reifiedAfterReceiver)

        val rhs = curriedBody?.rhs ?: pickleDefDefRhsPlaceholder(def.isAbstract)

        val flags = pickleDefDefFlags(def)

        // A TYPEPARAM's own tag byte is the target every self-reference patch resolves against — labelled
        // at LOCAL offset 0 of its own Picked, so concatPicked's uniform shifting lands it at the right
        // final offset with no separate offset bookkeeping here.
        val typeParams = pickleMethodTypeParams(def.typeParams, owner, methodTypeParamLabels)
        val receiverEnd = if (curriedBody == null) RECEIVER_CLAUSE_END else 1
        val typeAndParamClauses = typeAndParamClauses(
            def,
            typeParams,
            clauses,
            receiverEnd,
            typeParamsAfterReceiver,
            reifiedAfterReceiver,
        )

        val jvmName = if (def.usingLast) usingLastJvmName(targetName ?: def.name.toString()) else targetName

        // Built LAST, immediately before content is assembled -- this DEFDEF's own name/params/tpt must
        // intern first, matching real scalac's own flags-then-annotations order (mirroring pickleClass).
        val annotations = plain(
            (
                if (def.synthesis is Scala3CurriedInline || def.synthesis is Scala3SuspendLambdaInline) {
                    stringAnnotation(NES("compileTimeOnly"), CURRIED_COMPILE_TIME_ONLY_MESSAGE)
                } else {
                    ByteArray(0)
                }
            ) +
                (jvmName?.let { targetNameAnnotation(it) } ?: ByteArray(0)),
        )

        val content = concatPicked(
            listOf(plain(buffer { writeNat(defDefNameRef(def)) })) +
                typeAndParamClauses +
                listOf(
                    // A suspend-derived DEFDEF's return type pickles as ORtype(<returnType>,
                    // CoroutineSuspended) instead of the bare type -- every other DEFDEF keeps selfAwareTpt's
                    // existing, unchanged path. Evaluated INLINE here, not as an earlier `val` -- this
                    // DEFDEF's own name must intern BEFORE its return type (the golden name-table order
                    // every other slot in this list already preserves; hoisting this into a val declared
                    // before `content` would intern the return type FIRST instead, shifting every later
                    // name-table index for every DEFDEF, suspend or not).
                    pickleDefDefReturnType(def, owner, methodTypeParamLabels),
                    rhs,
                    flags,
                    annotations,
                ),
        )
        // Deliberately NOT resolved here: this DEFDEF's own byte-0 is not yet "the start of the ASTs
        // section" (it still needs to be embedded in a TEMPLATE, a TYPEDEF, and a PACKAGE) — resolving now
        // would patch in the wrong (too-small) address. Every patch/label bubbles up, unresolved, to
        // pickle()'s own top level, the only place "offset 0" is truly the ASTs section's own start.
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    /**
     * Every parameter clause of [def], in `DEFDEF` child order: context, its split, receiver, its split, own,
     * trailing split, trailing using.
     */
    private fun pickleParamClauses(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): List<Picked> {
        // Each clause below is a separate `val`, evaluated top to bottom in this exact order, because that
        // order fixes name-table intern order -- it must match real scalac's own clause order (context
        // names, then the receiver name, then own parameter names, then the trailing suspend parameter).
        // Reordering these `val`s changes intern order, so the clause-building logic lives in helper
        // functions while every call site stays here, in this sequence.
        val leadingContext = if (def.usingLast) emptyList() else def.contextParams
        val contextClause = pickleUsingParams(leadingContext, owner, methodTypeParamLabels)

        // SPLITCLAUSE separates the using clause from a following NON-EMPTY clause only -- EMPTYCLAUSE is
        // self-delimiting and needs no separator, the same rule the receiver clause already follows.
        val contextSplitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = leadingContext.isNotEmpty(),
            rightNonEmpty = def.receiverParam != null || def.params.isNotEmpty(),
        )

        val receiverClause = pickleReceiverClause(def.receiverParam, owner, methodTypeParamLabels)

        val splitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = def.receiverParam != null && !typeParamsAfterReceiver,
            rightNonEmpty = def.params.isNotEmpty(),
        )

        // A repeated parameter ends its clause, so the parameters after one in the middle form the next clause.
        val ownClauses = def.paramClauses
        val clause = pickleOwnParamClause(def, ownClauses.first(), owner, methodTypeParamLabels)

        val laterClauses = ownClauses.drop(1).withIndex().map { [index, params] ->
            concatPicked(
                [
                    pickleSplitClauseIfBothNonEmpty(
                        leftNonEmpty = ownClauses[index].isNotEmpty(),
                        rightNonEmpty = params.isNotEmpty(),
                    ),
                    pickleParamsClause(params, owner, methodTypeParamLabels),
                ],
            )
        }

        // The trailing `using Continuation[T]` clause -- a suspend-derived DEFDEF only, built by the same
        // [pickleUsingParams] helper as contextClause above (identical PARAM(name, type, GIVEN) inner
        // shape), just fed def.suspendClause?.param instead of def.contextParams, and positioned AFTER
        // `clause` (the ordinary own params) rather than before it. The SPLITCLAUSE rule mirrors
        // contextSplitClause's own "only between two non-empty clauses" rule, measured separately for this
        // TRAILING position as [..own PARAMs.., SPLITCLAUSE, PARAM]
        // (proof: tastyDumpFixtures/scala-trailing-using-clause-splitclause-placement).
        val trailingContext = if (def.usingLast) def.contextParams else emptyList()
        val trailingUsing = trailingContext + listOfNotNull(def.suspendClause?.param) + def.reifiedTagParams
        val trailingUsingClause = pickleUsingParams(
            trailingUsing,
            owner,
            methodTypeParamLabels,
        )

        val trailingSplitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = trailingUsing.isNotEmpty(),
            rightNonEmpty = def.params.isNotEmpty(),
        )

        return listOf(
            contextClause,
            contextSplitClause,
            receiverClause,
            splitClause,
            clause,
            concatPicked(laterClauses),
            trailingSplitClause,
            trailingUsingClause,
        )
    }

    /**
     * The PARAM list for a `using` clause -- each parameter carries a trailing GIVEN flag byte. Shared by
     * [defDef]'s leading context-parameter clause and its trailing suspend-continuation clause, which pickle
     * to the identical PARAM(name, type, GIVEN) shape and differ only in which params they're given and
     * where the caller places the result.
     */
    private fun pickleUsingParams(
        params: List<Scala3Param>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = concatPicked(
        params.map { param ->
            val inner = concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(param.name.toString())) }),
                    types.selfAwareTpt(param.type, owner, methodTypeParamLabels),
                    plain(buffer { writeByte(TastyFormat.GIVEN()) }),
                ],
            )
            lengthFramedPicked(TastyFormat.PARAM(), inner)
        },
    )

    /** A SPLITCLAUSE byte, written only when both neighbouring clauses are non-empty; otherwise nothing. */
    private fun pickleSplitClauseIfBothNonEmpty(leftNonEmpty: Boolean, rightNonEmpty: Boolean): Picked = plain(
        if (leftNonEmpty && rightNonEmpty) {
            buffer { writeByte(TastyFormat.SPLITCLAUSE()) }
        } else {
            ByteArray(0)
        },
    )

    /**
     * The receiver's own PARAM, evaluated as its own `val` at [defDef]'s call site (not folded into
     * [pickleUsingParams]) because the receiver's name must intern BEFORE the own parameters' names,
     * exactly matching real scalac's own clause order, so this stays a distinct step rather than a shared
     * loop over an assembled param list.
     */
    private fun pickleReceiverClause(
        receiverParam: Scala3Param?,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = receiverParam?.let { rp ->
        val inner = concatPicked(
            [
                plain(
                    buffer {
                        writeNat(names.utf8(rp.name.toString()))
                    },
                ),
                types.selfAwareTpt(rp.type, owner, methodTypeParamLabels),
            ],
        )
        lengthFramedPicked(TastyFormat.PARAM(), inner)
    } ?: plain(ByteArray(0))

    /**
     * The method's own, non-contextual parameter clause. [Scala3Param.isVararg] maps its single element to
     * `scala.Array[T]`'s repeated-parameter encoding instead of a bare PARAM -- validated here rather than
     * at construction time because it is this pickling step, not [Scala3DefDef] itself, that depends on
     * the `scala.Array[T]` shape and the trailing position.
     */
    private fun pickleOwnParamClause(
        def: Scala3DefDef,
        params: List<Scala3Param>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = when {
        params.isNotEmpty() -> {
            pickleParamsClause(params, owner, methodTypeParamLabels)
        }

        def.hasParamClause -> {
            plain(buffer { writeByte(TastyFormat.EMPTYCLAUSE()) })
        }

        else -> {
            plain(ByteArray(0))
        }
    }

    /** The `PARAM`s of one clause [params]; a repeated one must be the last of the clause. */
    private fun pickleParamsClause(
        params: List<Scala3Param>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = concatPicked(
        params.map { param ->
            require(!param.isVararg || (param.type.isScalaArray && param.type.typeArguments.size == 1)) {
                "a repeated parameter's own type must be the scala.Array[T] mapping; got " +
                    "${param.type} for '${param.name}'"
            }
            require(!param.isVararg || param === params.last()) {
                "a repeated parameter must be the last parameter of its clause; got '${param.name}'"
            }
            val paramType = if (param.isVararg) {
                Scala3TypeRef.repeated(param.type.typeArguments.single())
            } else {
                param.type
            }
            val inner = concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(param.name.toString())) }),
                    types.selfAwareTpt(paramType, owner, methodTypeParamLabels),
                    plain(buffer { if (param.hasDefault) writeByte(TastyFormat.HASDEFAULT()) }),
                ],
            )
            lengthFramedPicked(TastyFormat.PARAM(), inner)
        },
    )

    private fun defDefNameRef(def: Scala3DefDef): Int = when (val synthesis = def.synthesis) {
        is Scala3DefaultGetter ->
            names.defaultGetter(names.utf8(synthesis.method.toString()), synthesis.parameterIndex)

        else -> names.utf8(def.name.toString())
    }

    /**
     * A minimal placeholder rhs, written strictly between the return-type `tpt` and the flags block -- the
     * byte-order contract `TreeUnpickler.createMemberSymbol` reads (name -> params -> tpt -> rhs (MAY be
     * empty) -> modifiers). It is a single `UNITconst` byte (TASTY tag 2, a "simple tree tag" needing no
     * length framing), the absolute minimal legal non-empty rhs term (verified: real scalac 3.3.8/3.8.4
     * accepts it and real JVM execution still dispatches correctly to kotlinc's real compiled bytecode via
     * runtime backing -- the placeholder is compile-time-only scaffolding, NEVER executed).
     *
     * WHY a placeholder is needed at all: real dotc's `TreeUnpickler.normalizeFlags` computes the
     * `Deferred` (abstract) flag PURELY from rhs ABSENCE (`rhsIsEmpty`, i.e. `nothingButMods(end)` -- true
     * iff the NEXT byte after `tpt` is already a modifier tag), never from any explicit flags byte, for any
     * non-constructor, non-`PARAM`-tagged term member: `if (lacksDefinition && tag != PARAM) flags |=
     * Deferred`. Kettle writes no real body for any member (dispatch happens via runtime-backing
     * bytecode patches, never via a pickled tree), so without this placeholder EVERY derived method would
     * look abstract to dotc regardless of the real Kotlin source.
     *
     * Written ONLY when `!isAbstract` -- a genuinely-abstract member's rhs stays empty,
     * and dotc's own `Deferred` inference then correctly still applies.
     */
    private fun pickleDefDefRhsPlaceholder(isAbstract: Boolean): Picked = plain(
        if (!isAbstract) {
            buffer { writeByte(TastyFormat.UNITconst()) }
        } else {
            ByteArray(0)
        },
    )

    /**
     * The explicit `ABSTRACT` TASTY flag: written for a genuinely abstract member, BEFORE the existing
     * `EXTENSION` byte -- symmetry with `pickleClass`'s own already-correct class-level `ABSTRACT` write.
     * This is belt-and-braces, not the load-bearing mechanism: dotc's own `rhsIsEmpty`-driven inference in
     * [pickleDefDefRhsPlaceholder] already handles the semantic on its own (an explicit flag write ALONE,
     * with no rhs change, would be a complete no-op for the false-abstract direction).
     *
     * Deliberately untouched siblings, each for its own measured reason: [primaryConstructor]/
     * [moduleConstructor] are constructor-named, structurally exempt from `normalizeFlags`' `Deferred`
     * inference (`!name.isConstructorName`); [moduleValue] already writes a real initializer
     * ([constructorApply]), so its rhs was never empty; [caseAccessor] uses the TASTY `PARAM` tag, which
     * `normalizeFlags`' own `tag != PARAM` guard structurally exempts regardless of flags; [enumCaseValDef]
     * is an enum case's companion `val`, deliberately body-less with its own measured `CASE, STATIC, ENUM`
     * flag set -- it has no `isAbstract` fact at all (its input is a [Scala3EnumCase], not a
     * [Scala3ValDef]) and no measured symptom (objects are never subclassed).
     */
    private fun pickleDefDefFlags(def: Scala3DefDef): Picked = plain(
        buffer {
            if (def.isAbstract) writeByte(TastyFormat.ABSTRACT())
            if (def.synthesis is Scala3DefaultGetter) writeByte(TastyFormat.SYNTHETIC())
            if (def.isProtected) writeByte(TastyFormat.PROTECTED())
            if (def.isFinal) writeByte(TastyFormat.FINAL())
            if (def.isInlineTwin) writeByte(TastyFormat.INLINE())
            if (def.isExtension) writeByte(TastyFormat.EXTENSION())
            def.privateWithin?.let { qualifier ->
                writeByte(TastyFormat.PRIVATEqualified())
                writeByte(TastyFormat.TYPEREFpkg())
                writeNat(names.qualified(qualifier))
            }
        },
    )

    private fun inlineThisType(enclosingThisType: ByteArray?): ByteArray =
        enclosingThisType ?: error("an inline twin needs its enclosing object's type")

    /** The parameter clauses and call body of a [Scala3CurriedInline] def. */
    private class CurriedInlinePicked(val clauses: List<Picked>, val rhs: Picked)

    /** The clauses and body of the `inline` twin [def] is, or null for an ordinary method. */
    private fun pickleInlineTwin(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        enclosingThisType: ByteArray?,
        scopeId: Int,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): CurriedInlinePicked? = when (val synthesis = def.synthesis) {
        is Scala3CurriedInline -> pickleCurriedInline(
            def,
            synthesis,
            owner,
            inlineThisType(enclosingThisType),
            scopeId,
            typeParamLabels,
            typeParamsAfterReceiver,
        )

        is Scala3SuspendLambdaInline -> pickleSuspendLambdaInline(
            def,
            synthesis,
            owner,
            inlineThisType(enclosingThisType),
            scopeId,
            typeParamLabels,
            typeParamsAfterReceiver,
        )

        is Scala3CapturedSuperclassInline -> pickleCapturedInline(
            def,
            synthesis,
            owner,
            inlineThisType(enclosingThisType),
            scopeId,
            typeParamLabels,
            typeParamsAfterReceiver,
        )

        is Scala3KTypeInline -> pickleKTypeInline(
            def,
            synthesis,
            owner,
            inlineThisType(enclosingThisType),
            scopeId,
            typeParamLabels,
            typeParamsAfterReceiver,
        )

        else -> null
    }

    /**
     * `def name(<leading>)(inline <trailing>): R = name(<leading>, <trailing>)`, or, for an extension,
     * `extension (r: R) inline def name(<leading>)(inline <trailing>): T = r.name(<leading>, <trailing>)`: the receiver
     * clause, then the leading clause, then the second clause, each split by SPLITCLAUSE, the last parameter flagged
     * INLINE, and a body that calls the flat sibling by its SIGNED name on `this` of the enclosing object (an extension's
     * flat sibling takes the receiver in a clause of its own, so the call applies it first). Parameters are referenced by
     * the address of their own PARAM node, the shape scalac pickles for the same source (`TERMREFdirect`), so every PARAM
     * carries a label that the call's patches resolve against.
     */
    private fun pickleCurriedInline(
        def: Scala3DefDef,
        curried: Scala3CurriedInline,
        owner: Scala3ClassDef?,
        enclosingThisType: ByteArray,
        scopeId: Int,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): CurriedInlinePicked {
        val receiver = def.receiverParam
        val all = listOfNotNull(receiver) + def.params + curried.declaredTrailing
        val flatAll = listOfNotNull(receiver) + def.params + curried.trailing
        val labels = all.indices.map { "curried$scopeId:$it" }

        fun param(index: Int, isInline: Boolean): Picked {
            val inner = concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(all[index].name.toString())) }),
                    types.selfAwareTpt(all[index].type, owner, typeParamLabels),
                    plain(if (isInline) buffer { writeByte(TastyFormat.INLINE()) } else ByteArray(0)),
                ],
            )
            val framed = lengthFramedPicked(TastyFormat.PARAM(), inner)
            return framed.copy(labels = framed.labels + (labels[index] to 0))
        }

        fun split(): Picked = plain(buffer { writeByte(TastyFormat.SPLITCLAUSE()) })

        val receiverCount = if (receiver != null) 1 else 0
        val receiverClause = receiver
            ?.let { receiverParamClauses(param(0, isInline = false), split(), typeParamsAfterReceiver) }
            .orEmpty()
        val leading = def.params.indices.map { param(receiverCount + it, isInline = false) }
        val clauses = receiverClause + leading + split() + param(all.lastIndex, isInline = true)

        val signedName = names.signedRef(
            names.utf8(def.name.toString()),
            names.qualified(def.erasedName(def.returnType)),
            flatAll.map { names.qualified(def.erasedName(it.type)) },
            def.typeParams.size,
            paramsBeforeTypeParams = if (typeParamsAfterReceiver) 1 else 0,
        )
        val select = plain(
            buffer {
                writeByte(TastyFormat.SELECT())
                writeNat(signedName)
                writeByte(TastyFormat.THIS())
            } +
                enclosingThisType,
        )

        fun argument(label: String) = Picked(
            buffer { writeByte(TastyFormat.TERMREFdirect()) } + addrPlaceholder(),
            patches = [Patch(1, label)],
        )

        val receiverApplied = applyToFlatSibling(
            def,
            select,
            receiver?.let { argument(labels.first()) },
            typeParamLabels,
            typeParamsAfterReceiver,
        )
        val arguments = labels.drop(receiverCount).map(::argument).mapIndexed { index, argument ->
            curried.suspendAdapter
                ?.takeIf { index == def.params.size }
                ?.let { wrappedInAdapter(it, argument, owner, typeParamLabels) } ?: argument
        }
        val call = lengthFramedPicked(TastyFormat.APPLY(), concatPicked([receiverApplied] + arguments))
        val typed = lengthFramedPicked(
            TastyFormat.TYPED(),
            concatPicked([call, types.selfAwareTpt(def.returnType, owner, typeParamLabels)]),
        )
        return CurriedInlinePicked(clauses, typed)
    }

    /** `halotukozak.kettle.runtime.<adapter>[<type arguments>](argument)`. */
    private fun wrappedInAdapter(
        adapter: Scala3SuspendAdapter,
        argument: Picked,
        owner: Scala3ClassDef?,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val adapterSelect = plain(
            buffer {
                writeByte(TastyFormat.SELECT())
                writeNat(names.utf8(adapter.adapter.toString()))
                writeByte(TastyFormat.TERMREF())
                writeNat(names.utf8(SUSPEND_MODULE))
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(RUNTIME_PACKAGE))
            },
        )
        val typeApplied = lengthFramedPicked(
            TastyFormat.TYPEAPPLY(),
            concatPicked(
                [adapterSelect] + adapter.typeArguments.map { types.selfAwareTpt(it, owner, typeParamLabels) },
            ),
        )
        return lengthFramedPicked(TastyFormat.APPLY(), concatPicked([typeApplied, argument]))
    }

    /**
     * `def name(<params>): R = name(<params with each suspend lambda wrapped>)`: the twin of a method taking
     * `suspend (A) -> R`, whose parameter here is `A => Suspend[R]` and whose body wraps it with
     * `halotukozak.kettle.runtime.suspend[A, R](block)` before calling the flat sibling by its signed name. Pickled like
     * [pickleCurriedInline] with one clause, since the parameters stay together.
     */
    private fun pickleSuspendLambdaInline(
        def: Scala3DefDef,
        twin: Scala3SuspendLambdaInline,
        owner: Scala3ClassDef?,
        enclosingThisType: ByteArray,
        scopeId: Int,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): CurriedInlinePicked {
        val receiver = def.receiverParam
        val all = listOfNotNull(receiver) + def.params
        val flatAll = listOfNotNull(receiver) + twin.flatParams
        val labels = all.indices.map { "suspendLambda$scopeId:$it" }

        fun param(index: Int): Picked {
            val inner = concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(all[index].name.toString())) }),
                    types.selfAwareTpt(all[index].type, owner, typeParamLabels),
                ],
            )
            val framed = lengthFramedPicked(TastyFormat.PARAM(), inner)
            return framed.copy(labels = framed.labels + (labels[index] to 0))
        }

        fun split(): Picked = plain(buffer { writeByte(TastyFormat.SPLITCLAUSE()) })

        val receiverCount = if (receiver != null) 1 else 0
        val receiverClause = receiver
            ?.let { receiverParamClauses(param(0), split(), typeParamsAfterReceiver) }
            .orEmpty()
        val clauses = receiverClause + def.params.indices.map { param(receiverCount + it) }

        val signedName = names.signedRef(
            names.utf8(def.name.toString()),
            names.qualified(def.erasedName(def.returnType)),
            flatAll.map { names.qualified(def.erasedName(it.type)) },
            def.typeParams.size,
            paramsBeforeTypeParams = if (typeParamsAfterReceiver) 1 else 0,
        )
        val select = plain(
            buffer {
                writeByte(TastyFormat.SELECT())
                writeNat(signedName)
                writeByte(TastyFormat.THIS())
            } +
                enclosingThisType,
        )

        fun argument(label: String) = Picked(
            buffer { writeByte(TastyFormat.TERMREFdirect()) } + addrPlaceholder(),
            patches = [Patch(1, label)],
        )

        val arguments = def.params.indices.map { index ->
            val label = labels[receiverCount + index]
            val adapter = twin.adapters.firstOrNull { it.paramIndex == index }
            adapter?.let { wrappedInAdapter(it, argument(label), owner, typeParamLabels) } ?: argument(label)
        }
        val receiverApplied = applyToFlatSibling(
            def,
            select,
            receiver?.let { argument(labels.first()) },
            typeParamLabels,
            typeParamsAfterReceiver,
        )
        val call = lengthFramedPicked(TastyFormat.APPLY(), concatPicked([receiverApplied] + arguments))
        val typed = lengthFramedPicked(
            TastyFormat.TYPED(),
            concatPicked([call, types.selfAwareTpt(def.returnType, owner, typeParamLabels)]),
        )
        return CurriedInlinePicked(clauses, typed)
    }

    private fun completionClause(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        completionLabel: String,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked? {
        val continuation = def.suspendClause?.param ?: return null
        val inner = concatPicked(
            [
                plain(buffer { writeNat(names.utf8(continuation.name.toString())) }),
                types.selfAwareTpt(continuation.type, owner, typeParamLabels),
                plain(buffer { writeByte(TastyFormat.GIVEN()) }),
            ],
        )
        val framed = lengthFramedPicked(TastyFormat.PARAM(), inner)
        val separator = if (def.params.isNotEmpty()) {
            plain(buffer { writeByte(TastyFormat.SPLITCLAUSE()) })
        } else {
            plain(ByteArray(0))
        }
        return concatPicked([separator, framed.copy(labels = framed.labels + (completionLabel to 0))])
    }

    /**
     * `inline def name(<params>): R = inline Boxed.of[T] match case _: Boxed[x] => flatName(<params>)(new Super[x]
     * {}.asInstanceOf[Super[T]])`, pickled as scalac pickles it. The macro names primitives by their Java boxes and
     * refuses an abstract `T`; the match binds that type for the object expression.
     * A function with several reified parameters nests one match for each, and passes one object for each.
     */
    private fun pickleCapturedInline(
        def: Scala3DefDef,
        twin: Scala3CapturedSuperclassInline,
        owner: Scala3ClassDef?,
        enclosingThisType: ByteArray,
        scopeId: Int,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): CurriedInlinePicked {
        val receiver = def.receiverParam
        val labels = (listOfNotNull(receiver) + def.params).indices.map { "captured$scopeId:$it" }
        val contextLabels = def.contextParams.indices.map { "captured$scopeId:context$it" }
        val completionLabel = "captured$scopeId:completion"
        val clauses =
            capturedInlineClauses(def, owner, typeParamLabels, typeParamsAfterReceiver, labels, contextLabels) +
                listOfNotNull(completionClause(def, owner, completionLabel, typeParamLabels))

        val flatName = names.utf8(twin.flatName.toString())
        val select = plain(
            buffer {
                writeByte(TastyFormat.SELECT())
                writeNat(flatName)
                writeByte(TastyFormat.THIS())
            } +
                enclosingThisType,
        )
        val receiverApplied = applyToFlatSibling(
            def,
            select,
            receiver?.let { capturedArgument(labels.first()) },
            typeParamLabels,
            typeParamsAfterReceiver,
            leading = contextLabels.map(::capturedArgument),
        )
        val receiverCount = if (receiver != null) 1 else 0
        val ownApplied = if (def.params.isNotEmpty() || def.hasParamClause) {
            capturedApply(receiverApplied, labels.drop(receiverCount).map(::capturedArgument))
        } else {
            receiverApplied
        }
        val bindings = twin.evidence.indices.map { index ->
            CapturedBinding(boundTypeName(index), "captured$scopeId:bind$index", "captured$scopeId:anon$index")
        }
        val instances = twin.evidence.mapIndexed { index, evidence ->
            val binding = bindings[index]
            val boundSuperclass = evidence.withTypeArguments([Scala3TypeRef.TypeParam(binding.name)])
            val boundLabels = typeParamLabels + (binding.name to binding.bindLabel)
            val instance = anonymousInstance(boundSuperclass, binding.anonLabel, owner, boundLabels)
            cast(instance, evidence, owner, typeParamLabels)
        }
        val completion = def.suspendClause?.let { capturedArgument(completionLabel) }
        val call = capturedApply(ownApplied, listOfNotNull(completion) + instances)
        val match = twin.evidence.indices.reversed().fold(call) { body, index ->
            val captured = twin.evidence[index]
                .typeArguments
                .single()
                .simpleName
            boxedMatch(captured, body, bindings[index], typeParamLabels)
        }
        val typed = lengthFramedPicked(
            TastyFormat.TYPED(),
            concatPicked([match, pickleDefDefReturnType(def, owner, typeParamLabels)]),
        )
        return CurriedInlinePicked(clauses, typed)
    }

    /**
     * `inline def name[T](<params>): R = flatName[T](<params>)(using KTypeOf.kTypeOf[T])`, the call of the flat sibling
     * that takes the evidence. The given is named, not summoned, so the inlined call expands the macro behind it.
     */
    private fun pickleKTypeInline(
        def: Scala3DefDef,
        twin: Scala3KTypeInline,
        owner: Scala3ClassDef?,
        enclosingThisType: ByteArray,
        scopeId: Int,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
    ): CurriedInlinePicked {
        val receiver = def.receiverParam
        val labels = (listOfNotNull(receiver) + def.params).indices.map { "ktype$scopeId:$it" }
        val contextLabels = def.contextParams.indices.map { "ktype$scopeId:context$it" }
        val completionLabel = "ktype$scopeId:completion"
        val clauses =
            capturedInlineClauses(def, owner, typeParamLabels, typeParamsAfterReceiver, labels, contextLabels) +
                listOfNotNull(completionClause(def, owner, completionLabel, typeParamLabels))
        val select = plain(
            buffer {
                writeByte(TastyFormat.SELECT())
                writeNat(names.utf8(twin.flatName.toString()))
                writeByte(TastyFormat.THIS())
            } +
                enclosingThisType,
        )
        val receiverApplied = applyToFlatSibling(
            def,
            select,
            receiver?.let { capturedArgument(labels.first()) },
            typeParamLabels,
            typeParamsAfterReceiver,
            leading = contextLabels.map(::capturedArgument),
        )
        val receiverCount = if (receiver != null) 1 else 0
        val ownApplied = if (def.params.isNotEmpty() || def.hasParamClause) {
            capturedApply(receiverApplied, labels.drop(receiverCount).map(::capturedArgument))
        } else {
            receiverApplied
        }
        val completion = def.suspendClause?.let { capturedArgument(completionLabel) }
        val evidence = twin.evidenceTypeParams.map { kTypeOfGiven(typeParamLabels.getValue(it)) }
        val typed = lengthFramedPicked(
            TastyFormat.TYPED(),
            concatPicked(
                [
                    capturedApply(ownApplied, listOfNotNull(completion) + evidence),
                    pickleDefDefReturnType(def, owner, typeParamLabels),
                ],
            ),
        )
        return CurriedInlinePicked(clauses, typed)
    }

    /** `KTypeOf.kTypeOf[T]`, the given of the opaque `KTypeOf` of `kettle-runtime-reflect`. */
    private fun kTypeOfGiven(typeParamLabel: String): Picked {
        fun memberRef(tag: Int, nameRef: Int) = plain(
            buffer {
                writeByte(tag)
                writeNat(nameRef)
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(REFLECT_PACKAGE))
            },
        )

        val signedName = names.signedRef(
            names.utf8(K_TYPE_OF_GIVEN),
            names.qualified(Scala3TypeRef.KTYPE.dottedName),
            emptyList(),
            1,
        )
        val select = lengthFramedPicked(
            TastyFormat.SELECTin(),
            concatPicked(
                [
                    plain(buffer { writeNat(signedName) }),
                    memberRef(TastyFormat.TERMREF(), names.utf8(K_TYPE_OF)),
                    memberRef(TastyFormat.TYPEREF(), names.objectClass(names.utf8(K_TYPE_OF))),
                ],
            ),
        )
        return lengthFramedPicked(TastyFormat.TYPEAPPLY(), concatPicked([select, typeParamRef(typeParamLabel)]))
    }

    private fun capturedInlineClauses(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
        labels: List<String>,
        contextLabels: List<String>,
    ): List<Picked> {
        val receiver = def.receiverParam
        val all = listOfNotNull(receiver) + def.params
        val receiverCount = if (receiver != null) 1 else 0
        val contextClause = def.contextParams.indices.map { index ->
            capturedParam(def.contextParams[index], owner, typeParamLabels, contextLabels[index], given = true)
        }
        val contextSplit = if (contextClause.isNotEmpty() && all.isNotEmpty()) listOf(capturedSplit()) else emptyList()
        val receiverClause = receiver
            ?.let {
                val param = capturedParam(all[0], owner, typeParamLabels, labels[0], given = false)
                receiverParamClauses(param, capturedSplit(), typeParamsAfterReceiver)
            }.orEmpty()
        val ownClause = def.params.indices.map {
            capturedParam(all[receiverCount + it], owner, typeParamLabels, labels[receiverCount + it], given = false)
        }
        val emptyClause = if (def.params.isEmpty() && def.hasParamClause) {
            listOf(plain(buffer { writeByte(TastyFormat.EMPTYCLAUSE()) }))
        } else {
            emptyList()
        }
        return contextClause + contextSplit + receiverClause + ownClause + emptyClause
    }

    private fun capturedParam(
        param: Scala3Param,
        owner: Scala3ClassDef?,
        typeParamLabels: Map<NonEmptyString, String>,
        label: String,
        given: Boolean,
    ): Picked {
        val parts = [
            plain(buffer { writeNat(names.utf8(param.name.toString())) }),
            types.selfAwareTpt(param.type, owner, typeParamLabels),
        ]
        val inner = if (given) {
            concatPicked(parts + plain(buffer { writeByte(TastyFormat.GIVEN()) }))
        } else {
            concatPicked(
                parts,
            )
        }
        val framed = lengthFramedPicked(TastyFormat.PARAM(), inner)
        return framed.copy(labels = framed.labels + (label to 0))
    }

    private fun capturedSplit(): Picked = plain(buffer { writeByte(TastyFormat.SPLITCLAUSE()) })

    private fun capturedArgument(label: String) = Picked(
        buffer { writeByte(TastyFormat.TERMREFdirect()) } + addrPlaceholder(),
        patches = [Patch(1, label)],
    )

    private fun capturedApply(function: Picked, arguments: List<Picked>) =
        lengthFramedPicked(TastyFormat.APPLY(), concatPicked([function] + arguments))

    /** `instance.asInstanceOf[target]`. */
    private fun cast(
        instance: Picked,
        target: Scala3TypeRef,
        owner: Scala3ClassDef?,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val signedName = names.signedRef(names.utf8("asInstanceOf"), names.qualified(OBJECT_NAME), emptyList(), 1)
        val select = lengthFramedPicked(
            TastyFormat.SELECTin(),
            concatPicked(
                [
                    plain(buffer { writeNat(signedName) }),
                    instance,
                    plain(types.typeRef(Scala3TypeRef.ANY, owner = null)),
                ],
            ),
        )
        return lengthFramedPicked(
            TastyFormat.TYPEAPPLY(),
            concatPicked([select, types.selfAwareTpt(target, owner, typeParamLabels)]),
        )
    }

    /** `inline Boxed.of[typeParam] match case _: Boxed[x] => body`, where `x` is [binding]. */
    private fun boxedMatch(
        typeParam: NonEmptyString,
        body: Picked,
        binding: CapturedBinding,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val bindLabel = binding.bindLabel

        fun packageRef(): ByteArray = buffer {
            writeByte(TastyFormat.TERMREFpkg())
            writeNat(names.qualified(REFLECT_PACKAGE))
        }

        fun memberRef(tag: Int, nameRef: Int) = plain(
            buffer {
                writeByte(tag)
                writeNat(nameRef)
            } + packageRef(),
        )

        fun boxedClass() = memberRef(TastyFormat.TYPEREF(), names.utf8(BOXED))

        fun bounds() = lengthFramedPicked(
            TastyFormat.TYPEBOUNDS(),
            concatPicked(
                [
                    plain(types.typeRef(Scala3TypeRef.NOTHING, owner = null)),
                    plain(types.typeRef(Scala3TypeRef.ANY, owner = null)),
                ],
            ),
        )

        fun wildcard(type: Picked) = concatPicked(
            [
                plain(
                    buffer {
                        writeByte(TastyFormat.IDENT())
                        writeNat(names.utf8("_"))
                    },
                ),
                type,
            ],
        )

        val ofName = names.signedRef(names.utf8("of"), names.qualified(OBJECT_NAME), emptyList(), 1)
        val of = lengthFramedPicked(
            TastyFormat.SELECTin(),
            concatPicked(
                [
                    plain(buffer { writeNat(ofName) }),
                    memberRef(TastyFormat.TERMREF(), names.utf8(BOXED)),
                    memberRef(TastyFormat.TYPEREF(), names.objectClass(names.utf8(BOXED))),
                ],
            ),
        )
        val scrutinee = lengthFramedPicked(
            TastyFormat.TYPEAPPLY(),
            concatPicked([of, typeParamRef(typeParamLabels.getValue(typeParam))]),
        )

        val binder = lengthFramedPicked(
            TastyFormat.BIND(),
            concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(binding.name.toString())) }),
                    bounds(),
                    wildcard(bounds()),
                ],
            ),
        ).let { it.copy(labels = it.labels + (bindLabel to 0)) }
        val patternType = lengthFramedPicked(
            TastyFormat.APPLIEDtype(),
            concatPicked([boxedClass(), typeParamRef(bindLabel)]),
        )
        val patternTree = lengthFramedPicked(
            TastyFormat.APPLIEDtpt(),
            concatPicked(
                [
                    concatPicked(
                        [
                            plain(
                                buffer {
                                    writeByte(TastyFormat.IDENTtpt())
                                    writeNat(names.utf8(BOXED))
                                },
                            ),
                            boxedClass(),
                        ],
                    ),
                    binder,
                ],
            ),
        )
        val pattern = lengthFramedPicked(TastyFormat.TYPED(), concatPicked([wildcard(patternType), patternTree]))
        val case = lengthFramedPicked(TastyFormat.CASEDEF(), concatPicked([pattern, body]))
        return lengthFramedPicked(
            TastyFormat.MATCH(),
            concatPicked([plain(buffer { writeByte(TastyFormat.INLINE()) }), scrutinee, case]),
        )
    }

    private fun anonymousInstance(
        superclass: Scala3TypeRef,
        anonLabel: String,
        owner: Scala3ClassDef?,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val raw = superclass.withTypeArguments(emptyList())

        fun anonRef() = Picked(
            buffer { writeByte(TastyFormat.TYPEREFdirect()) } + addrPlaceholder(),
            patches = [Patch(1, anonLabel)],
        )

        fun constructorOf(
            instance: Picked,
            signedName: Int,
            ownerType: Picked
        ) = lengthFramedPicked(
            TastyFormat.SELECTin(),
            concatPicked(
                [
                    plain(buffer { writeNat(signedName) }),
                    concatPicked([plain(buffer { writeByte(TastyFormat.NEW()) }), instance]),
                    ownerType,
                ],
            ),
        )
        val anonName = names.utf8(ANONYMOUS_CLASS)
        val anonTpt = concatPicked(
            [
                plain(
                    buffer {
                        writeByte(TastyFormat.IDENTtpt())
                        writeNat(anonName)
                    },
                ), anonRef(),
            ],
        )
        val anonConstructor = concatPicked(
            [
                plain(
                    buffer {
                        writeByte(TastyFormat.SELECT())
                        writeNat(names.utf8(CONSTRUCTOR_NAME.toString()))
                        writeByte(TastyFormat.NEW())
                    },
                ),
                anonTpt,
            ],
        )
        val instantiation = lengthFramedPicked(TastyFormat.APPLY(), anonConstructor)
        val typed = lengthFramedPicked(
            TastyFormat.TYPED(),
            concatPicked([instantiation, types.selfAwareTpt(superclass, owner, typeParamLabels)]),
        )

        val superConstructor = names.signedRef(
            names.utf8(CONSTRUCTOR_NAME.toString()),
            names.qualified(raw.dottedName),
            emptyList(),
            superclass.typeArguments.size,
        )
        val parent = lengthFramedPicked(
            TastyFormat.APPLY(),
            lengthFramedPicked(
                TastyFormat.TYPEAPPLY(),
                concatPicked(
                    [
                        constructorOf(
                            types.selfAwareTpt(superclass, owner, typeParamLabels),
                            superConstructor,
                            plain(types.typeRef(raw, owner)),
                        ),
                    ] + superclass.typeArguments.map { typeParamRef(typeParamLabels.getValue(it.simpleName)) },
                ),
            ),
        )
        val labelled = anonymousTypeDef(anonName, parent).let { it.copy(labels = it.labels + (anonLabel to 0)) }
        return lengthFramedPicked(TastyFormat.BLOCK(), concatPicked([typed, labelled]))
    }

    /** `final synthetic class $anon extends <parent> { def <init>(): Unit }`. */
    private fun anonymousTypeDef(anonName: Int, parent: Picked): Picked {
        val constructor = lengthFramedPicked(
            TastyFormat.DEFDEF(),
            plain(
                buffer {
                    writeNat(names.utf8(CONSTRUCTOR_NAME.toString()))
                    writeByte(TastyFormat.EMPTYCLAUSE())
                } + types.typeRef(Scala3TypeRef.UNIT, owner = null),
            ),
        )
        return lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked(
                [
                    plain(buffer { writeNat(anonName) }),
                    lengthFramedPicked(TastyFormat.TEMPLATE(), concatPicked([parent, constructor])),
                    plain(
                        buffer {
                            writeByte(TastyFormat.FINAL())
                            writeByte(TastyFormat.SYNTHETIC())
                        },
                    ),
                ],
            ),
        )
    }

    private fun typeParamRef(label: String): Picked = Picked(
        buffer { writeByte(TastyFormat.TYPEREFdirect()) } + addrPlaceholder(),
        patches = [Patch(1, label)],
    )

    /**
     * The dotted name of the class [ref] erases to in a signed name: a type parameter erases to its erasure bound
     * (`Object` when unbounded), an `AnyVal` class to its underlying type (`Object` when nullable), anything else to its own class.
     */
    private fun Scala3DefDef.erasedName(ref: Scala3TypeRef): NonEmptyString {
        if (ref is Scala3TypeRef.TopLevel) {
            if (ref.isNullableAnyVal) return Scala3TypeRef.OBJECT.dottedName
            ref.valueErasure?.let { return it.dottedName }
        }
        val typeParam =
            typeParams.firstOrNull { ref.isTypeParamRef && it.name == ref.simpleName } ?: return ref.dottedName
        val bound = typeParam.scalaErasure ?: typeParam.upperBound
        return if (bound == Scala3TypeRef.ANY) Scala3TypeRef.OBJECT.dottedName else erasedName(bound)
    }

    /**
     * `def f(self: R)[T](p: P)`: the own type parameters sit right after the receiver clause, so that
     * `recv.f[T](p)` applies them (an extension's leading type clause takes them only as `f[T](recv)`).
     */
    private fun clausesWithTypeClauseAfterReceiver(
        typeParams: List<Picked>,
        clauses: List<Picked>,
        receiverEnd: Int,
    ): List<Picked> = clauses.take(receiverEnd) + typeParams + clauses.drop(receiverEnd)

    private fun typeAndParamClauses(
        def: Scala3DefDef,
        typeParams: List<Picked>,
        clauses: List<Picked>,
        receiverEnd: Int,
        typeParamsAfterReceiver: Boolean,
        reifiedAfterReceiver: Boolean,
    ): List<Picked> = when {
        typeParamsAfterReceiver -> clausesWithTypeClauseAfterReceiver(typeParams, clauses, receiverEnd)
        reifiedAfterReceiver -> clausesWithReifiedAfterReceiver(def, typeParams, clauses, receiverEnd)
        else -> typeParams + clauses
    }

    /**
     * `def f[T](self: T)[R](p: P)`: the receiver's own type parameters lead, the reified ones sit right after the
     * receiver clause, so `recv.f[R](p)` names the reified one.
     */
    private fun clausesWithReifiedAfterReceiver(
        def: Scala3DefDef,
        typeParams: List<Picked>,
        clauses: List<Picked>,
        receiverEnd: Int,
    ): List<Picked> {
        val [reified, leading] = def.typeParams.zip(typeParams).partition { [param, _] ->
            param.name in def.reifiedClassParams
        }
        return leading.map { it.second } +
            clausesWithTypeClauseAfterReceiver(reified.map { it.second }, clauses, receiverEnd)
    }

    /** A forwarder's receiver clause. No split follows it when the type clause does. */
    private fun receiverParamClauses(
        receiver: Picked,
        split: Picked,
        typeParamsAfterReceiver: Boolean,
    ): List<Picked> = if (typeParamsAfterReceiver) listOf(receiver) else listOf(receiver, split)

    /**
     * [select] applied to its type parameters, as scalac pickles an inferred call, and to [receiver], in the
     * flat method's own clause order.
     */
    private fun applyToFlatSibling(
        def: Scala3DefDef,
        select: Picked,
        receiver: Picked?,
        typeParamLabels: Map<NonEmptyString, String>,
        typeParamsAfterReceiver: Boolean,
        leading: List<Picked> = emptyList(),
    ): Picked {
        fun applyLeading(callee: Picked) =
            if (leading.isEmpty()) callee else lengthFramedPicked(TastyFormat.APPLY(), concatPicked([callee] + leading))

        fun applyReceiver(callee: Picked) =
            receiver?.let { lengthFramedPicked(TastyFormat.APPLY(), concatPicked([callee, it])) } ?: callee

        fun applyTypes(callee: Picked) = if (def.typeParams.isEmpty()) {
            callee
        } else {
            val typeArguments = def.typeParams.map { typeParamRef(typeParamLabels.getValue(it.name)) }
            lengthFramedPicked(TastyFormat.TYPEAPPLY(), concatPicked([callee] + typeArguments))
        }

        return if (typeParamsAfterReceiver) {
            applyTypes(applyReceiver(select))
        } else {
            applyReceiver(applyLeading(applyTypes(select)))
        }
    }

    private fun pickleMethodTypeParams(
        typeParams: List<Scala3TypeParam>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): List<Picked> = typeParams.map { param ->
        val picked = types.selfAwareConstructorLevelTypeParam(param, owner, methodTypeParamLabels)
        picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
    }

    /**
     * orTypePicked is modeled 1:1 on the already-shipped andTypePicked (both operands through
     * selfAwareTypeRef with semantic = true, mirroring upperBoundTree's own semantic=true convention for a
     * semantic, non-tree-position type) -- see [defDef]'s own call site for why this must stay evaluated
     * inline there rather than hoisted into an earlier `val`.
     */
    private fun pickleDefDefReturnType(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = if (def.suspendClause != null) {
        types.orTypePicked(def.returnType, Scala3TypeRef.COROUTINE_SUSPENDED, owner, methodTypeParamLabels)
    } else if (def.nullableReturn) {
        types.orTypePicked(def.returnType, Scala3TypeRef.NULL, owner, methodTypeParamLabels)
    } else {
        types.selfAwareTpt(def.returnType, owner, methodTypeParamLabels)
    }

    /**
     * The identical placeholder-rhs mechanism [defDef] carries, applied to a
     * `VALDEF` — see that function's own KDoc for the full `normalizeFlags`/`rhsIsEmpty` rationale, quoted
     * there in full, and for the reasoning behind each of the five deliberately-untouched sibling writers.
     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
     * between `tpt` and the `MUTABLE` byte, exactly when `!value.isAbstract`; a genuinely-abstract property's
     * rhs stays empty. The explicit `ABSTRACT` flag is written for a
     * genuinely-abstract property BEFORE the `MUTABLE` byte — belt-and-braces, not load-bearing; dotc's
     * own rhs-absence inference already handles the semantic on its own.
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS path — a
     * `data class` constructor accessor routes through [caseAccessor]'s `PARAM` tag instead, structurally
     * exempt (see [Scala3ValDef.isAbstract]'s own KDoc).
     *
     * [Scala3ValDef.targetName] is written verbatim; this writer never decides it. For an ABSTRACT property
     * whose real JVM getter differs from its Kotlin name, dotc makes every Scala override repeat an
     * inherited `@targetName` (E164), so the mapper leaves a fresh abstract property of a top-level class
     * unaliased and [halotukozak.kettle.emitter.classfile.RuntimeBackingSpec]'s root-direct [halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridgeRoot] spec instead
     * turns the real, abstract getter (`getKindLike()`) into a concrete forwarder to the Kotlin-named member,
     * so a Scala subclass overrides the plain name with no annotation. Interface-owned abstract properties
     * (`Continuation.context`) and abstract overrides still carry the alias.
     */
    internal fun valDef(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray = lengthFramed(
        if (value.isMethodForExhaustivity(owner)) TastyFormat.DEFDEF() else TastyFormat.VALDEF(),
        buffer { writeNat(names.utf8(value.name.toString())) } + valueType(value, owner) + buffer {
            if (!value.isAbstract) writeByte(TastyFormat.UNITconst())
        } + buffer {
            if (value.isAbstract) writeByte(TastyFormat.ABSTRACT())
            if (value.isProtected) writeByte(TastyFormat.PROTECTED())
            if (value.isFinal) writeByte(TastyFormat.FINAL())
            if (value.isMutable) writeByte(TastyFormat.MUTABLE())
            if (value.role == Scala3ValRole.OBJECT_INSTANCE) writeByte(TastyFormat.CASE())
        } + (value.targetName?.let { targetNameAnnotation(it.toString()) } ?: ByteArray(0)),
    )

    /**
     * scalac takes a class with a `val` of type Nothing for uninhabited and leaves it out of exhaustivity checks.
     * An inherited `val x: A` counts too, for a child that fixes `A` to Nothing. Such a property is a
     * parameterless method: the child's own one of type Nothing, and the abstract one of a type parameter in a
     * sealed class.
     */
    private fun Scala3ValDef.isMethodForExhaustivity(owner: Scala3ClassDef?): Boolean = !isMutable &&
        (type == Scala3TypeRef.NOTHING || (isAbstract && type.isTypeParamRef && owner?.isSealed == true))

    private fun valueType(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray {
        val type = value.type
        return if (value.role == Scala3ValRole.NAMESPACE_HANDLE && type is Scala3TypeRef.ModuleSingleton) {
            buffer {
                writeByte(TastyFormat.TYPEREF())
                writeNat(names.objectClass(names.utf8(type.objectRef.simpleName.toString())))
            } + types.qualifier(type.objectRef)
        } else {
            types.tpt(type, owner)
        }
    }

    /**
     * The synthetic setter `DEFDEF` a `MUTABLE` (Kotlin `var`) class-body [Scala3ValDef] needs alongside its
     * own [valDef] — a class-body property ONLY; a
     * primary-constructor `var` is [Scala3ClassDef.caseAccessors]' own distinct PARAM/CASEaccessor shape,
     * unaffected. Real scalac pickles a
     * class-body `var x: T` as `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and `FIELDaccessor`,
     * immediately following the VALDEF itself (proof: tastyDumpFixtures/scala-class-body-mutable-var-setter).
     * Body-less, the same convention every other ordinary
     * DEFDEF here already follows — [halotukozak.kettle.emitter.classfile.PlainAccessorRuntimeBacking]'s own setter
     * counterpart dispatches to kotlinc's REAL compiled `setX(...)` method (or a direct field write) at
     * runtime; this DEFDEF exists purely so a Scala 3 caller's own typechecking sees a real settable member
     * (`b.x = 5` desugars to a call on exactly this method).
     */
    internal fun mutableSetterDefDef(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray {
        val nameRef = names.utf8("${value.name}_=")
        val paramNameRef = names.utf8("${value.name}\$1")
        val param = lengthFramed(
            TastyFormat.PARAM(),
            buffer { writeNat(paramNameRef) } + types.typeRef(value.type, owner),
        )
        val content = buffer { writeNat(nameRef) } + param + types.typeRef(Scala3TypeRef.UNIT, owner = null) +
            // No placeholder rhs for a deferred `var`: a setter with a body is concrete, and scalac then refuses any
            // subclass implementing the property (see [pickleDefDefRhsPlaceholder]).
            buffer { if (!value.isDeferredVar) writeByte(TastyFormat.UNITconst()) } + buffer {
                if (value.isProtected) writeByte(TastyFormat.PROTECTED())
                if (value.isFinal) writeByte(TastyFormat.FINAL())
                writeByte(TastyFormat.MUTABLE())
                writeByte(TastyFormat.FIELDaccessor())
            }
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    // ---- objects and modules --------------------------------------------------------------------
}

private const val ANONYMOUS_CLASS: String = "\$anon"
private const val BOXED: String = "Boxed"
private const val K_TYPE_OF: String = "KTypeOf"
private const val K_TYPE_OF_GIVEN: String = "kTypeOf"

/** The type a `Boxed` match binds for one reified parameter, the label of its binder and of the anonymous class. */
private class CapturedBinding(
    val name: NonEmptyString,
    val bindLabel: String,
    val anonLabel: String
)

private fun boundTypeName(index: Int): NonEmptyString = NES("captured\$x$index")

private val OBJECT_NAME: NonEmptyString = Scala3TypeRef.OBJECT.dottedName
private val REFLECT_PACKAGE: NonEmptyString = NES("halotukozak.kettle.runtime.reflect")
private const val SUSPEND_MODULE: String = "suspend\$package"
private val RUNTIME_PACKAGE: NonEmptyString = NES("halotukozak.kettle.runtime")
private const val CURRIED_COMPILE_TIME_ONLY_MESSAGE: String = "inline only: the call is expanded where it is written"

/** Index just past the receiver clause in [Scala3MemberPickler]'s clause list (context, its split, receiver). */
private const val RECEIVER_CLAUSE_END = 3

/**
 * The names whose overloads all keep their type clause first. Scala resolves an overload on the receiver clause
 * alone, so `recv.f[T]` cannot choose between a generic `f` whose type clause follows the receiver and one that
 * has none there. The flat method of a captured-type twin is called by that twin, so it keeps the twin's layout.
 */
internal fun namesWithLeadingTypeClause(overloads: List<Scala3DefDef>): Set<NonEmptyString> {
    val mixed = overloads.groupBy { it.name }.filterValues { group ->
        !group.all { it.typeParamsCanFollowReceiver() } && !group.all { it.reifiedParamsCanFollowReceiver() }
    }
    val leading = mixed.keys
    val flatSiblings = overloads.mapNotNull { def ->
        (def.synthesis as? Scala3CapturedSuperclassInline)?.flatName?.takeIf { def.name in leading }
            ?: (def.synthesis as? Scala3KTypeInline)?.flatName?.takeIf { def.name in leading }
    }
    return leading + flatSiblings
}

/**
 * True when nothing before this extension's own parameters mentions its type parameters, so they can follow the
 * receiver: `recv.f[T](p)`, as Scala's `extension (recv: R) def f[T]`.
 */
private fun Scala3DefDef.typeParamsCanFollowReceiver(): Boolean {
    val receiver = receiverParam ?: return false
    if (typeParams.isEmpty() || (!usingLast && contextParams.isNotEmpty())) return false
    val names = typeParams.mapTo(mutableSetOf()) { it.name }
    return !receiver.type.mentionsTypeParam(names)
}

/**
 * True for a plain reified extension whose receiver is a bare non-reified type parameter (`T.f`):
 * the receiver's type parameters lead, the reified ones follow the receiver, as Scala's
 * `extension [T](recv: T) def f[R: ClassTag](p)`, so `recv.f[R](p)` names the reified one and `T` is inferred.
 */
private fun Scala3DefDef.reifiedParamsCanFollowReceiver(): Boolean {
    val receiver = receiverParam ?: return false
    if (synthesis != null || reifiedClassParams.isEmpty() || (!usingLast && contextParams.isNotEmpty())) return false
    if (typeParamsCanFollowReceiver() || !receiver.type.isTypeParamRef) return false
    val reified = reifiedClassParams.toSet()
    val leading = typeParams.filter { it.name !in reified }
    return leading.isNotEmpty() && !receiver.type.mentionsTypeParam(reified) &&
        leading.none { param -> param.bounds.any { it.mentionsTypeParam(reified) } }
}

private val Scala3TypeParam.bounds: List<Scala3TypeRef>
    get() = listOf(lowerBound, upperBound) + additionalUpperBounds

private fun Scala3TypeRef.mentionsTypeParam(names: Set<NonEmptyString>): Boolean = when (this) {
    is Scala3TypeRef.BoundedWildcard -> upperBound.mentionsTypeParam(names) || lowerBound.mentionsTypeParam(names)
    else -> (isTypeParamRef && simpleName in names) || typeArguments.any { it.mentionsTypeParam(names) }
}

/**
 * An abstract `var` a Scala subclass implements under its own name, so both accessors stay without a body. An aliased
 * one keeps a concrete setter and so stays refused: scalac gives an aliased `var` of a subclass a setter that does
 * nothing.
 */
internal val Scala3ValDef.isDeferredVar: Boolean get() = isMutable && isAbstract && targetName == null
