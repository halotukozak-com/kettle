package dev.kettle.emitter.classfile

// DEFARG-03, ctor default abi: marker-mask (14-DEFARG-VERDICT.md)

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
     * human-readable reasons, safe to print in a build log. */
    data class Report(val backed: List<Path> = emptyList(), val skipped: List<String> = emptyList())

    /** Walks [rootDir], applies every `.kettle-backing` sidecar found, and deletes each sidecar afterwards. */
    fun run(rootDir: Path): Report {
        if (!Files.isDirectory(rootDir)) return Report()

        val backedFiles = mutableListOf<Path>()
        val skippedReasons = mutableListOf<String>()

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
                val rootClassFile = rootDir.resolve(spec.rootInternalName + ".class")
                // A MODULE_FACADE spec has NO root class of its own to require -- a $package facade's
                // "root" is Kettle's own synthetic name (e.g. Tops$package), which kotlinc never writes; a
                // plain object's root class DOES exist but carries none of the module class's own members,
                // so requiring it here would wrongly gate facade backing on an irrelevant file. Only
                // CASE_CLASS/ENUM need their real root class present before augmenting it.
                if (spec.kind != RuntimeBackingKind.MODULE_FACADE && !Files.exists(rootClassFile)) {
                    skippedReasons += "kettle: ${spec.rootInternalName}.class not found; runtime backing skipped"
                } else {
                    when (spec.kind) {
                        RuntimeBackingKind.CASE_CLASS -> {
                            // FIDELITY-09: a hostClassBytes reader, exactly like MODULE_FACADE's own below,
                            // so a companion's own extra methods (beyond synthesized apply/unapply) can be
                            // verified against their real host before being forwarded.
                            val result =
                                CaseClassRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile)) { host ->
                                    rootDir.resolve("$host.class").takeIf { Files.exists(it) }
                                        ?.let { Files.readAllBytes(it) }
                                }
                            when (result) {
                                is CaseClassRuntimeBacking.BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.rootBytes)
                                    val moduleClassFile = rootDir.resolve(spec.moduleInternalName + ".class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.moduleBytes)
                                    backedFiles.add(rootClassFile)
                                    backedFiles.add(moduleClassFile)
                                    skippedReasons += result.skippedForwarders
                                }

                                is CaseClassRuntimeBacking.BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        RuntimeBackingKind.PLAIN_ACCESSORS -> {
                            val result = PlainAccessorRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
                            if (result is PlainAccessorRuntimeBacking.BackingResult.Backed) {
                                Files.write(rootClassFile, result.rootBytes)
                                backedFiles.add(rootClassFile)
                            } else if (result is PlainAccessorRuntimeBacking.BackingResult.Skipped) {
                                skippedReasons += result.reason
                            }
                        }

                        RuntimeBackingKind.DEFAULT_FORWARD -> {
                            // FIDELITY-01 (default-value half): an ordinary Kotlin class member method's
                            // trailing-default-suffix overload patches its own real root class directly --
                            // no facade indirection, unlike MODULE_FACADE/CASE_CLASS/ENUM's own
                            // defaultForwarders (which land on a Kettle-authored companion/module class and
                            // are applied inside THEIR OWN branches above, not here).
                            val result = DefaultForwarderRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
                            if (result is DefaultForwarderRuntimeBacking.BackingResult.Backed) {
                                Files.write(rootClassFile, result.rootBytes)
                                backedFiles.add(rootClassFile)
                                skippedReasons += result.skipped
                            } else if (result is DefaultForwarderRuntimeBacking.BackingResult.Skipped) {
                                skippedReasons += result.reason
                            }
                        }

                        RuntimeBackingKind.OPERATOR_ALIAS -> {
                            // FIDELITY-02: an ordinary Kotlin class member operator function's alias
                            // patches its own real root class directly -- no facade indirection, unlike
                            // MODULE_FACADE/CASE_CLASS's own operatorAliases (which land on a
                            // Kettle-authored companion/module class and are applied inside THEIR OWN
                            // branches above, not here). Exactly parallel to DEFAULT_FORWARD above.
                            val result = OperatorAliasRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
                            when (result) {
                                is OperatorAliasRuntimeBacking.BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.skipped
                                }

                                is OperatorAliasRuntimeBacking.BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        RuntimeBackingKind.CTOR_DEFAULT_FORWARD -> {
                            // DEFARG-03: a reduced-arity constructor overload patches its own real root
                            // class directly -- no facade indirection, exactly parallel to DEFAULT_FORWARD/
                            // OPERATOR_ALIAS above, except the body INVOKESPECIALs kotlinc's own real
                            // marker+mask <init> rather than INVOKESTATIC-ing a static $default (no such
                            // method ever exists for a constructor).
                            val result = CtorDefaultForwarderRuntimeBacking.apply(
                                spec,
                                Files.readAllBytes(rootClassFile),
                            )
                            when (result) {
                                is CtorDefaultForwarderRuntimeBacking.BackingResult.Backed -> {
                                    Files.write(rootClassFile, result.rootBytes)
                                    backedFiles.add(rootClassFile)
                                    skippedReasons += result.skipped
                                }

                                is CtorDefaultForwarderRuntimeBacking.BackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        RuntimeBackingKind.ENUM -> {
                            val result = EnumRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
                            when (result) {
                                is EnumRuntimeBacking.EnumBackingResult.Backed -> {
                                    Files.write(rootClassFile, result.rootBytes)
                                    val moduleClassFile = rootDir.resolve(spec.moduleInternalName + ".class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.moduleBytes)
                                    backedFiles.add(rootClassFile)
                                    backedFiles.add(moduleClassFile)
                                }

                                is EnumRuntimeBacking.EnumBackingResult.Skipped -> {
                                    skippedReasons += result.reason
                                }
                            }
                        }

                        RuntimeBackingKind.MODULE_FACADE -> {
                            val result =
                                ModuleFacadeRuntimeBacking.apply(spec) { host ->
                                    rootDir.resolve("$host.class").takeIf {
                                        Files.exists(it)
                                    }?.let { Files.readAllBytes(it) }
                                }
                            when (result) {
                                is ModuleFacadeRuntimeBacking.FacadeBackingResult.Backed -> {
                                    val moduleClassFile = rootDir.resolve(spec.moduleInternalName + ".class")
                                    Files.createDirectories(moduleClassFile.parent)
                                    Files.write(moduleClassFile, result.moduleBytes)
                                    backedFiles.add(moduleClassFile)
                                    skippedReasons += result.skippedMembers

                                    // FIDELITY-12: the facade class this branch just wrote EXTENDS
                                    // spec.parentInternalName when the Kotlin `object` it backs is itself a
                                    // sealed subtype (e.g. `None$ : arrow/core/Option`). If that real parent
                                    // was compiled at JVM 17+, kotlinc's own PermittedSubclasses attribute on
                                    // it lists only the REAL Kotlin subclass names -- never this facade --
                                    // so the facade must be added to it, or the JVM verifier rejects loading
                                    // the facade outright the moment anything touches it.
                                    spec.parentInternalName?.let { parent ->
                                        val parentClassFile = rootDir.resolve("$parent.class")
                                        if (Files.exists(parentClassFile)) {
                                            val patch =
                                                ClassFileEditor.addPermittedSubclass(
                                                    Files.readAllBytes(parentClassFile),
                                                    spec.moduleInternalName,
                                                )
                                            if (patch is ClassFileEditor.PermittedSubclassPatch.Patched) {
                                                Files.write(parentClassFile, patch.classBytes)
                                                backedFiles.add(parentClassFile)
                                            }
                                        }
                                    }
                                }

                                is ModuleFacadeRuntimeBacking.FacadeBackingResult.Skipped -> {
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

        return Report(backedFiles, skippedReasons)
    }
}
