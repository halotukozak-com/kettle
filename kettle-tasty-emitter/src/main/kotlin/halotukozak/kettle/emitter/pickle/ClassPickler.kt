package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.model.MinimalClassDef
import halotukozak.kettle.emitter.stdlib.ResolvedStdlibRef
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME

/**
 * Turns a [MinimalClassDef] into the bytes of a TASTY `ASTs` section.
 *
 * Shape (measured against real scalac 3.3.8 output during planning):
 *
 *   PACKAGE
 *     TERMREFpkg <package name>
 *     TYPEDEF <class simple name>
 *       TEMPLATE
 *         APPLY                      -- the primary parent, as a constructor call
 *           SELECTin
 *             SIGNED("<init>", result = parent fully-qualified name)
 *             NEW TYPEREF(parent simple) -> TERMREFpkg(parent package)
 *             TYPEREF(parent simple) -> TERMREFpkg(parent package)   -- the owner type
 *         DEFDEF "<init>"            -- the primary constructor
 *           EMPTYCLAUSE
 *           TYPEREF "Unit" -> TERMREFpkg "scala"
 *           STABLE
 *
 * dotc writes the owner type as a `SHAREDtype` back-reference to the address of the `NEW`'s `TYPEREF`.
 * Writing the `TYPEREF` out a second time is accepted by both scalac 3.3.8/3.8.4 and tasty-query 1.8.0
 * (verified during planning), which keeps this pickler free of address bookkeeping.
 *
 * Positions and Comments sections are deliberately not produced: ground-truth tests proved an ASTs-only
 * file is accepted.
 */
internal class ClassPickler(private val names: NameTableWriter) {
    /**
     * Pickles [classDef] with its already-resolved [parents].
     *
     * [parents] must come from `StdlibSymbols.resolve` — this class contains no dotted-name literals for
     * stdlib types on purpose. The only literals here are `"<init>"`, `"Unit"` and `"scala"`,
     * which name the constructor and its return type, not an external reference being linked against.
     */
    internal fun pickle(classDef: MinimalClassDef, parents: List<ResolvedStdlibRef>): ByteArray {
        require(parents.size == 1) {
            "expected exactly one parent; ${classDef.fullName} declares ${parents.size}. " +
                "Multiple parents (traits) are unsupported here."
        }
        val parent = parents.single()
        require(!parent.isTrait) {
            "${classDef.fullName}'s primary parent ${parent.dottedName} is a trait; a class needs a class parent"
        }
        require(parent.typeParamCount == 0) {
            "${classDef.fullName}'s parent ${parent.dottedName} declares ${parent.typeParamCount} type " +
                "parameters; applied generic parents are not supported in this phase"
        }

        // Intern in exactly this order — the golden name-table indices depend on it.
        val packageRef = names.qualified(classDef.packageName)
        val classNameRef = names.utf8(classDef.simpleName.toString())
        val parentCtorRef = names.signed(CONSTRUCTOR_NAME.toString(), parent.dottedName)
        val initRef = names.utf8(CONSTRUCTOR_NAME.toString())
        val unitRef = names.utf8(UNIT_SIMPLE_NAME)
        val scalaPackageRef = names.utf8(SCALA_PACKAGE_NAME)
        val parentSimpleRef = names.utf8(parent.simpleName.toString())
        val parentPackageRef = names.qualified(parent.packageName)

        val parentTypeRef = buffer {
            writeByte(TastyFormat.TYPEREF())
            writeNat(parentSimpleRef)
            writeByte(TastyFormat.TERMREFpkg())
            writeNat(parentPackageRef)
        }

        val selectInContent = buffer {
            writeNat(parentCtorRef)
            writeByte(TastyFormat.NEW())
            writeBytes(parentTypeRef, parentTypeRef.size)
            writeBytes(parentTypeRef, parentTypeRef.size) // owner type, in place of dotc's SHAREDtype
        }
        val parentApply = lengthFramed(TastyFormat.APPLY(), lengthFramed(TastyFormat.SELECTin(), selectInContent))

        val constructor = lengthFramed(
            TastyFormat.DEFDEF(),
            buffer {
                writeNat(initRef)
                writeByte(TastyFormat.EMPTYCLAUSE())
                writeByte(TastyFormat.TYPEREF())
                writeNat(unitRef)
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(scalaPackageRef)
                writeByte(TastyFormat.STABLE())
            },
        )

        val template = lengthFramed(TastyFormat.TEMPLATE(), parentApply + constructor)
        val typeDef = lengthFramed(
            TastyFormat.TYPEDEF(),
            buffer { writeNat(classNameRef) } + template,
        )
        val packageContent = buffer {
            writeByte(TastyFormat.TERMREFpkg())
            writeNat(packageRef)
        } + typeDef
        return lengthFramed(TastyFormat.PACKAGE(), packageContent)
    }

    companion {
        internal const val UNIT_SIMPLE_NAME = "Unit"
        internal const val SCALA_PACKAGE_NAME = "scala"
    }
}

internal fun lengthFramed(tag: Int, content: ByteArray): ByteArray = buffer {
    writeByte(tag)
    writeNat(content.size)
    writeBytes(content, content.size)
}

internal inline fun buffer(write: TastyBuffer.() -> Unit): ByteArray {
    val buf = TastyBuffer(64)
    buf.write()
    return buf.bytes().copyOf(buf.length())
}
