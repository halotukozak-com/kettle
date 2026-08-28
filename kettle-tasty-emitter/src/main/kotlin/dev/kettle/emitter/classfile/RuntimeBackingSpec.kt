package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef

/** Which runtime shape a [RuntimeBackingSpec] describes. */
enum class RuntimeBackingKind { CASE_CLASS, ENUM, MODULE_FACADE, PLAIN_ACCESSORS }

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
        /**
         * The REAL JVM method name on [hostInternalName] this forwarder invokes — defaults to [name] for a
         * Kotlin `fun`, where the two always match. A `val`/`var` PROPERTY's forwarder sets this to
         * Kotlin's own `get<Name>` getter-method convention name instead (FIDELITY-10 in
         * `.planning/REQUIREMENTS.md`): a Scala 3 `val` member's TASTY-visible name (called with no `get`
         * prefix, e.g. `defaultOrigin`) never matches the JavaBean-style getter kotlinc actually compiles a
         * Kotlin property to (`getDefaultOrigin`) — forwarding under the WRONG name is exactly what produced
         * a real, reproduced `NoSuchMethodError` before this field existed.
         */
        val hostName: String = name,
        /**
         * Non-null ONLY when [hostInternalName] is a COMPANION object's class (FIDELITY-09). A companion's
         * singleton instance is NOT reached the way a plain top-level `object` is (`GETSTATIC
         * host.INSTANCE`) — Kotlin never puts an `INSTANCE` field on a companion class itself. Instead the
         * OUTER class carries a static field, named after the companion's own simple Kotlin name (measured:
         * `Point` declares `public static final Point$Companion Companion;`), holding the instance. When
         * set, this is that outer class's internal name (this forwarder's own [RuntimeBackingSpec.rootInternalName]
         * for every current caller); [companionFieldName] is the field to `GETSTATIC` on it.
         */
        val companionOuterInternalName: String? = null,
        /** The static field name on [companionOuterInternalName] holding the companion instance — see
         *  [companionOuterInternalName]'s own KDoc. Non-null exactly when that field is. */
        val companionFieldName: String? = null,
    )

    companion object {
        const val SIDECAR_EXTENSION: String = "kettle-backing"
        const val FORMAT_HEADER: String = "kettle-backing 1"

        private const val KIND_CASE = "case"
        private const val KIND_ENUM = "enum"
        private const val KIND_PLAIN = "plain"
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
            val objectDef = unit.objectDef
            val classDef = unit.classDef
            if (classDef == null && objectDef == null) return emptyList()

            val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
            val moduleInternalName =
                objectDef?.let { KettleClassFileWriter.internalName(unit.packageName, it.moduleClassName) } ?: ""

            val ownSpec =
                when {
                    classDef == null -> {
                        // objectDef is non-null here (the classDef==null && objectDef==null case returned above).
                        val obj = requireNotNull(objectDef)
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.MODULE_FACADE,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            forwarders = facadeForwarders(obj),
                            parentInternalName =
                                obj.classParent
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
                            // FIDELITY-09: a data class's OWN Kotlin companion can declare extra methods
                            // beyond the synthesized apply/unapply (e.g. a custom `origin()` factory).
                            // KotlinToScala3Mapper.mapDataClassCompanion already merges those into this
                            // unit's objectDef; without this, they typecheck (TASTY says they're companion
                            // members) but had NO runtime backing at all -- a real, reproduced
                            // NoSuchMethodError. Empty when there is no companion (a data class can be
                            // declared with none) or it declares nothing beyond apply/unapply.
                            forwarders =
                                objectDef?.let {
                                    facadeForwarders(it, companionOuterInternalName = rootInternalName)
                                } ?: emptyList(),
                        )
                    }

                    classDef.isEnum -> {
                        // Enum companions (values()/valueOf()/fromOrdinal()) are fully synthesized by
                        // EnumSynthesis, never forwarded to real Kotlin bytecode -- objectDef is required
                        // here exactly as it always was pre-08-11 (an enum root always gets a companion).
                        val obj = requireNotNull(objectDef) { "an enum root must have a companion objectDef" }
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.ENUM,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            entryNames = obj.enumCases.sortedBy { it.ordinal }.map { it.name },
                        )
                    }

                    // FIDELITY-11: a PLAIN (non-case, non-enum) Kotlin class's own constructor `val`/`var`
                    // properties (Scala3ClassDef.values, pickled as real class-body VALDEFs by
                    // Scala3TreePickler regardless of case-ness) had NO runtime backing at all -- TASTY
                    // says e.g. `Box.value` is a real member, but kotlinc's own root class only ever
                    // declares `getValue()`, not `value()`; a real, reproduced NoSuchMethodError. Needs no
                    // objectDef (a plain class need not have a companion at all, e.g. `class
                    // Box<out T>(val value: T)`) -- deliberately does NOT also attempt to back a
                    // companion's own extra methods here, which stays the documented out-of-scope shape
                    // ("of returns null only for a plain class with a companion" in RuntimeBackingSpecTest).
                    classDef.values.isNotEmpty() -> {
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.PLAIN_ACCESSORS,
                            rootInternalName = rootInternalName,
                            moduleInternalName = "",
                            simpleName = unit.rootName,
                            accessors =
                                classDef.values.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type)) },
                        )
                    }

                    else -> {
                        null
                    }
                }

            return listOfNotNull(ownSpec) + (objectDef?.let { nestedSpecsFor(it) } ?: emptyList())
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
        /**
         * @param companionOuterInternalName non-null ONLY when [objectDef] is a COMPANION object's
         *   TASTY-side model (FIDELITY-09) — the outer class's internal name, so each forwarder can carry
         *   the `GETSTATIC outer.<CompanionSimpleName> Louter$CompanionSimpleName;` shape a companion's
         *   singleton actually needs, in place of the plain-object `GETSTATIC host.INSTANCE` shape. Null
         *   for the `$package` facade and plain top-level `object` callers, which really do use `INSTANCE`.
         */
        private fun facadeForwarders(
            objectDef: Scala3ObjectDef,
            companionOuterInternalName: String? = null,
        ): List<Forwarder> {
            // A companion class's own simple Kotlin name (the Kotlin-real, `$`-joined internal name's last
            // segment, e.g. "Companion" from "kettle/sample/Point$Companion") IS the outer class's static
            // field name holding it — Kotlin's own, measured convention.
            fun companionFieldNameFor(hostInternalName: String): String? =
                companionOuterInternalName?.let { hostInternalName.substringAfterLast('$') }

            val methodForwarders =
                objectDef.methods.mapNotNull { def ->
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    // CTXREC-01 (Phase 10): Kotlin context parameters erase to ORDINARY LEADING JVM method
                    // parameters -- measured by javap against real kotlinc 2.4.0 output (10-RESEARCH.md
                    // Pattern 1): `context(l: Logger) fun greet(name: String)` compiles to
                    // `greet(Logger, String)`, i.e. Context, then ExtensionReceiver, then Regular. That is
                    // exactly the order Scala3TreePickler.defDef() writes the clauses in, so the forwarder
                    // descriptor built here lines up with the real host method with no other change. If it
                    // ever did not, the forwarder would be emitted with a descriptor that does not exist on
                    // the host class -- a NoSuchMethodError at the first real call, which is precisely what
                    // ContextParameterAcceptanceTest (Task 2/3) executes to rule out.
                    val descriptor =
                        runCatching {
                            JvmDescriptors.methodDescriptor(
                                def.contextParams.map { it.type } +
                                    listOfNotNull(def.receiverParam?.type) +
                                    def.params.map { it.type },
                                def.returnType,
                            )
                        }.getOrNull() ?: return@mapNotNull null
                    Forwarder(
                        name = def.name,
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                    )
                }
            // FIDELITY-10: a top-level/module/companion `val` property (objectDef.values) had NO forwarder
            // at all before this -- only methods were ever walked. Its real JVM host method is Kotlin's own
            // `get<Name>` getter, never the bare property name TASTY calls it by -- forwarding under the
            // bare name is exactly what produced a real, reproduced NoSuchMethodError.
            val valueForwarders =
                objectDef.values.mapNotNull { value ->
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val descriptor =
                        runCatching { JvmDescriptors.methodDescriptor(emptyList(), value.type) }.getOrNull()
                            ?: return@mapNotNull null
                    Forwarder(
                        name = value.name,
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = value.jvmOwnerIsStatic,
                        hostName = kotlinGetterName(value.name),
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                    )
                }
            return methodForwarders + valueForwarders
        }

        /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName]. */
        private fun kotlinGetterName(propertyName: String): String =
            "get" + propertyName.replaceFirstChar { it.uppercaseChar() }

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
                    RuntimeBackingKind.PLAIN_ACCESSORS -> KIND_PLAIN
                }
            lines += "root ${spec.rootInternalName}"
            lines += "module ${spec.moduleInternalName}"
            lines += "simple ${spec.simpleName}"
            // Content lines are printed whenever non-empty, independent of `kind` -- 08-11 gave CASE_CLASS
            // its own `forwarders` too (FIDELITY-09), so gating strictly by kind (the pre-08-11 shape)
            // would have silently dropped them from the sidecar.
            spec.accessors.forEach { lines += "accessor ${it.name} ${it.descriptor}" }
            spec.entryNames.forEach { lines += "entry $it" }
            spec.parentInternalName?.let { lines += "parent $it" }
            spec.forwarders.forEach {
                val companionSuffix =
                    if (it.companionOuterInternalName != null && it.companionFieldName != null) {
                        " companion ${it.companionOuterInternalName} ${it.companionFieldName}"
                    } else {
                        ""
                    }
                lines +=
                    "forwarder ${it.name} ${it.hostName} ${it.descriptor} ${it.hostInternalName} " +
                        (if (it.hostIsStatic) HOST_STATIC else HOST_INSTANCE) + companionSuffix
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
                                KIND_PLAIN -> RuntimeBackingKind.PLAIN_ACCESSORS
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
                        require(parts.size == 5 || parts.size == 8) { "malformed forwarder line '$line'" }
                        val hostIsStatic =
                            when (parts[4]) {
                                HOST_STATIC -> true
                                HOST_INSTANCE -> false
                                else -> throw IllegalArgumentException("malformed forwarder line '$line'")
                            }
                        // FIDELITY-09: an optional "companion <outer> <field>" suffix -- a companion's
                        // singleton is reached via a named static field on its OUTER class, never via an
                        // INSTANCE field on the companion class itself.
                        val (companionOuter, companionField) =
                            if (parts.size == 8) {
                                require(parts[5] == "companion") { "malformed forwarder line '$line'" }
                                parts[6] to parts[7]
                            } else {
                                null to null
                            }
                        forwarders +=
                            Forwarder(
                                parts[0],
                                parts[2],
                                parts[3],
                                hostIsStatic,
                                hostName = parts[1],
                                companionOuterInternalName = companionOuter,
                                companionFieldName = companionField,
                            )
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
