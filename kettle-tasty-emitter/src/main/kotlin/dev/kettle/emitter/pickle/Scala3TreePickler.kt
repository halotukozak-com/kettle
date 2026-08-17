package dev.kettle.emitter.pickle

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat

/**
 * Pickles a [Scala3SourceUnit] into the bytes of a TASTY `ASTs` section.
 *
 * Supersedes Phase 2's [ClassPickler], which is frozen: it hard-rejects multiple parents, trait parents
 * and generic parents, and has no field for type parameters or members (03-RESEARCH.md Pattern 4). That
 * class and its golden-byte tests stay untouched.
 *
 * Every node shape here was measured against real scalac 3.3.8 AND 3.8.4 output during Phase 3 planning
 * and found identical; see 03-03-PLAN.md `<ground_truth>` for the byte-level reference. Where dotc uses
 * an address back-reference (`SHAREDtype`, `SHAREDterm`, `TYPEREFdirect`, `TYPEREFsymbol`), this pickler
 * writes the referenced node out again by name — measured accepted by both compilers and by
 * tasty-query 1.8.0, which keeps the pickler free of all address bookkeeping.
 *
 * Objects, companion pairs and the `$package` facade (03-05) are supported the same way: the object
 * encoding is DERIVED, not byte-measured (there is no golden byte array for it — see 03-05-PLAN.md
 * `<proposed_encoding>`), and its proof is `ObjectShapeAcceptanceTest`'s real-scalac round trip rather
 * than a golden byte comparison.
 *
 * Phase 3 emits signatures only. Method bodies and value initialisers are Phase 7 (BODY-01); a body-less
 * `DEFDEF`/`VALDEF` was measured to be accepted.
 */
