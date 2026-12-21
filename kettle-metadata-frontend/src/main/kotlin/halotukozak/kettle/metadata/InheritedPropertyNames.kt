package halotukozak.kettle.metadata

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toNonEmpty
import kotlin.metadata.ClassName
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.Visibility
import kotlin.metadata.isValue
import kotlin.metadata.visibility

/**
 * Every name one class's supertypes (transitively) offer for its own properties to override -- the
 * metadata-frontend's counterpart of the IR path's `IrSimpleFunction.overriddenSymbols`.
 *
 * `@Metadata` carries no "override" flag on a `KmProperty`: kotlinc re-derives overriding from the
 * supertypes' member scopes every time, and this rebuilds the same fact off the classpath. A Kotlin property
 * overrides exactly when a visible, receiver-less supertype property has the same name, so a Kotlin-authored
 * supertype contributes its declared property names. A Java supertype (and a Kotlin built-in, read through
 * the JVM class it is mapped to, e.g. `kotlin.collections.Collection` -> `java.util.Collection`) contributes
 * its no-arg instance method names, matched against the property's name, its real getter name, and the
 * built-in renames `keys`/`entries` (`keySet()`/`entrySet()`) -- how `AbstractMutableList.size` really
 * overrides `java.util.AbstractList.size()`.
 *
 * A supertype that cannot be read at all (missing from the classpath, an unmapped built-in) makes the answer
 * unknown rather than "no", see [overrides].
 */
