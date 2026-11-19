package halotukozak.kettle.emitter.model

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.substringBeforeLast

/**
 * A fully-qualified reference to a type owned directly by a package, e.g. `scala.Any`,
 * `scala.Product`, `java.lang.Object`.
 *
 * TASTY encodes such a reference as a `TYPEREF` naming the simple name, whose prefix is a
 * `TERMREFpkg` naming the package — so both halves are needed separately, which is why they
 * are split here rather than carried as one dotted string.
 */
@JvmInline
internal value class QualifiedRef(internal val dottedName: NonEmptyString) {
    init {
        require('.' in dottedName) { "QualifiedRef needs a package-qualified name, got: $dottedName" }
        require(!dottedName.startsWith(".") && !dottedName.endsWith(".")) { "malformed dotted name: $dottedName" }
    }

    /** Package part, e.g. `java.lang` for `java.lang.Object`. */
    internal val packageName: NonEmptyString get() = dottedName.substringBeforeLast('.')

    /** Simple type name, e.g. `Object` for `java.lang.Object`. */
    internal val simpleName: NonEmptyString get() = dottedName.substringAfterLast('.')

    override fun toString(): String = dottedName.toString()

    companion {
        internal val ANY: QualifiedRef = QualifiedRef(NES("scala.Any"))
        internal val ANY_REF: QualifiedRef = QualifiedRef(NES("scala.AnyRef"))
        internal val OBJECT: QualifiedRef = QualifiedRef(NES("java.lang.Object"))
        internal val PRODUCT: QualifiedRef = QualifiedRef(NES("scala.Product"))
        internal val UNIT: QualifiedRef = QualifiedRef(NES("scala.Unit"))
    }
}
