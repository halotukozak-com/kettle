package dev.kettle.emitter.model

/**
 * Phase-2-scoped minimal Scala 3 class shape. Deliberately tiny: the general-purpose
 * `kettle-model.scala3tree` model is deferred to Phase 3+ (see 02-CONTEXT.md, Deferred Ideas).
 */
data class MinimalClassDef(
    val packageName: String,
    val simpleName: String,
    val parents: List<QualifiedRef> = listOf(QualifiedRef.OBJECT),
) {
    init {
        require(packageName.isNotBlank()) { "packageName must not be blank" }
        require(simpleName.isNotBlank()) { "simpleName must not be blank" }
        require(parents.isNotEmpty()) { "a class needs at least one parent" }
    }

    /** Fully-qualified name, e.g. `kettle.emitted.Foo`. */
    val fullName: String get() = "$packageName.$simpleName"

    /** Directory-relative path of the emitted TASTY file, e.g. `kettle/emitted/Foo.tasty`. */
    val tastyPath: String get() = packageName.replace('.', '/') + "/" + simpleName + ".tasty"

    /** Directory-relative path of the companion class file, e.g. `kettle/emitted/Foo.class`. */
    val classPath: String get() = packageName.replace('.', '/') + "/" + simpleName + ".class"
}