class Scala3TreePickler(
    private val names: NameTableWriter,
) {
    /**
     * Pickles [unit] into a complete `PACKAGE` node.
     *
     * Child order is measured (03-01 Shape 5, `class Pair; object Pair`): the package ref, then the class
     * `TYPEDEF` if there is one, then the object's `VALDEF` + module-class `TYPEDEF` pair. A class and its
     * companion share ONE `.tasty` and carry no explicit link node — companionship in TASTY is
     * same-package + same-base-name + same-file.
     */
    fun pickle(unit: Scala3SourceUnit): ByteArray {
        val packageRef = names.qualified(unit.packageName)
        val prefix =
            buffer {
                it.writeByte(TastyFormat.TERMREFpkg())
                it.writeNat(packageRef)
            }
        // Evaluated top to bottom on purpose: the class half's name-table indices are pinned by 03-03's
        // 86-byte GOLDEN_BOX_ASTS, so the class must be visited before the object.
        val classPart = unit.classDef?.let { pickleClass(it) } ?: ByteArray(0)
        val objectPart = unit.objectDef?.let { pickleObject(it) } ?: ByteArray(0)
        return lengthFramed(TastyFormat.PACKAGE(), prefix + classPart + objectPart)
    }

    // ---- declarations -------------------------------------------------------------------------

    private fun pickleClass(cls: Scala3ClassDef): ByteArray {
        val nameRef = names.utf8(cls.simpleName)
        val typeParams = cls.typeParams.map { classLevelTypeParam(it, cls) }
        val parents = pickleParents(cls)
        val constructor = primaryConstructor(cls)
        val members = cls.methods.map { defDef(it, cls) } + cls.values.map { valDef(it, cls) }

        val template =
            lengthFramed(
                TastyFormat.TEMPLATE(),
                concat(typeParams) + parents + constructor + concat(members),
            )
        val flags = buffer { if (cls.isTrait) it.writeByte(TastyFormat.TRAIT()) }
        return lengthFramed(TastyFormat.TYPEDEF(), buffer { it.writeNat(nameRef) } + template + flags)
    }

    /**
     * Measured parent encoding (03-01 Shapes 1 and 2):
     *  - a trait writes each parent as a BARE type
     *  - a class writes its class parent as an `APPLY` constructor call, then each mixin as an `IDENTtpt`
     */
    private fun pickleParents(cls: Scala3ClassDef): ByteArray {
        if (cls.isTrait) return concat(cls.traitParents.map { typeRef(it, cls) })
        val classParent = requireNotNull(cls.classParent) { "${cls.fullName} is a class with no class parent" }
        return classParentApply(classParent) + concat(cls.traitParents.map { identTpt(it, cls) })
    }

    /**
     * `APPLY(SELECTin(nat(ctorRef), NEW, <type>, <type>))` — a parent constructor call.
     *
     * The owner type is written a SECOND time in place of dotc's `SHAREDtype` address back-reference
     * (03-03 `<ground_truth>`, measured accepted by scalac 3.3.8/3.8.4 and tasty-query 1.8.0).
     *
     * [ctorRef] MUST already be interned by the caller before [typeTree] is built: 03-03's golden byte
     * sequence interns the parent's SIGNED `<init>` name (and, inside it, the parent's dotted parts) ahead
     * of the bare `TYPEREF`/`TERMREFpkg` pair. Reordering silently shifts every later name-table index
     * with no compile-time signal.
     */
    private fun constructorApply(
        ctorRef: Int,
        typeTree: ByteArray,
    ): ByteArray {
        val selectIn =
            buffer {
                it.writeNat(ctorRef)
                it.writeByte(TastyFormat.NEW())
            } + typeTree + typeTree
        return lengthFramed(TastyFormat.APPLY(), lengthFramed(TastyFormat.SELECTin(), selectIn))
    }

    /** The class-half parent constructor call. Unchanged intern order: ctor name first, then the type. */
    private fun classParentApply(parent: Scala3TypeRef): ByteArray {
        requireNoTypeArguments(parent)
        val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(parent.dottedName))
        return constructorApply(ctorRef, typeRef(parent, owner = null))
    }

    private fun primaryConstructor(cls: Scala3ClassDef): ByteArray {
        val content =
            buffer { it.writeNat(names.utf8(CONSTRUCTOR_NAME)) } +
                concat(cls.typeParams.map { constructorLevelTypeParam(it) }) +
                buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) } +
                typeRef(Scala3TypeRef.UNIT, owner = null) +
                buffer { it.writeByte(TastyFormat.STABLE()) }
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    private fun defDef(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        val clause =
            when {
                def.params.isNotEmpty() -> {
                    concat(
                        def.params.map { param ->
                            lengthFramed(
                                TastyFormat.PARAM(),
                                buffer { it.writeNat(names.utf8(param.name)) } + tpt(param.type, owner),
                            )
                        },
                    )
                }

                def.hasParamClause -> {
                    buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) }
                }

                else -> {
                    ByteArray(0)
                }
            }
        val content =
            buffer { it.writeNat(names.utf8(def.name)) } +
                concat(def.typeParams.map { constructorLevelTypeParam(it) }) +
                clause +
                tpt(def.returnType, owner)
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    private fun valDef(
        value: Scala3ValDef,
        owner: Scala3ClassDef?,
    ): ByteArray =
        lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(names.utf8(value.name)) } + tpt(value.type, owner),
        )

    // ---- objects and modules --------------------------------------------------------------------

    /**
     * The measured `VALDEF <name> ... OBJECT` + `TYPEDEF OBJECTCLASS(<name>) TEMPLATE(...) OBJECT` pair
     * (03-01 Shapes 4, 5 and 6).
     *
     * DERIVED, not byte-measured: dotc writes `TYPEREFsymbol`/`SHAREDterm`/`SHAREDtype` address
     * back-references throughout this shape. Each is replaced here by writing the referenced node out
     * again by name, the same substitution 03-03 proved accepted by real scalac for the class half. The
     * proof for this shape is `ObjectShapeAcceptanceTest`, not a golden byte array — see 03-05-PLAN.md
     * `<proposed_encoding>`.
     *
     * `writeReplace` (serialization support) and the `@SourceFile` annotation are deliberately omitted;
     * 03-01 measured both as unnecessary for a consumer to typecheck against.
     */
    private fun pickleObject(obj: Scala3ObjectDef): ByteArray = moduleValue(obj) + moduleClass(obj)

    private fun moduleValue(obj: Scala3ObjectDef): ByteArray {
        val valueNameRef = names.utf8(obj.simpleName) // interned first, like every other declaration
        val moduleClassNameRef = moduleClassNameRef(obj)
        val moduleType = moduleClassTypeRef(obj)
        val tpt =
            buffer {
                it.writeByte(TastyFormat.IDENTtpt())
                it.writeNat(moduleClassNameRef)
            } + moduleType
        val ctorRef =
            names.signedRef(
                names.utf8(CONSTRUCTOR_NAME),
                names.objectClass(names.qualified(obj.fullName)),
            )
        val initializer = constructorApply(ctorRef, moduleType)
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(valueNameRef) } + tpt + initializer + moduleFlags(obj),
        )
    }

    private fun moduleClass(obj: Scala3ObjectDef): ByteArray {
        val nameRef = moduleClassNameRef(obj)
        val parents =
            classParentApply(obj.classParent) +
                concat(obj.traitParents.map { identTpt(it, owner = null) })
        val selfDef =
            buffer {
                it.writeByte(TastyFormat.SELFDEF())
                it.writeNat(names.utf8(SELF_NAME))
                it.writeByte(TastyFormat.SINGLETONtpt())
            } + moduleValueTermRef(obj)
        val constructor = moduleConstructor()
        val members =
            obj.methods.map { defDef(it, owner = null) } +
                obj.values.map { valDef(it, owner = null) }
        val template =
            lengthFramed(
                TastyFormat.TEMPLATE(),
                parents + selfDef + constructor + concat(members),
            )
        return lengthFramed(
            TastyFormat.TYPEDEF(),
            buffer { it.writeNat(nameRef) } + template + moduleFlags(obj),
        )
    }

    /** `OBJECT`, then `SYNTHETIC` for the `<File>$package` facade. Measured order (03-01 Shape 6). */
    private fun moduleFlags(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.OBJECT())
            if (obj.isSynthetic) it.writeByte(TastyFormat.SYNTHETIC())
        }

    /** A module class has no type parameters and no value parameters. */
    private fun moduleConstructor(): ByteArray =
        lengthFramed(
            TastyFormat.DEFDEF(),
            buffer { it.writeNat(names.utf8(CONSTRUCTOR_NAME)) } +
                buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) } +
                typeRef(Scala3TypeRef.UNIT, owner = null) +
                buffer { it.writeByte(TastyFormat.STABLE()) },
        )

    /** `Solo$` — an OBJECTCLASS name-table entry over the base name. */
    private fun moduleClassNameRef(obj: Scala3ObjectDef): Int = names.objectClass(names.utf8(obj.simpleName))

    /** By-name replacement for dotc's `TYPEREFsymbol` reference to the module class. */
    private fun moduleClassTypeRef(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(moduleClassNameRef(obj))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(obj.packageName))
        }

    /** By-name replacement for dotc's `TERMREFsymbol` reference to the module VALUE. */
    private fun moduleValueTermRef(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TERMREF())
            it.writeNat(names.utf8(obj.simpleName))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(obj.packageName))
        }

    // ---- type parameters ----------------------------------------------------------------------

    /**
     * `TYPEPARAM name TYPEBOUNDS(lo, hi) PRIVATE LOCAL [COVARIANT|CONTRAVARIANT]`.
     *
     * **Intern order matters here.** The name must be interned BEFORE the bounds — the golden name-table
     * indices (03-03-PLAN.md `<ground_truth>`) intern the type parameter's own name first, then its lower
     * and upper bounds. Computing `bounds` as a `val` before the name buffer would intern the bounds
     * first and shift every later index; the name ref is captured into its own `val` up front so it is
     * guaranteed to intern first regardless of how the rest of this function is edited later.
     */
    private fun classLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
    ): ByteArray {
        val nameRef = names.utf8(param.name)
        val bounds =
            lengthFramed(
                TastyFormat.TYPEBOUNDS(),
                typeRef(param.lowerBound, owner) + typeRef(param.upperBound, owner),
            )
        val flags =
            buffer {
                it.writeByte(TastyFormat.PRIVATE())
                it.writeByte(TastyFormat.LOCAL())
                when (param.variance) {
                    Scala3Variance.COVARIANT -> it.writeByte(TastyFormat.COVARIANT())
                    Scala3Variance.CONTRAVARIANT -> it.writeByte(TastyFormat.CONTRAVARIANT())
                    Scala3Variance.INVARIANT -> Unit // invariance is the ABSENCE of a flag
                }
            }
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { it.writeNat(nameRef) } + bounds + flags,
        )
    }

    /**
     * `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` — no flags, no variance. Used by constructors and methods.
     *
     * Same intern-order requirement as [classLevelTypeParam]: name before bounds.
     */
    private fun constructorLevelTypeParam(param: Scala3TypeParam): ByteArray {
        val nameRef = names.utf8(param.name)
        val bounds =
            lengthFramed(
                TastyFormat.TYPEBOUNDStpt(),
                typeRef(param.lowerBound, owner = null) + typeRef(param.upperBound, owner = null),
            )
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { it.writeNat(nameRef) } + bounds,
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
    private fun tpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray = if (ref.isTypeParamRef) identTpt(ref, owner) else typeRef(ref, owner)

    private fun identTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray =
        buffer {
            it.writeByte(TastyFormat.IDENTtpt())
            it.writeNat(names.utf8(ref.simpleName))
        } + typeRef(ref, owner)

    private fun typeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        requireNoTypeArguments(ref)
        if (!ref.isTypeParamRef) {
            return buffer {
                it.writeByte(TastyFormat.TYPEREF())
                it.writeNat(names.utf8(ref.simpleName))
                it.writeByte(TastyFormat.TERMREFpkg())
                it.writeNat(names.qualified(ref.packageName))
            }
        }
        val enclosing =
            requireNotNull(owner) {
                "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
            }
        return buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(ref.simpleName))
            it.writeByte(TastyFormat.THIS())
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(enclosing.simpleName))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(enclosing.packageName))
        }
    }

    private fun requireNoTypeArguments(ref: Scala3TypeRef) {
        require(ref.typeArguments.isEmpty()) {
            "applied generic type '$ref' is not supported in Phase 3; only unapplied references were " +
                "measured. Extend Scala3TreePickler with APPLIEDtype once a ground-truth measurement exists."
        }
    }

    // ---- buffer plumbing (same idiom as Phase 2's ClassPickler) --------------------------------

    private fun concat(parts: List<ByteArray>): ByteArray {
        if (parts.isEmpty()) return ByteArray(0)
        val out = ByteArray(parts.sumOf { it.size })
        var offset = 0
        parts.forEach {
            it.copyInto(out, offset)
            offset += it.size
        }
        return out
    }

    private fun lengthFramed(
        tag: Int,
        content: ByteArray,
    ): ByteArray =
        buffer {
            it.writeByte(tag)
            it.writeNat(content.size)
            it.writeBytes(content, content.size)
        }

    private inline fun buffer(write: (TastyBuffer) -> Unit): ByteArray {
        val buf = TastyBuffer(64)
        write(buf)
        return buf.bytes().copyOf(buf.length())
    }

    private companion object {
        const val CONSTRUCTOR_NAME = "<init>"
        const val SELF_NAME = "_"
    }
}
