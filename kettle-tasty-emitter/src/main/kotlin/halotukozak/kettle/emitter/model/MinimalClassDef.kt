package halotukozak.kettle.emitter.model

import halotukozak.kettle.util.NonEmptyList
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot

/**
 * A minimal Scala 3 class shape. Deliberately tiny: the general-purpose
 * `kettle-model.scala3tree` model handles the rest, this is just the bootstrap subset.
 */
internal data class MinimalClassDef(
    val packageName: NonEmptyString,
    val simpleName: NonEmptyString,
    val parents: NonEmptyList<QualifiedRef> = [QualifiedRef.OBJECT],
) {
    /** Fully-qualified name, e.g. `kettle.emitted.Foo`. */
    val fullName: NonEmptyString get() = packageName dot simpleName

    /** Directory-relative path of the emitted TASTY file, e.g. `kettle/emitted/Foo.tasty`. */
    val tastyPath: String get() = packageName.toString().replace('.', '/') + "/" + simpleName + ".tasty"

    /** Directory-relative path of the companion class file, e.g. `kettle/emitted/Foo.class`. */
    val classPath: String get() = packageName.toString().replace('.', '/') + "/" + simpleName + ".class"
}
