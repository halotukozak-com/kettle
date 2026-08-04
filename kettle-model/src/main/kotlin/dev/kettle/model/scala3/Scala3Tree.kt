package dev.kettle.model.scala3

/**
 * The Scala 3 shape Kettle intends to emit, in target terms rather than Kotlin terms.
 *
 * `kettle-mapper` produces this from `dev.kettle.model.intermediate`; `kettle-tasty-emitter` pickles it.
 * Like its sibling, this file has zero compiler/Scala dependencies (INFRA-04) — it knows the SHAPE of
 * Scala 3 declarations, never the TASTY tag numbers that encode them.
 *
 * Each type maps to a measured node sequence recorded in 03-01-PLAN.md `<measured_facts>`.
 */

/** Scala 3 declaration-site variance. Encoded as a COVARIANT/CONTRAVARIANT flag, or no flag at all. */
enum class Scala3Variance { INVARIANT, COVARIANT, CONTRAVARIANT }

/**
 * A reference to a type by name — the `TYPEREF <simple> -> TERMREFpkg <package>` pair.
 *
 * [isTypeParamRef] marks a reference to an enclosing declaration's type parameter, which pickles as an
 * `IDENTtpt` naming the parameter rather than a package-rooted `TYPEREF`.
 */
data class Scala3TypeRef(
    val packageName: String,
    val simpleName: String,
    val typeArguments: List<Scala3TypeRef> = emptyList(),
    val isTypeParamRef: Boolean = false,
) {
    init {
        require(simpleName.isNotBlank()) { "Scala3TypeRef needs a simple name" }
        require(isTypeParamRef == packageName.isEmpty()) {
            "a type-parameter ref must have an empty package; got packageName='$packageName', " +
                "isTypeParamRef=$isTypeParamRef"
        }
    }

    val dottedName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"

    override fun toString(): String =
        dottedName + if (typeArguments.isEmpty()) "" else typeArguments.joinToString(", ", "[", "]")

    companion object {
        val NOTHING: Scala3TypeRef = Scala3TypeRef("scala", "Nothing")
        val ANY: Scala3TypeRef = Scala3TypeRef("scala", "Any")
        val UNIT: Scala3TypeRef = Scala3TypeRef("scala", "Unit")
        val OBJECT: Scala3TypeRef = Scala3TypeRef("java.lang", "Object")
        fun typeParam(name: String): Scala3TypeRef =
            Scala3TypeRef(packageName = "", simpleName = name, isTypeParamRef = true)
    }
}

/**
 * A declaration-site type parameter: `TYPEPARAM <name> TYPEBOUNDS(<lower>, <upper>) [PRIVATE LOCAL]
 * [COVARIANT|CONTRAVARIANT]`.
 *
 * Defaults match every measured shape: unbounded parameters pickle `scala.Nothing` .. `scala.Any`.
 */
data class Scala3TypeParam(
    val name: String,
    val variance: Scala3Variance = Scala3Variance.INVARIANT,
    val lowerBound: Scala3TypeRef = Scala3TypeRef.NOTHING,
    val upperBound: Scala3TypeRef = Scala3TypeRef.ANY,
) {
    init { require(name.isNotBlank()) { "Scala3TypeParam needs a name" } }
}

/** One value parameter: `PARAM <name> <type tpt>`. */
data class Scala3Param(val name: String, val type: Scala3TypeRef) {
    init { require(name.isNotBlank()) { "Scala3Param needs a name" } }
}

/**
 * A method: `DEFDEF <name> <typeParams> (<params> | EMPTYCLAUSE | nothing) <returnType>`.
 *
 * Measured distinction, and the reason [hasParamClause] exists as a separate flag:
 *  - `def greet(): String`  -> one EMPTY parameter clause  -> `EMPTYCLAUSE` byte
 *  - `def name: String`     -> NO parameter clause at all  -> no byte
 * Collapsing the two would change the emitted signature.
 *
 * No body field: Phase 3 emits signatures only, and a body-less `DEFDEF` was measured to be accepted by
 * both scalac 3.3.8 and 3.8.4. Bodies arrive in Phase 7 (BODY-01).
 */
data class Scala3DefDef(
    val name: String,
    val returnType: Scala3TypeRef,
    val typeParams: List<Scala3TypeParam> = emptyList(),
    val params: List<Scala3Param> = emptyList(),
    val hasParamClause: Boolean = true,
) {
    init {
        require(name.isNotBlank()) { "Scala3DefDef needs a name" }
        require(hasParamClause || params.isEmpty()) {
            "$name declares ${params.size} parameters but hasParamClause=false"
        }
    }
}

