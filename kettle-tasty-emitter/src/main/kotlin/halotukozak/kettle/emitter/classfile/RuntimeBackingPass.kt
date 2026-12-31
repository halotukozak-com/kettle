package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.coroutines.CoroutineTransformerSource
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import java.nio.file.Files
import java.nio.file.Path

/**
 * The sidecar-driven post-compile step: finds every `.kettle-backing` sidecar under a compiler output
 * directory, applies the runtime backing it describes to the REAL class file(s) kotlinc wrote, and always
 * deletes the sidecar afterwards — so a `.kettle-backing` file can never reach a jar, and running the pass
 * again is a clean no-op.
 *
 * [TastyAttributionPass] runs this FIRST, before attribution: an ASM `ClassReader`->`ClassWriter` round
 * trip ([ClassFileEditor.augment]) drops the non-standard `TASTY`/`Scala` attributes, so attributing
 * before backing would silently un-attribute every augmented class.
 */
public object RuntimeBackingPass {
    /** What the pass did. [backed] lists every class file rewritten (root and module); [skipped] is
     * human-readable reasons, safe to print in a build log; [verified] lists every member whose real
     * descriptor was confirmed without writing any bytes; [refusedReifiedHosts] lists the reified functions
     * whose declared evidence-taking variant got no body, which a caller must not ship as declared. */
    public data class Report(
        val backed: List<Path> = [],
        val skipped: List<String> = [],
        val verified: List<String> = [],
        val refusedReifiedHosts: List<RefusedReifiedHost> = [],
    )

    /**
     * A reified function, by its compiled [owner] and host method [name], whose variant could not be rewritten;
     * [unitRoot] is the root class of the emitted unit that declares the variant.
     */
    public data class RefusedReifiedHost(
        val owner: JvmInternalName,
        val name: NonEmptyString,
        val reason: String,
        val unitRoot: JvmInternalName,
    )

    /**
     * Walks [rootDir], applies every `.kettle-backing` sidecar found, and deletes each sidecar afterwards.
     * [compilerClasspath] is the class path searched for the `kotlin-compiler-embeddable` jar that kotlinc's coroutine
     * transformer is run from; the compiler loaded in this process is used when it holds none.
     */
    public fun run(
        rootDir: Path,
        compilerClasspath: List<Path> = [],
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): Report = run(rootDir, externalClassBytes, ClassFileStore(), compilerClasspath)

    internal fun run(
        rootDir: Path,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        store: ClassFileStore,
        compilerClasspath: List<Path> = [],
    ): Report {
        if (!Files.isDirectory(rootDir)) return Report()

        val transformers = CoroutineTransformerSource(compilerClasspath)
        val application = Application(rootDir, externalClassBytes, store, transformers)
        try {
            for (sidecar in findSidecars(rootDir)) {
                try {
                    application.apply(RuntimeBackingSpec.parse(Files.readString(sidecar)))
                } finally {
                    Files.deleteIfExists(sidecar)
                }
            }
            application.applyUsingLastAdapters()
            application.applyErasureOverloadRoots()
            application.applyCompanionCreators()
            application.applyInterfaceStaticForwarders()
        } finally {
            store.flush()
            transformers.close()
        }
        return application.report()
    }

    private fun findSidecars(rootDir: Path): List<Path> = Files.walk(rootDir).use { stream ->
        stream
            .filter {
                Files.isRegularFile(it) && it.toString().endsWith("." + RuntimeBackingSpec.SIDECAR_EXTENSION)
            }.sorted()
            .toList()
    }

