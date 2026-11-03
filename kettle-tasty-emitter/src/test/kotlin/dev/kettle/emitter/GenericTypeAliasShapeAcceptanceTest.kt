package dev.kettle.emitter

import dev.kettle.emitter.classfile.JvmDescriptors
import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.testkit.toKotlinList
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tastyquery.Symbols
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Closes the loop `GenericTypeAliasGroundTruthTest` opened: a Kettle-pickled GENERIC top-level alias
 * declaration, plus a name-based reference to it (same-package and cross-package), resolve from a real
 * Scala 3 consumer under `-Werror`, with JVM erasure always going through the alias's own expansion.
 */
class GenericTypeAliasShapeAcceptanceTest {
    @Test
    fun `a Kettle-emitted generic type alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([ATOMICS_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer1

            def take(r: kettle.emitted.AtomicRef[String]): String = r.get()
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C1.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac could not resolve the emitted generic type alias:\n" + ok.output)
    }

    @Test
    fun `a same-package name-based reference to a generic alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([ATOMICS_UNIT, USE_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer2

            object C2:
              def get(): kettle.emitted.AtomicRef[String] = kettle.emitted.newRef("a")
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C2.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac could not resolve the same-package generic-alias reference:\n" + ok.output)
    }

    @Test
    fun `a cross-package name-based reference to a generic alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([ATOMICS_UNIT, OTHER_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer3

            object C3:
              def get(): kettle.emitted.AtomicRef[String] = kettle.emitted.other.otherRef("x")
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C3.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac could not resolve the cross-package generic-alias reference:\n" + ok.output)
    }

    @Test
    fun `a same-package name-based reference to a monomorphic alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([ATOMICS_UNIT, USE_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer4

            object C4:
              def get(): kettle.emitted.Lock = kettle.emitted.newLock()
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C4.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac could not resolve the alias-named monomorphic-alias reference:\n" + ok.output)
    }

    @Test
    fun `an alias reference erases through its expansion, never its own name`() {
        assertEquals(
            Name("Ljava/util/concurrent/atomic/AtomicReference;"),
            JvmDescriptors.descriptorOf(GENERIC_ALIAS_REF),
            "an alias-named ref must erase through its expansion",
        )
        assertEquals(
            Name("(Ljava/lang/Object;)Ljava/util/concurrent/atomic/AtomicReference;"),
            JvmDescriptors.methodDescriptor([Scala3TypeRef.typeParam(Name("T"))], GENERIC_ALIAS_REF),
        )
    }

    @Test
    fun `the emitted generic alias is really read back, preserving its own name, not silently expanded`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([ATOMICS_UNIT, USE_UNIT], tmp.resolve("dep"))
        val inspector = TastyInspector.open(listOf(dep, kotlinStdlibJar) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass($$"kettle.emitted.Use$package")
        assertTrue(
            inspector.declaredNames(module).contains("newRef"),
            "module declarations were: " + inspector.declaredNames(module),
        )

        val newRef = module.declarations(inspector.context).toKotlinList()
            .filterIsInstance<Symbols.TermSymbol>()
            .first { it.name().toString() == "newRef" }
        val declaredType = newRef.declaredType().toString()
        assertTrue(
            declaredType.contains("AtomicRef"),
            "newRef's declared type must still name the alias, not just its expansion: $declaredType",
        )
    }

    companion {
        val PKG = Name("kettle.emitted")

        val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )

        /** `java.util.concurrent.atomic.AtomicReference[T]`, the generic alias's own target. */
        val ATOMIC_REFERENCE_OF_T = Scala3TypeRef(
            Name("java.util.concurrent.atomic"),
            Name("AtomicReference"),
            typeArguments = [Scala3TypeRef.typeParam(Name("T"))],
        )

        /** `java.util.concurrent.locks.ReentrantLock`, the monomorphic alias's own target. */
        val REENTRANT_LOCK = Scala3TypeRef(Name("java.util.concurrent.locks"), Name("ReentrantLock"))

        /** `type AtomicRef[T] = java.util.concurrent.atomic.AtomicReference[T]`, declared in `Atomics$package`. */
        val ATOMIC_REF_ALIAS = Scala3TypeAlias(Name("AtomicRef"), ATOMIC_REFERENCE_OF_T, typeParams = ["T"])

        /** `type Lock = java.util.concurrent.locks.ReentrantLock`, declared alongside [ATOMIC_REF_ALIAS]. */
        val LOCK_ALIAS = Scala3TypeAlias(Name("Lock"), REENTRANT_LOCK)

        val ATOMICS_UNIT = Scala3SourceUnit(
            packageName = PKG,
            rootName = Name($$"Atomics$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = Name($$"Atomics$package"),
                isSynthetic = true,
                typeAliases = [ATOMIC_REF_ALIAS, LOCK_ALIAS],
            ),
        )

        /** A same-package (`Atomics$package`), generic, name-based reference to `AtomicRef[T]`. */
        val GENERIC_ALIAS_REF = Scala3TypeRef(
            PKG,
            Name("AtomicRef"),
            typeArguments = [Scala3TypeRef.typeParam(Name("T"))],
            aliasExpansion = ATOMIC_REFERENCE_OF_T,
            aliasModule = $$"Atomics$package",
        )

        /** A same-package, monomorphic, alias-named reference to `Lock`. */
        val MONO_ALIAS_REF = Scala3TypeRef(
            PKG,
            Name("Lock"),
            aliasExpansion = REENTRANT_LOCK,
            aliasModule = $$"Atomics$package",
        )

        /** A cross-package generic reference to `AtomicRef[T]` -- no `$package` module mention. */
        val CROSS_PACKAGE_ALIAS_REF = Scala3TypeRef(
            PKG,
            Name("AtomicRef"),
            typeArguments = [Scala3TypeRef.typeParam(Name("T"))],
            aliasExpansion = ATOMIC_REFERENCE_OF_T,
        )

        val NEW_REF_DEF = Scala3DefDef(
            name = Name("newRef"),
            returnType = GENERIC_ALIAS_REF,
            typeParams = [Scala3TypeParam(Name("T"))],
            params = [Scala3Param(Name("initial"), Scala3TypeRef.typeParam(Name("T")))],
        )

        val NEW_LOCK_DEF = Scala3DefDef(
            name = Name("newLock"),
            returnType = MONO_ALIAS_REF,
            params = [],
        )

        val USE_UNIT = Scala3SourceUnit(
            packageName = PKG,
            rootName = Name($$"Use$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = Name($$"Use$package"),
                isSynthetic = true,
                methods = [NEW_REF_DEF, NEW_LOCK_DEF],
            ),
        )

        val OTHER_REF_DEF = Scala3DefDef(
            name = Name("otherRef"),
            returnType = CROSS_PACKAGE_ALIAS_REF,
            typeParams = [Scala3TypeParam(Name("T"))],
            params = [Scala3Param(Name("initial"), Scala3TypeRef.typeParam(Name("T")))],
        )

        val OTHER_UNIT = Scala3SourceUnit(
            packageName = Name("$PKG.other"),
            rootName = Name($$"Other$package"),
            objectDef = Scala3ObjectDef(
                packageName = Name("$PKG.other"),
                simpleName = Name($$"Other$package"),
                isSynthetic = true,
                methods = [OTHER_REF_DEF],
            ),
        )
    }
}