/** A value: `VALDEF <name> <type tpt>`. No initialiser — see [Scala3DefDef]. */
data class Scala3ValDef(val name: String, val type: Scala3TypeRef) {
    init { require(name.isNotBlank()) { "Scala3ValDef needs a name" } }
}

/**
 * A class or trait: `TYPEDEF <name> TEMPLATE(<typeParams>, <parents>, <members>) [TRAIT]`.
 *
 * Measured parent encoding (03-01 Shapes 1 and 2):
 *  - a class writes [classParent] as an `APPLY` constructor call, then each [traitParents] entry as an
 *    `IDENTtpt`
 *  - a trait writes its single parent as a BARE type and has no [classParent] at all
 */
data class Scala3ClassDef(
    val packageName: String,
    val simpleName: String,
    val isTrait: Boolean = false,
    val typeParams: List<Scala3TypeParam> = emptyList(),
    val classParent: Scala3TypeRef? = null,
    val traitParents: List<Scala3TypeRef> = emptyList(),
    val methods: List<Scala3DefDef> = emptyList(),
    val values: List<Scala3ValDef> = emptyList(),
) {
    init {
        require(simpleName.isNotBlank()) { "Scala3ClassDef needs a simple name" }
        require(isTrait == (classParent == null)) {
            "$simpleName: a class needs exactly one classParent and a trait must have none; " +
                "isTrait=$isTrait, classParent=${classParent?.dottedName}"
        }
    }

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"
}

/**
 * An object / module: the measured `VALDEF <name> ... OBJECT` + `TYPEDEF <name>$ TEMPLATE(...) OBJECT`
 * pair (03-01 Shapes 4 and 6).
 *
 * [isSynthetic] is true for the `<File>$package` facade that holds a Kotlin file's top-level
 * declarations; scalac flags that module `SYNTHETIC` and resolves its members as package members.
 */
data class Scala3ObjectDef(
    val packageName: String,
    val simpleName: String,
    val classParent: Scala3TypeRef = Scala3TypeRef.OBJECT,
    val traitParents: List<Scala3TypeRef> = emptyList(),
    val methods: List<Scala3DefDef> = emptyList(),
    val values: List<Scala3ValDef> = emptyList(),
    val isSynthetic: Boolean = false,
) {
    init { require(simpleName.isNotBlank()) { "Scala3ObjectDef needs a simple name" } }

    /** The term name of the singleton value, e.g. `Solo`. */
    val moduleValueName: String get() = simpleName

    /** The module class name, e.g. `Solo$` — an OBJECTCLASS name-table entry over [moduleValueName]. */
    val moduleClassName: String get() = "$simpleName$"

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"
}

/**
 * Exactly one emitted `.tasty` file and the class files that must sit beside it.
 *
 * Measured file layout (03-02-PLAN.md `<interfaces>`): a class and its companion object share ONE
 * `.tasty`, so a source unit carries an optional [classDef] and an optional [objectDef] under a shared
 * [rootName]. Companionship in TASTY is same-package + same-name + same file; there is no link node.
 *
 * For a Kotlin file's top-level declarations, [rootName] is `<FileBase>$package` and [objectDef] is the
 * synthetic facade module, with no [classDef].
 */
data class Scala3SourceUnit(
    val packageName: String,
    val rootName: String,
    val classDef: Scala3ClassDef? = null,
    val objectDef: Scala3ObjectDef? = null,
) {
    init {
        require(rootName.isNotBlank()) { "Scala3SourceUnit needs a root name" }
        require(classDef != null || objectDef != null) {
            "$packageName.$rootName has neither a class nor an object to emit"
        }
        classDef?.let {
            require(it.simpleName == rootName && it.packageName == packageName) {
                "classDef ${it.fullName} does not match source unit $packageName.$rootName"
            }
        }
        objectDef?.let {
            require(it.simpleName == rootName && it.packageName == packageName) {
                "objectDef ${it.fullName} does not match source unit $packageName.$rootName"
            }
        }
    }

    private val dir: String get() = if (packageName.isEmpty()) "" else packageName.replace('.', '/') + "/"

    /** e.g. `kettle/emitted/Pair.tasty`. */
    val tastyPath: String get() = "$dir$rootName.tasty"

    /** The class file that must carry the TASTY + Scala attributes, e.g. `kettle/emitted/Pair.class`. */
    val classPath: String get() = "$dir$rootName.class"

    /** The module class file, e.g. `kettle/emitted/Pair$.class`. Null when there is no object. */
    val moduleClassPath: String? get() = objectDef?.let { "$dir${it.moduleClassName}.class" }

    /** True when this unit is a class paired with its companion object. */
    val isCompanionPair: Boolean get() = classDef != null && objectDef != null

    val fullName: String get() = if (packageName.isEmpty()) rootName else "$packageName.$rootName"
}
