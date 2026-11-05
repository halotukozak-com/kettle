package dev.kettle.emitter.classfile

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
object RuntimeBackingPass {
    /** What the pass did. [backed] lists every class file rewritten (root and module); [skipped] is
     * human-readable reasons, safe to print in a build log; [verified] lists every member whose real
     * descriptor was confirmed without writing any bytes. */
    data class Report(
        val backed: List<Path> = [],
        val skipped: List<String> = [],
        val verified: List<String> = [],
    )

    /** Walks [rootDir], applies every `.kettle-backing` sidecar found, and deletes each sidecar afterwards. */
    fun run(rootDir: Path): Report {
        if (!Files.isDirectory(rootDir)) return Report()

        val backedFiles = mutableListOf<Path>()
        val skippedReasons = mutableListOf<String>()
        val verifiedMembers = mutableListOf<String>()

        val sidecars = Files.walk(rootDir).use { stream ->
            stream
                .filter {
                    Files.isRegularFile(it) && it.toString().endsWith("." + RuntimeBackingSpec.SIDECAR_EXTENSION)
                }.sorted()
                .toList()
        }

        for (sidecar in sidecars) {
            try {
                val spec = RuntimeBackingSpec.parse(Files.readString(sidecar))
                val rootClassFile = rootDir.resolve(spec.rootInternalName.toString() + ".class")
                // A ModuleFacade spec has NO root class of its own to require -- a $package facade's
                // "root" is Kettle's own synthetic name (e.g. Tops$package), which kotlinc never writes; a
                // plain object's root class DOES exist but carries none of the module class's own members,
                // so requiring it here would wrongly gate facade backing on an irrelevant file. Only
                // CaseClass/EnumClass need their real root class present before augmenting it.
                if (spec !is RuntimeBackingSpec.ModuleFacade && !Files.exists(rootClassFile)) {
                    skippedReasons += "kettle: ${spec.rootInternalName}.class not found; runtime backing skipped"
                } else {
                    when (spec) {
                        is RuntimeBackingSpec.CaseClass -> {
                            // A hostClassBytes reader, exactly like MODULE_FACADE's own below,
                            // so a companion's own extra methods (beyond synthesized apply/unapply) can be
                            // verified against their real host before being forwarded.
                            when (
                                val result = CaseClassRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                ) { host ->
                                    rootDir
                                        .resolve("$host.class")
                                        .takeIf(Files::exists)
                                        ?.let(Files::readAllBytes)
                                }
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    val module = requireNotNull(spec.moduleInternalName) {
                                        "${spec.rootInternalName}: a CaseClass spec always has a module"
                                    }
                                    val moduleClassFile = rootDir.resolve("$module.class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.value.moduleBytes)
                                    backedFiles.add(rootClassFile)
                                    backedFiles.add(moduleClassFile)
                                    skippedReasons += result.value.skippedForwarders
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.PlainAccessors -> {
                            when (
                                val result = PlainAccessorRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                ) { host ->
                                    rootDir
                                        .resolve("$host.class")
                                        .takeIf(Files::exists)
                                        ?.let(Files::readAllBytes)
                                }
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value)
                                    backedFiles.add(rootClassFile)
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.DefaultForward -> {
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
                                Files.readAllBytes(rootClassFile),
                            ) { host ->
                                rootDir
                                    .resolve("$host.class")
                                    .takeIf(Files::exists)
                                    ?.let(Files::readAllBytes)
                            }
                            when (result) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.OperatorAliasRoot -> {
                            // An ordinary Kotlin class member operator function's alias
                            // patches its own real root class directly -- no facade indirection, unlike
                            // MODULE_FACADE/CASE_CLASS's own operatorAliases (which land on a
                            // Kettle-authored companion/module class and are applied inside THEIR OWN
                            // branches above, not here). Exactly parallel to DEFAULT_FORWARD above.
                            when (
                                val result = OperatorAliasRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.DirectBoxBridgeRoot -> {
                            // A direct-position kotlin.Result box/unbox bridge for a Kotlin class member
                            // method patches its own real root class directly -- no facade indirection,
                            // exactly parallel to OPERATOR_ALIAS above (its own facade-route sibling lands
                            // on spec.directBoxBridges of a MODULE_FACADE/CASE_CLASS spec instead,
                            // applied inside ModuleFacadeRuntimeBacking's own branch, not here).
                            when (
                                val result = DirectBoxBridgeRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                )
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.CtorDefaultForward -> {
                            // A reduced-arity constructor overload patches its own real root
                            // class directly -- no facade indirection, exactly parallel to DEFAULT_FORWARD/
                            // OPERATOR_ALIAS above, except the body INVOKESPECIALs kotlinc's own real
                            // marker+mask <init> rather than INVOKESTATIC-ing a static $default (no such
                            // method ever exists for a constructor).
                            when (
                                val result = CtorDefaultForwarderRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                )
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.EnumClass -> {
                            when (val result = EnumRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    val module = requireNotNull(spec.moduleInternalName) {
                                        "${spec.rootInternalName}: an EnumClass spec always has a module"
                                    }
                                    val moduleClassFile = rootDir.resolve("$module.class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.value.moduleBytes)
                                    backedFiles.add(rootClassFile)
                                    backedFiles.add(moduleClassFile)
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.SuspendForward -> {
                            // A class or interface's own suspend members are called straight through TASTY
                            // onto the real root class, so this only checks each descriptor against
                            // kotlinc's output and never writes.
                            val rootBytes = Files.readAllBytes(rootClassFile)
                            for (forwarder in spec.suspendForwarders) {
                                when (val reason = SuspendRuntimeBacking.verify(forwarder, rootBytes)) {
                                    null -> {
                                        verifiedMembers +=
                                            "${forwarder.hostInternalName}.${forwarder.hostName}${forwarder.hostDescriptor}"
                                    }

                                    else -> {
                                        skippedReasons += reason
                                    }
                                }
                            }
                        }

                        is RuntimeBackingSpec.ValueClass -> {
                            // Deliberately AUGMENTS an already-written companion module class rather than
                            // building one fresh: companionFacadeSpec's own MODULE_FACADE sidecar
                            // ("...module_facade...") sorts before this one's ("...value_class...") in the
                            // sorted walk above, so MODULE$ and any ordinary companion members already exist
                            // on disk by the time this runs.
                            val module = requireNotNull(spec.moduleInternalName) {
                                "${spec.rootInternalName}: a ValueClass spec always has a module"
                            }
                            val moduleClassFile = rootDir.resolve("$module.class")
                            if (!Files.exists(moduleClassFile)) {
                                skippedReasons +=
                                    "kettle: $module.class not found; value-class " +
                                    "construction backing skipped"
                            } else {
                                when (
                                    val result = ValueClassRuntimeBacking.apply(
                                        spec,
                                        Files.readAllBytes(moduleClassFile),
                                    )
                                ) {
                                    is BackingResult.Backed -> {
                                        Files.write(moduleClassFile, result.value.moduleBytes)
                                        backedFiles.add(moduleClassFile)
                                    }

                                    is BackingResult.Skipped -> {
                                        skippedReasons += result.reason
                                    }
                                }
                            }
                        }

                        is RuntimeBackingSpec.ValueClassMemberBridgeRoot -> {
                            // A value class's own marked member patches its own real root class directly --
                            // no facade indirection, structurally identical to DIRECT_BOX_BRIDGE above.
                            when (
                                val result = ValueClassMemberBridgeRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                )
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.ValueClassErasureBridge -> {
                            // An ordinary class's own member calling into a value-class-erased parameter
                            // patches its own real root class directly -- no facade indirection, structurally
                            // identical to VALUE_CLASS_MEMBER_BRIDGE above (that one's own sibling, for a
                            // value class's OWN member instead).
                            when (
                                val result = ValueClassErasureBridgeRuntimeBacking.apply(
                                    spec,
                                    Files.readAllBytes(rootClassFile),
                                )
                            ) {
                                is BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.value.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.value.skipped
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        is RuntimeBackingSpec.ModuleFacade -> {
                            when (
                                val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
                                    rootDir
                                        .resolve("$host.class")
                                        .takeIf(Files::exists)
                                        ?.let(Files::readAllBytes)
                                }
                            ) {
                                is BackingResult.Backed -> {
                                    val module = requireNotNull(spec.moduleInternalName) {
                                        "${spec.rootInternalName}: a ModuleFacade spec always has a module"
                                    }
                                    val moduleClassFile = rootDir.resolve("$module.class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.value.moduleBytes)
                                    backedFiles.add(moduleClassFile)
                                    skippedReasons += result.value.skippedMembers

                                    // The facade class this branch just wrote extends spec.parentInternalName
                                    // and implements spec.interfaceInternalNames, mirroring the Kotlin
                                    // `object` it backs (e.g. `None$ : arrow/core/Option`, `Dot$ : Shape2`
                                    // for a sealed interface). Any of those compiled sealed at JVM 17+
                                    // carries kotlinc's PermittedSubclasses listing only the real Kotlin
                                    // subclass names, never this facade, so the facade must be added to each,
                                    // or the JVM rejects defining the facade with IncompatibleClassChangeError.
                                    val supertypes =
                                        listOfNotNull(spec.parentInternalName) + spec.interfaceInternalNames
                                    for (parent in supertypes.distinct()) {
                                        val parentClassFile = rootDir.resolve("$parent.class")
                                        if (Files.exists(parentClassFile)) {
                                            val patch = ClassFileEditor.addPermittedSubclass(
                                                Files.readAllBytes(parentClassFile),
                                                module,
                                            )
                                            if (patch is ClassFileEditor.PermittedSubclassPatch.Patched) {
                                                Files.write(parentClassFile, patch.classBytes)
                                                backedFiles.add(parentClassFile)
                                            }
                                        }
                                    }
                                }

                                is BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }
                    }
                }
            } finally {
                Files.deleteIfExists(sidecar)
            }
        }

        return Report(backedFiles, skippedReasons, verifiedMembers)
    }
}