internal class InheritedPropertyNames private constructor(
    private val kotlinPropertyNames: Set<NonEmptyString>,
    private val jvmNoArgMethodNames: Set<NonEmptyString>,
    private val incomplete: Boolean,
    private val aliasedVarNames: Set<NonEmptyString>,
) {
    /** True when a supertype declares [name] with a type parameter, value class or `Nothing` type, or some supertype
     *  could not be read. */
    fun overridesAliasedVar(name: NonEmptyString): Boolean = incomplete || name in aliasedVarNames

    /** `true`/`false` when the supertypes decide it, `null` when some supertype was unreadable and no
     *  readable one matched. */
    fun overrides(name: NonEmptyString, jvmGetterName: NonEmptyString?): Boolean? = when {
        name in kotlinPropertyNames ||
            [name, jvmGetterName, BUILTIN_PROPERTY_JVM_RENAMES[name]].any { it in jvmNoArgMethodNames } -> true

        incomplete -> null

        else -> false
    }

    companion {
        private const val KOTLIN_ANY: ClassName = "kotlin/Any"
        private val JAVA_OBJECT = JvmInternalName("java/lang/Object")

        private val BUILTIN_PROPERTY_JVM_RENAMES: Map<NonEmptyString, NonEmptyString> = mapOf(
            NES("keys") to NES("keySet"),
            NES("entries") to NES("entrySet"),
        )

        /** Kotlin built-ins with no physical `.class`, keyed by their metadata spelling (both the short and
         *  the `kotlin/collections/` form appear in real metadata), to the JVM class kotlinc maps them to. */
        private val BUILTIN_JVM_CLASSES: Map<ClassName, JvmInternalName> = buildMap {
            put("kotlin/CharSequence", "java/lang/CharSequence")
            put("kotlin/Comparable", "java/lang/Comparable")
            put("kotlin/Number", "java/lang/Number")
            put("kotlin/Throwable", "java/lang/Throwable")
            put("kotlin/Enum", "java/lang/Enum")
            put("kotlin/Annotation", "java/lang/annotation/Annotation")
            put("kotlin/Cloneable", "java/lang/Cloneable")
            put("kotlin/String", "java/lang/String")
            val collections = mapOf(
                "Iterable" to "java/lang/Iterable",
                "MutableIterable" to "java/lang/Iterable",
                "Collection" to "java/util/Collection",
                "MutableCollection" to "java/util/Collection",
                "List" to "java/util/List",
                "MutableList" to "java/util/List",
                "Set" to "java/util/Set",
                "MutableSet" to "java/util/Set",
                "Map" to "java/util/Map",
                "MutableMap" to "java/util/Map",
                "Iterator" to "java/util/Iterator",
                "MutableIterator" to "java/util/Iterator",
                "ListIterator" to "java/util/ListIterator",
                "MutableListIterator" to "java/util/ListIterator",
            )
            for ([simple, jvm] in collections) {
                put("kotlin/collections/$simple", jvm)
                put("kotlin/$simple", jvm)
            }
            put("kotlin/collections/Map.Entry", $$"java/util/Map$Entry")
            put("kotlin/collections/MutableMap.MutableEntry", $$"java/util/Map$Entry")
        }.mapValues { JvmInternalName(it.value) }

        private val INVISIBLE: Set<Visibility> = [Visibility.PRIVATE, Visibility.PRIVATE_TO_THIS, Visibility.LOCAL]

        private fun isAliasedVarType(type: KmType, index: ClasspathIndex): Boolean = when (val kind = type.classifier) {
            is KmClassifier.TypeParameter -> true
            is KmClassifier.Class -> kind.name == "kotlin/Nothing" || isValueClass(kind.name, index)
            is KmClassifier.TypeAlias -> false
        }

        private fun isValueClass(name: ClassName, index: ClasspathIndex): Boolean {
            val resolved = index.resolve(name.toAsmInternalName()) as? ResolvedClassifier.KotlinAuthored
            return resolved?.kmClass?.isValue == true
        }

        @OptIn(ExperimentalContextParameters::class)
        fun of(kmClass: KmClass, index: ClasspathIndex): InheritedPropertyNames {
            val kotlinPropertyNames = mutableSetOf<NonEmptyString>()
            val jvmNoArgMethodNames = mutableSetOf<NonEmptyString>()
            val aliasedVarNames = mutableSetOf<NonEmptyString>()
            var incomplete = false
            val visited = mutableSetOf<JvmInternalName>()
            // java.util, not kotlin.collections: this also runs with a Kettle-derived kotlin-stdlib ahead
            // of the plain one on the classpath, whose ArrayDeque fails to link.
            val pending = java.util.ArrayDeque<JvmInternalName>()

            fun enqueueKotlinSupertypes(of: KmClass) {
                for (supertype in of.supertypes) {
                    when (val name = (supertype.classifier as? KmClassifier.Class)?.name) {
                        null -> incomplete = true
                        KOTLIN_ANY -> Unit
                        else -> pending += BUILTIN_JVM_CLASSES[name] ?: name.toAsmInternalName()
                    }
                }
            }

            enqueueKotlinSupertypes(kmClass)
            while (pending.isNotEmpty()) {
                val internalName = pending.removeFirst()
                // Kotlin sees java.lang.Object as kotlin.Any, which declares no properties.
                if (internalName != JAVA_OBJECT && visited.add(internalName)) {
                    when (val resolved = index.resolve(internalName)) {
                        null -> incomplete = true

                        is ResolvedClassifier.KotlinAuthored -> {
                            val properties = resolved.kmClass.properties.filter {
                                it.visibility !in INVISIBLE && it.receiverParameterType == null &&
                                    it.contextParameters.isEmpty()
                            }
                            properties.mapTo(kotlinPropertyNames) { it.name.toNonEmpty() }
                            properties
                                .filter { isAliasedVarType(it.returnType, index) }
                                .mapTo(aliasedVarNames) { it.name.toNonEmpty() }

                            enqueueKotlinSupertypes(resolved.kmClass)
                        }

                        is ResolvedClassifier.JavaOrMetadataless -> {
                            val node = resolved.classFile.node
                            node.methods
                                ?.asSequence()
                                ?.filter { it.desc.startsWith("()") && it.isInstanceVisible }
                                ?.mapTo(jvmNoArgMethodNames) { it.name.toNonEmpty() }

                            node.superName?.let { pending += JvmInternalName(it) }
                            for (interfaceName in node.interfaces.orEmpty()) pending += JvmInternalName(interfaceName)
                        }
                    }
                }
            }
            return InheritedPropertyNames(kotlinPropertyNames, jvmNoArgMethodNames, incomplete, aliasedVarNames)
        }
    }
}
