package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3SourceUnit

/** Which runtime shape a [RuntimeBackingSpec] describes. */
enum class RuntimeBackingKind { CASE_CLASS, ENUM }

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
) {
    /** One case-class accessor: its name and its JVM descriptor. */
    data class Accessor(
        val name: String,
        val descriptor: String,
    )

    companion object {
        const val SIDECAR_EXTENSION: String = "kettle-backing"
        const val FORMAT_HEADER: String = "kettle-backing 1"

        private const val KIND_CASE = "case"
        private const val KIND_ENUM = "enum"

        /**
         * The [RuntimeBackingSpec] for [unit], or null when [unit] carries no case-class/enum semantics —
         * a plain class, a plain object, or the `$package` facade. Backing always needs both the root
         * class and its module class, so a unit missing either also returns null.
         */
        fun of(unit: Scala3SourceUnit): RuntimeBackingSpec? {
            val classDef = unit.classDef ?: return null
            val objectDef = unit.objectDef ?: return null

            val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
            val moduleInternalName = KettleClassFileWriter.internalName(unit.packageName, objectDef.moduleClassName)

            return when {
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
        }

        /** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
        fun render(spec: RuntimeBackingSpec): String {
            val lines = mutableListOf<String>()
            lines += FORMAT_HEADER
            lines += "kind " + if (spec.kind == RuntimeBackingKind.CASE_CLASS) KIND_CASE else KIND_ENUM
            lines += "root ${spec.rootInternalName}"
            lines += "module ${spec.moduleInternalName}"
            lines += "simple ${spec.simpleName}"
            when (spec.kind) {
                RuntimeBackingKind.CASE_CLASS -> spec.accessors.forEach { lines += "accessor ${it.name} ${it.descriptor}" }
                RuntimeBackingKind.ENUM -> spec.entryNames.forEach { lines += "entry $it" }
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

            for (line in lines.drop(1)) {
                when {
                    line.startsWith("kind ") -> {
                        kind =
                            when (val value = line.removePrefix("kind ")) {
                                KIND_CASE -> RuntimeBackingKind.CASE_CLASS
                                KIND_ENUM -> RuntimeBackingKind.ENUM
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
            )
        }
    }
}
