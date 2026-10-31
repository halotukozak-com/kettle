package dev.kettle.emitter.fixture

import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.allFor
import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.util.Name
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test fixture for [RuntimeBackingSpec]: no `.scala` source and no real scalac compile at
 * all -- the input is a hand-built declarative spec (either a Kotlin-side [KClassDecl] routed through the
 * REAL `KotlinToScala3Mapper`, or a Scala3-side [Scala3DefDef]/[Scala3ObjectDef] built directly, bypassing
 * the mapper to isolate suspend-forwarder classification from mapper logic), the output is a handful of
 * [RuntimeBackingSpec]/[RuntimeBackingSpec.Forwarder]/[RuntimeBackingSpec.Accessor] fields rendered as
 * `key: value` lines and compared exactly against the folder's own `expected.check`.
 *
 * Deliberately narrow scope: this only covers the subset of `ValueClassGroundTruthTest`'s/
 * `SuspendRuntimeBackingTest`'s own tests whose INPUT and ASSERTIONS are pure data. A test whose input is
 * itself hand-written ASM bytecode (an emitted-instruction-sequence assertion, or a real reflective
 * invocation against a hand-built host class) stays a regular test -- raw bytecode is code, not data, and
 * does not belong in a fixture folder.
 */
sealed interface RuntimeBackingSpecFixtureSpec {
    val description: String?

    /** Routes a hand-built value-class [KClassDecl] through the real `KModule.map()` mapper, finds the
     *  resulting [RuntimeBackingSpec.ValueClass] spec, and renders its one accessor's own forwarder
     *  descriptor. */
    data class KotlinValueClass(
        val packageName: String,
        val simpleName: String,
        val paramName: String,
        val paramType: KTypeRef,
        override val description: String?,
    ) : RuntimeBackingSpecFixtureSpec

    /** Builds a [Scala3SourceUnit] directly (bypassing the mapper), finds the resulting
     *  [RuntimeBackingSpec.ModuleFacade] spec, and renders the named suspend forwarder's own fields. */
    data class SuspendForwarder(
        val objectPackageName: String,
        val objectSimpleName: String,
        val jvmFacadeInternalName: String,
        val methodName: String,
        val returnType: Scala3TypeRef,
        val params: List<Pair<String, Scala3TypeRef>>,
        val continuationType: Scala3TypeRef,
        val directBridgeReturn: Boolean,
        val directBridgeParamIndices: Set<Int>,
        override val description: String?,
    ) : RuntimeBackingSpecFixtureSpec

    companion object {
        /** Parses a fixture folder's `setup.properties`. Required: `pipeline`
         *  (`kotlin-value-class`/`suspend-forwarder`, case-insensitive) plus that pipeline's own required
         *  keys -- see `runtimeBackingSpecFixtures/README.md`. */
        fun parse(setupFile: Path): RuntimeBackingSpecFixtureSpec {
            val props = Properties()
            Files.newBufferedReader(setupFile).use(props::load)

            fun require(key: String): String = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")
            val description = props.getProperty("description")?.trim()?.ifBlank { null }

            return when (val pipeline = require("pipeline").lowercase()) {
                "kotlin-value-class" -> {
                    val (paramName, paramType) = splitPair(
                        setupFile,
                        require("primaryConstructorParam"),
                        "primaryConstructorParam",
                    )
                    KotlinValueClass(
                        packageName = require("packageName"),
                        simpleName = require("simpleName"),
                        paramName = paramName,
                        paramType = parseKTypeRef(paramType),
                        description = description,
                    )
                }

                "suspend-forwarder" -> {
                    val params = props
                        .getProperty("params")
                        ?.trim()
                        ?.ifBlank { null }
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.map { entry -> splitPair(setupFile, entry, "params entry") }
                        ?.map { (n, t) -> n to parseScala3TypeRef(t) }
                        .orEmpty()
                    SuspendForwarder(
                        objectPackageName = require("objectPackageName"),
                        objectSimpleName = require("objectSimpleName"),
                        jvmFacadeInternalName = require("jvmFacadeInternalName"),
                        methodName = require("methodName"),
                        returnType = parseScala3TypeRef(require("returnType")),
                        params = params,
                        continuationType = parseScala3TypeRef(require("continuationType")),
                        directBridgeReturn = props.getProperty("directBridgeReturn")?.trim()?.toBoolean() ?: false,
                        directBridgeParamIndices = props
                            .getProperty("directBridgeParamIndices")
                            ?.trim()
                            ?.ifBlank { null }
                            ?.split(",")
                            ?.map { it.trim().toInt() }
                            ?.toSet()
                            .orEmpty(),
                        description = description,
                    )
                }

                else -> {
                    error("$setupFile's pipeline must be kotlin-value-class|suspend-forwarder, got '$pipeline'")
                }
            }
        }

        private fun splitPair(
            setupFile: Path,
            raw: String,
            keyLabel: String
        ): Pair<String, String> {
            val idx = raw.indexOf(':')
            check(idx > 0) { "$setupFile's $keyLabel '$raw' must be 'name:type'" }
            return raw.substring(0, idx).trim() to raw.substring(idx + 1).trim()
        }
    }
}