    /** The mutable state of one [run]: the class files and reasons collected while the sidecars are applied. */
    private class Application(
        private val rootDir: Path,
        private val externalClassBytes: (JvmInternalName) -> ByteArray?,
        private val store: ClassFileStore,
        private val transformers: CoroutineTransformerSource,
    ) {
        private val backedFiles = mutableListOf<Path>()
        private val skippedReasons = mutableListOf<String>()
        private val verifiedMembers = mutableListOf<String>()
        private val refusedReifiedHosts = mutableListOf<RefusedReifiedHost>()
        private val interfaceStaticForwarders = mutableListOf<RuntimeBackingSpec.InterfaceStaticForwarders>()
        private val companionCreators = mutableListOf<RuntimeBackingSpec.CompanionCreators>()
        private val usingLastAdapters =
            mutableMapOf<JvmInternalName, MutableList<RuntimeBackingSpec.UsingLastAdapter>>()
        private val erasureOverloadRoots = mutableListOf<RuntimeBackingSpec.ErasureOverloadRoot>()

        fun report() = Report(backedFiles, skippedReasons, verifiedMembers, refusedReifiedHosts)

        fun apply(spec: RuntimeBackingSpec) {
            val rootClassFile = rootDir.resolve(spec.rootInternalName.toString() + ".class")
            // A ModuleFacade spec has NO root class of its own to require -- a $package facade's
            // "root" is Kettle's own synthetic name (e.g. Tops$package), which kotlinc never writes; a
            // plain object's root class DOES exist but carries none of the module class's own members,
            // so requiring it here would wrongly gate facade backing on an irrelevant file. Only
            // CaseClass/EnumClass need their real root class present before augmenting it.
            if (spec !is RuntimeBackingSpec.ModuleFacade && !store.exists(rootClassFile)) {
                skippedReasons += "kettle: ${spec.rootInternalName}.class not found; runtime backing skipped"
                return
            }
            when (spec) {
                is RuntimeBackingSpec.CaseClass -> applyCaseClass(spec, rootClassFile)
                is RuntimeBackingSpec.PlainAccessors -> applyPlainAccessors(spec, rootClassFile)
                is RuntimeBackingSpec.DefaultForward -> applyDefaultForward(spec, rootClassFile)
                is RuntimeBackingSpec.OperatorAliasRoot -> applyOperatorAliasRoot(spec, rootClassFile)
                is RuntimeBackingSpec.DirectBoxBridgeRoot -> applyDirectBoxBridgeRoot(spec, rootClassFile)
                is RuntimeBackingSpec.CtorDefaultForward -> applyCtorDefaultForward(spec, rootClassFile)
                is RuntimeBackingSpec.EnumClass -> applyEnumClass(spec, rootClassFile)
                is RuntimeBackingSpec.SuspendForward -> applySuspendForward(spec, rootClassFile)
                is RuntimeBackingSpec.ValueClass -> applyValueClass(spec, rootClassFile)
                is RuntimeBackingSpec.ValueClassMemberBridgeRoot -> applyValueClassMemberBridgeRoot(spec, rootClassFile)
                is RuntimeBackingSpec.ValueClassErasureBridge -> applyValueClassErasureBridge(spec, rootClassFile)
                is RuntimeBackingSpec.ErasureOverloadRoot -> erasureOverloadRoots += spec
                is RuntimeBackingSpec.ReifiedMemberRoot -> applyReifiedMemberRoot(spec, rootClassFile)
                is RuntimeBackingSpec.ModuleFacade -> applyModuleFacade(spec)
                is RuntimeBackingSpec.UsingLastRoot -> queueUsingLastAdapters(spec.rootInternalName, spec.adapters)
                is RuntimeBackingSpec.InterfaceStaticForwarders -> interfaceStaticForwarders += spec
                is RuntimeBackingSpec.CompanionCreators -> companionCreators += spec
            }
        }

        /** After every spec that adds methods to a class, so each adapter finds the method it calls. */
        fun applyUsingLastAdapters() {
            for ((module, adapters) in usingLastAdapters) {
                val moduleClassFile = rootDir.resolve("$module.class")
                when (val result = UsingLastRuntimeBacking.apply(module, adapters, store.read(moduleClassFile))) {
                    is BackingResult.Backed -> {
                        store.write(moduleClassFile, result.value.rootBytes)
                        backedFiles.add(moduleClassFile)
                        skippedReasons += result.value.skipped
                    }

                    is BackingResult.Skipped -> skippedReasons += result.reason
                }
            }
        }

        private fun queueUsingLastAdapters(
            module: JvmInternalName,
            adapters: List<RuntimeBackingSpec.UsingLastAdapter>,
        ) {
            if (adapters.isNotEmpty()) usingLastAdapters.getOrPut(module) { mutableListOf() } += adapters
        }

        /** After every spec that adds constructors to an owner, so each creator is checked against the final set. */
        fun applyCompanionCreators() {
            for (spec in companionCreators) {
                val companionFile = rootDir.resolve(spec.rootInternalName.toString() + ".class")
                val ownerFile = rootDir.resolve(spec.ownerInternalName.toString() + ".class")
                val ownerBytes = ownerFile.takeIf(store::exists)?.let(store::read)
                when (val result = CompanionCreatorsRuntimeBacking.apply(spec, store.read(companionFile), ownerBytes)) {
                    is BackingResult.Backed -> {
                        store.write(companionFile, result.value.rootBytes)
                        backedFiles.add(companionFile)
                        skippedReasons += result.value.skipped
                    }

                    is BackingResult.Skipped -> skippedReasons += result.reason
                }
            }
        }

        /** Last: the statics forward every member the other specs added to the same interface. */
        fun applyInterfaceStaticForwarders() {
            for (spec in interfaceStaticForwarders) {
                applyInterfaceStaticForwarders(spec, rootDir.resolve(spec.rootInternalName.toString() + ".class"))
            }
        }

        private fun applyInterfaceStaticForwarders(
            spec: RuntimeBackingSpec.InterfaceStaticForwarders,
            rootClassFile: Path,
        ) {
            val defaultImplsFile = rootClassFile.resolveSibling(
                rootClassFile.fileName.toString().removeSuffix(".class") + "\$DefaultImpls.class",
            )
            val defaultImplsBytes = defaultImplsFile.takeIf(store::exists)?.let(store::read)
            val augmented =
                InterfaceStaticForwarderRuntimeBacking.apply(spec, store.read(rootClassFile), defaultImplsBytes)
                    ?: return
            store.write(rootClassFile, augmented)
            backedFiles.add(rootClassFile)
        }

        private fun hostClassBytes(host: JvmInternalName): ByteArray? = rootDir
            .resolve("$host.class")
            .takeIf(store::exists)
            ?.let(store::read)

        /** Writes [moduleBytes] to the module class file [module] names. */
        private fun writeModuleClass(module: JvmInternalName, moduleBytes: ByteArray): Path {
            val moduleClassFile = rootDir.resolve("$module.class")
            store.write(moduleClassFile, moduleBytes)
            return moduleClassFile
        }

        private fun applyCaseClass(spec: RuntimeBackingSpec.CaseClass, rootClassFile: Path) {
            // A hostClassBytes reader, exactly like MODULE_FACADE's own below,
            // so a companion's own extra methods (beyond synthesized apply/unapply) can be
            // verified against their real host before being forwarded.
            when (
                val result = CaseClassRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                    externalClassBytes,
                ) { host -> hostClassBytes(host) }
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    val module =
                        // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                        @Suppress("ForbiddenMethodCall")
                        requireNotNull(spec.moduleInternalName) {
                            "${spec.rootInternalName}: a CaseClass spec always has a module"
                        }
                    val moduleClassFile = writeModuleClass(module, result.value.moduleBytes)
                    queueUsingLastAdapters(module, spec.facade?.usingLastAdapters.orEmpty())
                    backedFiles.add(rootClassFile)
                    backedFiles.add(moduleClassFile)
                    skippedReasons += result.value.skippedForwarders
                    refusedReifiedHosts += result.value.refusedReifiedHosts
                    for ((name, bytes) in result.value.extraClasses) {
                        backedFiles.add(writeModuleClass(name, bytes))
                    }
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyPlainAccessors(spec: RuntimeBackingSpec.PlainAccessors, rootClassFile: Path) {
            when (
                val result = PlainAccessorRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                ) { host -> hostClassBytes(host) }
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value)
                    backedFiles.add(rootClassFile)
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyDefaultForward(spec: RuntimeBackingSpec.DefaultForward, rootClassFile: Path) {
            // An ordinary Kotlin class member method's (default-value half)
            // trailing-default-suffix overload patches its own real root class directly --
            // no facade indirection, unlike MODULE_FACADE/CASE_CLASS/ENUM's own
            // defaultForwarders (which land on a Kettle-authored companion/module class and
            // are applied inside THEIR OWN branches above, not here). The same host-bytes
            // reader CASE_CLASS uses above lets an interface member's forwarder fall back to
            // a real `$DefaultImpls` sibling class when kotlinc's own `-Xjvm-default=disable`
            // moved its `$default` bridge there instead of the interface itself.
            val result = DefaultForwarderRuntimeBacking.apply(
                spec,
                store.read(rootClassFile),
            ) { host -> hostClassBytes(host) }
            when (result) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyOperatorAliasRoot(spec: RuntimeBackingSpec.OperatorAliasRoot, rootClassFile: Path) {
            // An ordinary Kotlin class member operator function's alias
            // patches its own real root class directly -- no facade indirection, unlike
            // MODULE_FACADE/CASE_CLASS's own operatorAliases (which land on a
            // Kettle-authored companion/module class and are applied inside THEIR OWN
            // branches above, not here). Exactly parallel to DEFAULT_FORWARD above.
            when (
                val result = OperatorAliasRuntimeBacking.apply(spec, store.read(rootClassFile))
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        /** After every other spec, since a repeated-parameter overload calls a method those add. */
        fun applyErasureOverloadRoots() {
            for (spec in erasureOverloadRoots) {
                applyErasureOverloadRoot(spec, rootDir.resolve(spec.rootInternalName.toString() + ".class"))
            }
        }

        private fun applyErasureOverloadRoot(spec: RuntimeBackingSpec.ErasureOverloadRoot, rootClassFile: Path) {
            // A member whose Scala erasure differs from kotlinc's gets an overload with the Scala-side descriptor
            // patched onto its own real root class, no facade indirection.
            when (val result = ErasureOverloadRuntimeBacking.apply(spec, store.read(rootClassFile))) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyDirectBoxBridgeRoot(spec: RuntimeBackingSpec.DirectBoxBridgeRoot, rootClassFile: Path) {
            // A direct-position kotlin.Result box/unbox bridge for a Kotlin class member
            // method patches its own real root class directly -- no facade indirection,
            // exactly parallel to OPERATOR_ALIAS above (its own facade-route sibling lands
            // on spec.directBoxBridges of a MODULE_FACADE/CASE_CLASS spec instead,
            // applied inside ModuleFacadeRuntimeBacking's own branch, not here).
            when (
                val result = DirectBoxBridgeRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                    hostClassBytes(spec.rootInternalName.child("DefaultImpls")),
                    { host -> hostClassBytes(host) },
                    externalClassBytes,
                )
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    for ([name, bytes] in result.value.companions) {
                        backedFiles.add(writeModuleClass(name, bytes))
                    }
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyCtorDefaultForward(spec: RuntimeBackingSpec.CtorDefaultForward, rootClassFile: Path) {
            // A reduced-arity constructor overload patches its own real root
            // class directly -- no facade indirection, exactly parallel to DEFAULT_FORWARD/
            // OPERATOR_ALIAS above, except the body INVOKESPECIALs kotlinc's own real
            // marker+mask <init> rather than INVOKESTATIC-ing a static $default (no such
            // method ever exists for a constructor).
            when (
                val result = CtorDefaultForwarderRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                )
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyEnumClass(spec: RuntimeBackingSpec.EnumClass, rootClassFile: Path) {
            when (
                val result = EnumRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                    externalClassBytes,
                ) { host -> hostClassBytes(host) }
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    val module =
                        // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                        @Suppress("ForbiddenMethodCall")
                        requireNotNull(spec.moduleInternalName) {
                            "${spec.rootInternalName}: an EnumClass spec always has a module"
                        }
                    val moduleClassFile = writeModuleClass(module, result.value.moduleBytes)
                    queueUsingLastAdapters(module, spec.facade?.usingLastAdapters.orEmpty())
                    backedFiles.add(rootClassFile)
                    backedFiles.add(moduleClassFile)
                    skippedReasons += result.value.skippedForwarders
                    refusedReifiedHosts += result.value.refusedReifiedHosts
                    for ((name, bytes) in result.value.extraClasses) {
                        backedFiles.add(writeModuleClass(name, bytes))
                    }
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applySuspendForward(spec: RuntimeBackingSpec.SuspendForward, rootClassFile: Path) {
            // A class or interface's own suspend members are called straight through TASTY
            // onto the real root class, so this only checks each descriptor against
            // kotlinc's output and never writes.
            val rootBytes = store.read(rootClassFile)
            for (forwarder in spec.suspendForwarders) {
                when (val resolved = SuspendRuntimeBacking.resolve(forwarder, rootBytes)) {
                    is BackingResult.Backed -> {
                        verifiedMembers +=
                            "${forwarder.hostInternalName}.${resolved.value}${forwarder.hostDescriptor}"
                    }

                    is BackingResult.Skipped -> {
                        skippedReasons += resolved.reason
                    }
                }
            }
        }

        private fun applyValueClass(spec: RuntimeBackingSpec.ValueClass, rootClassFile: Path) {
            if (spec.anyValAccessor != null) applyAnyValRoot(spec, rootClassFile)
            // Deliberately AUGMENTS an already-written companion module class rather than
            // building one fresh: companionFacadeSpec's own MODULE_FACADE sidecar
            // ("...module_facade...") sorts before this one's ("...value_class...") in the
            // sorted walk above, so MODULE$ and any ordinary companion members already exist
            // on disk by the time this runs. An AnyVal class without a constructor entry has no module here.
            val module = spec.moduleInternalName
            if (module == null) {
                check(spec.anyValAccessor != null) { "${spec.rootInternalName}: a ValueClass spec always has a module" }
                return
            }
            val moduleClassFile = rootDir.resolve("$module.class")
            if (!store.exists(moduleClassFile)) {
                skippedReasons += "kettle: $module.class not found; value-class " +
                    "construction backing skipped"
                return
            }
            when (
                val result = ValueClassRuntimeBacking.apply(
                    spec,
                    store.read(moduleClassFile),
                    store.read(rootClassFile),
                )
            ) {
                is BackingResult.Backed -> {
                    store.write(moduleClassFile, result.value.moduleBytes)
                    backedFiles.add(moduleClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyAnyValRoot(spec: RuntimeBackingSpec.ValueClass, rootClassFile: Path) {
            when (val result = ValueClassRuntimeBacking.applyToRoot(spec, store.read(rootClassFile))) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value)
                    backedFiles.add(rootClassFile)
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyValueClassMemberBridgeRoot(
            spec: RuntimeBackingSpec.ValueClassMemberBridgeRoot,
            rootClassFile: Path,
        ) {
            // A value class's own marked member patches its own real root class directly --
            // no facade indirection, structurally identical to DIRECT_BOX_BRIDGE above.
            when (
                val result = ValueClassMemberBridgeRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                )
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyValueClassErasureBridge(
            spec: RuntimeBackingSpec.ValueClassErasureBridge,
            rootClassFile: Path,
        ) {
            // An ordinary class's own member calling into a value-class-erased parameter
            // patches its own real root class directly -- no facade indirection, structurally
            // identical to the value-class member bridge above (its sibling, for a value
            // class's OWN member instead).
            when (
                val result = ValueClassErasureBridgeRuntimeBacking.apply(
                    spec,
                    store.read(rootClassFile),
                    hostClassBytes(spec.rootInternalName.child("DefaultImpls")),
                )
            ) {
                is BackingResult.Backed -> {
                    store.write(rootClassFile, result.value.rootBytes)
                    backedFiles.add(rootClassFile)
                    skippedReasons += result.value.skipped
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }

        private fun applyReifiedMemberRoot(spec: RuntimeBackingSpec.ReifiedMemberRoot, rootClassFile: Path) {
            val result = ReifiedMemberRuntimeBacking.apply(
                spec,
                store.read(rootClassFile),
                { host -> hostClassBytes(host) },
                externalClassBytes,
                transformers,
            )
            store.write(rootClassFile, result.rootBytes)
            backedFiles.add(rootClassFile)
            skippedReasons += result.skipped
            refusedReifiedHosts += result.refused
            for ((name, bytes) in result.extraClasses) {
                backedFiles.add(writeModuleClass(name, bytes))
            }
        }

        private fun applyModuleFacade(spec: RuntimeBackingSpec.ModuleFacade) {
            when (
                val result = ModuleFacadeRuntimeBacking.apply(
                    spec,
                    externalClassBytes,
                    transformers = transformers,
                    hostClassBytes = ::hostClassBytes,
                )
            ) {
                is BackingResult.Backed -> {
                    val module =
                        // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                        @Suppress("ForbiddenMethodCall")
                        requireNotNull(spec.moduleInternalName) {
                            "${spec.rootInternalName}: a ModuleFacade spec always has a module"
                        }
                    backedFiles.add(writeModuleClass(module, result.value.moduleBytes))
                    queueUsingLastAdapters(module, spec.facade.usingLastAdapters)
                    skippedReasons += result.value.skippedMembers
                    refusedReifiedHosts += result.value.refusedReifiedHosts
                    for ((name, bytes) in result.value.extraClasses) {
                        backedFiles.add(writeModuleClass(name, bytes))
                    }
                }

                is BackingResult.Skipped -> {
                    skippedReasons += result.reason
                }
            }
        }
    }
}
