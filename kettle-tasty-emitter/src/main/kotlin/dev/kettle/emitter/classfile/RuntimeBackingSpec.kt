package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef

/** Which runtime shape a [RuntimeBackingSpec] describes. */
enum class RuntimeBackingKind { CASE_CLASS, ENUM, MODULE_FACADE }

/**
 * What post-compile runtime backing needs to know that a `.class` file cannot tell it.
 *
 * `IrGenerationExtension` time is when Kettle knows a Kotlin declaration is a data class or an enum
 * class; post-compile time — [dev.kettle.emitter.classfile.TastyAttributionPass]'s slot — is when
 * kotlinc's real `.class` files finally exist to augment. 03-07 established that a class file kotlinc
 * is about to write cannot be patched from the IR hook, so this sidecar is the channel between the two.
 *
 * Descriptors are recorded here from the Scala 3 model, but the eventual writer (04-11/04-12) treats
 * kotlinc's own class file as the source of truth and reports a mismatch rather than emitting bytecode
 * that lies.
 */
data class RuntimeBackingSpec(
    val kind: RuntimeBackingKind,
    val rootInternalName: String,
    val moduleInternalName: String,
    val simpleName: String,
    val accessors: List<Accessor> = emptyList(),
    val entryNames: List<String> = emptyList(),
    val forwarders: List<Forwarder> = emptyList(),
    /**
     * MODULE_FACADE only (08-08): the JVM internal name of the real class this Kotlin `object` extends,
     * when it is not the trivial `java.lang.Object` default — e.g. `arrow/core/Option` for
     * `object None : Option<Nothing>()`. Null for every plain object/`$package` facade (the pre-08-08
     * shape, unchanged). See [ModuleFacadeRuntimeBacking] for how this is turned into a safe JVM
     * `extends`/`super()` pair, degrading to plain `Object` when no accessible parent constructor can be
     * confirmed on the real `.class` file.
     */
    val parentInternalName: String? = null,
) {
    /** One case-class accessor: its name and its JVM descriptor. */
    data class Accessor(
        val name: String,
        val descriptor: String,
    )

    /** One module-class method that forwards into kotlinc's own real bytecode (08-05). */
    data class Forwarder(
        /** The Scala-visible method name on the module class. */
        val name: String,
        /** Its JVM descriptor, computed by [JvmDescriptors] from the [dev.kettle.model.scala3.Scala3DefDef]. */
        val descriptor: String,
        val hostInternalName: String,
        val hostIsStatic: Boolean,
    )

    companion object {
        const val SIDECAR_EXTENSION: String = "kettle-backing"
        const val FORMAT_HEADER: String = "kettle-backing 1"

        private const val KIND_CASE = "case"
        private const val KIND_ENUM = "enum"
        private const val KIND_FACADE = "facade"
        private const val HOST_STATIC = "static"
        private const val HOST_INSTANCE = "instance"

        /**
         * Every [RuntimeBackingSpec] [unit] needs: the unit's own spec (if any), PLUS one per nested case
         * class (08-07) — a Kotlin nested data class (`Either.Left`) needs the same case-class runtime
         * backing a top-level one gets, against kotlinc's real `Owner$Inner.class`. Walks
         * [Scala3ObjectDef.nestedClasses] (paired with [Scala3ObjectDef.nestedObjects]) RECURSIVELY, since
         * a nested class's own companion is itself an ordinary [Scala3ObjectDef] that could in principle
         * carry a further level of nesting — the current mapper (08-07) never builds one, but this walk
         * does not assume it never will.
         *
         * The unit's own spec follows exactly [of]'s pre-08-07 rules (see its own KDoc, preserved here
         * verbatim); [of] now delegates to `allFor(unit).firstOrNull()` so no pre-08-07 caller's behaviour
         * changes — the only unit shape this changes anything for (a non-case/non-enum classDef whose
         * companion carries nested case classes) never occurred before 08-07 added
         * [Scala3ObjectDef.nestedClasses].
         */
        fun allFor(unit: Scala3SourceUnit): List<RuntimeBackingSpec> {
            val objectDef = unit.objectDef ?: return emptyList()
            val classDef = unit.classDef

            val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
            val moduleInternalName = KettleClassFileWriter.internalName(unit.packageName, objectDef.moduleClassName)

            val ownSpec =
                when {
                    classDef == null -> {
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.MODULE_FACADE,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            forwarders = facadeForwarders(objectDef),
                            parentInternalName =
                                objectDef.classParent
                                    .takeIf { it != Scala3TypeRef.OBJECT }
                                    ?.let { JvmDescriptors.internalNameOf(it) },
                        )
                    }

                    classDef.isCase -> {
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.CASE_CLASS,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            accessors =
                                classDef.caseAccessors.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type)) },
                        )
                    }

                    classDef.isEnum -> {
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.ENUM,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            entryNames = objectDef.enumCases.sortedBy { it.ordinal }.map { it.name },
                        )
                    }

                    else -> {
                        null
                    }
                }

            return listOfNotNull(ownSpec) + nestedSpecsFor(objectDef)
        }

        /**
         * The [RuntimeBackingSpec] for [unit]'s OWN root/companion pair only — never a nested one. Retained
         * for every pre-08-07 caller; see [allFor]'s KDoc for the one unit shape (introduced by 08-07) where
         * this now differs from calling [allFor] and taking the first result yourself.
         *
         * Returns null only when [unit] carries a [Scala3ClassDef][dev.kettle.model.scala3.Scala3ClassDef]
         * but no [dev.kettle.model.scala3.Scala3ObjectDef] companion (CASE_CLASS/ENUM backing needs both).
         * A plain `object` or the `$package` facade — [unit.classDef] null, [unit.objectDef] non-null — now
         * ALWAYS gets a [RuntimeBackingKind.MODULE_FACADE] spec (08-05): the `NoSuchFieldError: MODULE$`
         * gap this closes affects every such class file Kettle authors, not only the ones with a forwarder
         * to build (a spec with an empty [forwarders] list still gets a real `MODULE$`, which is strictly
         * better than [KettleClassFileWriter.emptyClass]'s zero-member stub).
         */
        fun of(unit: Scala3SourceUnit): RuntimeBackingSpec? = allFor(unit).firstOrNull()

        /**
         * One [RuntimeBackingSpec] per nested case class in [objectDef], recursing into each one's own
         * companion. [JvmDescriptors.internalNameOf] does the `$`-joining — byte-identical to kotlinc's own
         * real nested-class JVM naming (see that function's own KDoc).
         */
        private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
            objectDef.nestedClasses.filter { it.isCase }.flatMap { cls ->
                val nestedRef = Scala3TypeRef("", cls.simpleName, owner = requireNotNull(cls.owner))
                val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
                val ownSpec =
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.CASE_CLASS,
                        rootInternalName = nestedRootInternalName,
                        moduleInternalName = "$nestedRootInternalName$",
                        simpleName = cls.simpleName,
                        accessors = cls.caseAccessors.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type)) },
                    )
                val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
                listOf(ownSpec) + (nestedCompanion?.let { nestedSpecsFor(it) } ?: emptyList())
            }

        /**
         * One [Forwarder] per public member of [objectDef], targeting the real Kotlin JVM host [Task 1/2][
         * dev.kettle.model.scala3.Scala3DefDef.jvmOwnerInternalName] recorded — falling back to the
         * object's own [dev.kettle.model.scala3.Scala3ObjectDef.jvmFacadeInternalName] when a member's own
         * owner is empty. A member whose type is not descriptor-representable or whose own host is unknown
         * is dropped from the list rather than propagating an exception into the caller's build: [of] must
         * never throw.
         *
         * 08-06: a generic method (`typeParams.isNotEmpty()`) is no longer filtered out here. Its erasure
         * IS already computable: a bare type-parameter reference erases to `Ljava/lang/Object;`
         * ([JvmDescriptors.descriptorOf]'s `isTypeParamRef` branch, unchanged), and an applied reference
         * whose own type argument is a type parameter (e.g. `Box<A>`) erases to its raw head's descriptor
         * (the same 08-06 [JvmDescriptors] change every non-generic applied-type forwarder now also relies
         * on) — the exact JVM erasure rule, not a guess. `runCatching` below still catches the case a
         * genuinely-unrepresentable type reaches here (e.g. an owner-qualified ref), so a computation
         * failure still safely drops that one forwarder rather than throwing.
         */
        private fun facadeForwarders(objectDef: Scala3ObjectDef): List<Forwarder> =
            objectDef.methods
                .mapNotNull { def ->
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val descriptor =
                        runCatching {
                            JvmDescriptors.methodDescriptor(
                                listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
                                def.returnType,
                            )
                        }.getOrNull() ?: return@mapNotNull null
                    Forwarder(
                        name = def.name,
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                    )
                }

        /** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
        fun render(spec: RuntimeBackingSpec): String {
            val lines = mutableListOf<String>()
            lines += FORMAT_HEADER
            lines +=
                "kind " +
                when (spec.kind) {
                    RuntimeBackingKind.CASE_CLASS -> KIND_CASE
                    RuntimeBackingKind.ENUM -> KIND_ENUM
                    RuntimeBackingKind.MODULE_FACADE -> KIND_FACADE
                }
            lines += "root ${spec.rootInternalName}"
            lines += "module ${spec.moduleInternalName}"
            lines += "simple ${spec.simpleName}"
            when (spec.kind) {
                RuntimeBackingKind.CASE_CLASS -> spec.accessors.forEach { lines += "accessor ${it.name} ${it.descriptor}" }
                RuntimeBackingKind.ENUM -> spec.entryNames.forEach { lines += "entry $it" }
                RuntimeBackingKind.MODULE_FACADE -> {
                    spec.parentInternalName?.let { lines += "parent $it" }
                    spec.forwarders.forEach {
                        lines +=
                            "forwarder ${it.name} ${it.descriptor} ${it.hostInternalName} " +
                                if (it.hostIsStatic) HOST_STATIC else HOST_INSTANCE
                    }
                }
            }
            return lines.joinToString("\n", postfix = "\n")
        }

        /** Parses [text] back into a [RuntimeBackingSpec]. Inverse of [render]. */
        fun parse(text: String): RuntimeBackingSpec {
            val lines = text.trimEnd('\n').split("\n")
            require(lines.isNotEmpty() && lines[0] == FORMAT_HEADER) {
                "not a $FORMAT_HEADER sidecar: first line was '${lines.firstOrNull()}'"
            }

            var kind: RuntimeBackingKind? = null
            var root: String? = null
            var module: String? = null
            var simple: String? = null
            val accessors = mutableListOf<Accessor>()
            val entries = mutableListOf<String>()
            val forwarders = mutableListOf<Forwarder>()
            var parent: String? = null

            for (line in lines.drop(1)) {
                when {
                    line.startsWith("kind ") -> {
                        kind =
                            when (val value = line.removePrefix("kind ")) {
                                KIND_CASE -> RuntimeBackingKind.CASE_CLASS
                                KIND_ENUM -> RuntimeBackingKind.ENUM
                                KIND_FACADE -> RuntimeBackingKind.MODULE_FACADE
                                else -> throw IllegalArgumentException("unknown kind '$value' in line '$line'")
                            }
                    }

                    line.startsWith("root ") -> {
                        root = line.removePrefix("root ")
                    }

                    line.startsWith("module ") -> {
                        module = line.removePrefix("module ")
                    }

                    line.startsWith("simple ") -> {
                        simple = line.removePrefix("simple ")
                    }

                    line.startsWith("accessor ") -> {
                        val parts = line.removePrefix("accessor ").split(" ")
                        require(parts.size == 2) { "malformed accessor line '$line'" }
                        accessors += Accessor(parts[0], parts[1])
                    }

                    line.startsWith("entry ") -> {
                        entries += line.removePrefix("entry ")
                    }

                    line.startsWith("parent ") -> {
                        parent = line.removePrefix("parent ")
                    }

                    line.startsWith("forwarder ") -> {
                        val parts = line.removePrefix("forwarder ").split(" ")
                        require(parts.size == 4) { "malformed forwarder line '$line'" }
                        val hostIsStatic =
                            when (parts[3]) {
                                HOST_STATIC -> true
                                HOST_INSTANCE -> false
                                else -> throw IllegalArgumentException("malformed forwarder line '$line'")
                            }
                        forwarders += Forwarder(parts[0], parts[1], parts[2], hostIsStatic)
                    }

                    else -> {
                        throw IllegalArgumentException("unknown kettle-backing directive in line '$line'")
                    }
                }
            }

            return RuntimeBackingSpec(
                kind = requireNotNull(kind) { "kettle-backing text is missing a 'kind' line" },
                rootInternalName = requireNotNull(root) { "kettle-backing text is missing a 'root' line" },
                moduleInternalName = requireNotNull(module) { "kettle-backing text is missing a 'module' line" },
                simpleName = requireNotNull(simple) { "kettle-backing text is missing a 'simple' line" },
                accessors = accessors,
                entryNames = entries,
                forwarders = forwarders,
                parentInternalName = parent,
            )
        }
    }
}