/** Parses `package.Simple` or `package.Simple<arg,arg>` (each arg the same grammar, recursively). */
private fun <T> parseTypeRefGeneric(raw: String, build: (pkg: String, simple: String, args: List<T>) -> T): T {
    val s = raw.trim()
    val lt = s.indexOf('<')
    if (lt == -1) {
        val dot = s.lastIndexOf('.')
        check(dot > 0) { "type ref '$s' must be 'package.Simple'" }
        return build(s.substring(0, dot), s.substring(dot + 1), [])
    }
    check(s.endsWith(">")) { "type ref '$s' has an unmatched '<'" }
    val base = s.substring(0, lt)
    val dot = base.lastIndexOf('.')
    check(dot > 0) { "type ref '$base' must be 'package.Simple'" }
    val args = splitTopLevelCommas(s.substring(lt + 1, s.length - 1)).map { parseTypeRefGeneric(it, build) }
    return build(base.substring(0, dot), base.substring(dot + 1), args)
}

private fun splitTopLevelCommas(s: String): List<String> {
    val parts = mutableListOf<String>()
    var depth = 0
    var start = 0
    for ((i, c) in s.withIndex()) {
        when (c) {
            '<' -> depth++

            '>' -> depth--

            ',' -> if (depth == 0) {
                parts += s.substring(start, i)
                start = i + 1
            }
        }
    }
    parts += s.substring(start)
    return parts.map { it.trim() }
}

private fun parseKTypeRef(raw: String): KTypeRef =
    parseTypeRefGeneric(raw) { pkg, simple, args -> KTypeRef(pkg, simple, typeArguments = args) }

private fun parseScala3TypeRef(raw: String): Scala3TypeRef =
    parseTypeRefGeneric(raw) { pkg, simple, args -> Scala3TypeRef(pkg, simple, typeArguments = args) }

data class RuntimeBackingSpecFixtureResult(
    val passed: Boolean,
    val failureMessage: String,
    val diagnostics: String
)

object RuntimeBackingSpecFixtureRunner {
    fun run(dir: Path): RuntimeBackingSpecFixtureResult {
        val spec = RuntimeBackingSpecFixtureSpec.parse(dir.resolve("setup.properties"))
        val expectedCheck = dir.resolve("expected.check").readText().trim()
        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }

        fun fail(message: String) = RuntimeBackingSpecFixtureResult(false, message, diagnostics.toString())

        fun pass() = RuntimeBackingSpecFixtureResult(true, "", diagnostics.toString())
        spec.description?.let { log("[${dir.name}] description: $it") }

        val actual = when (spec) {
            is RuntimeBackingSpecFixtureSpec.KotlinValueClass -> {
                val classDecl = KClassDecl(
                    packageName = spec.packageName,
                    simpleName = spec.simpleName,
                    shape = KPlainClass(isValueClass = true),
                    primaryConstructorParams = [KValueParam(spec.paramName, spec.paramType)],
                )
                val unit = KModule(
                    [KFileDecl(spec.packageName, Name("${spec.simpleName}.kt"), classes = [classDecl])],
                ).mapped()
                    .units
                    .single()
                    .unit
                val runtimeSpec = RuntimeBackingSpec
                    .allFor(
                        unit,
                    ).filterIsInstance<RuntimeBackingSpec.ValueClass>()
                    .single()
                val accessor = runtimeSpec.accessors.single()
                "descriptor: (${accessor.descriptor})L${runtimeSpec.rootInternalName};"
            }

            is RuntimeBackingSpecFixtureSpec.SuspendForwarder -> {
                val defDef = Scala3DefDef(
                    name = spec.methodName,
                    returnType = spec.returnType,
                    params = spec.params.map { (n, t) -> Scala3Param(n, t) },
                    suspendClause = SuspendClause(Scala3Param("c", Scala3TypeRef.continuation(spec.continuationType))),
                    jvmOwnerInternalName = spec.jvmFacadeInternalName,
                    jvmOwnerIsStatic = true,
                    directBridgeReturn = spec.directBridgeReturn,
                    directBridgeParamIndices = spec.directBridgeParamIndices,
                )
                val objectDef = Scala3ObjectDef(
                    packageName = spec.objectPackageName,
                    simpleName = spec.objectSimpleName,
                    isSynthetic = true,
                    methods = [defDef],
                    jvmFacadeInternalName = spec.jvmFacadeInternalName,
                )
                val unit = Scala3SourceUnit(
                    packageName = spec.objectPackageName,
                    rootName = spec.objectSimpleName,
                    objectDef = objectDef,
                )
                val runtimeSpec = RuntimeBackingSpec
                    .allFor(
                        unit,
                    ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
                    .single()
                val forwarder = runtimeSpec.facade.suspendForwarders.single { it.name == spec.methodName }
                buildString {
                    appendLine("descriptor: ${forwarder.descriptor}")
                    appendLine("hostDescriptor: ${forwarder.hostDescriptor}")
                    appendLine("directBridgeReturn: ${forwarder.directBridgeReturn}")
                    append("directBridgeParamIndices: ${forwarder.directBridgeParamIndices.sorted()}")
                }
            }
        }
        log("[${dir.name}] actual:\n$actual")
        log("[${dir.name}] expected:\n$expectedCheck")

        return if (actual.trim() != expectedCheck) {
            fail("actual output did not match expected.check.\nexpected:\n$expectedCheck\nactual:\n$actual")
        } else {
            pass()
        }
    }

    fun discover(root: Path): List<Path> {
        if (!Files.isDirectory(root)) return []
        return Files.list(root).use { stream ->
            stream
                .filter { Files.isDirectory(it) && Files.exists(it.resolve("setup.properties")) }
                .sorted(compareBy { it.name })
                .toList()
        }
    }
}
