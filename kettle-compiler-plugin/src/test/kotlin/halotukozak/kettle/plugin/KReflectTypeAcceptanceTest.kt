package halotukozak.kettle.plugin

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.plugin.support.compilePlainFixtureJar
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Kotlin reflection-typed members (KFunctionN, KPropertyN, KMutablePropertyN, KClass, KCallable) of a
 * Kettle-derived class resolve, compile and execute from Scala 3 on both the IR-plugin and metadata paths;
 * those runs live in the `kreflecttype-*` fixture folders. What stays here is the metadata-path derive
 * channels the fixture runner has no key for.
 */
class KReflectTypeAcceptanceTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    private fun fixtureSource(folder: String, fileName: String): String {
        val resource = "pluginDeriveFixtures/$folder/$fileName"
        val url = withClue({ "fixture resource $resource not found on the test classpath" }) {
            KReflectTypeAcceptanceTest::class.java.classLoader
                .getResource(resource)
                .shouldNotBeNull()
        }
        return url.readText()
    }

    private fun assertDerivesCleanly(
        tmp: Path,
        folder: String,
        fileName: String
    ) {
        val plainJar = compilePlainFixtureJar(tmp, fileName, fixtureSource(folder, fileName))
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [kotlinStdlibJar],
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("derived.jar"),
        )
        derived.skipped.shouldBeEmpty()
        derived.frontEndDiagnostics.shouldBeEmpty()
        derived.mapperUnsupported.shouldBeEmpty()
    }

    @Test
    fun `the KFunction fixture derives with no front-end diagnostics and no mapper-unsupported entries`(
        @TempDir tmp: Path,
    ) {
        assertDerivesCleanly(tmp, "kreflecttype-kfunction0-kfunction1-and-kfunction2-typed-2", "ReflectFn.kt")
    }

    @Test
    fun `the KProperty fixture derives with no front-end diagnostics and no mapper-unsupported entries`(
        @TempDir tmp: Path,
    ) {
        assertDerivesCleanly(tmp, "kreflecttype-kproperty-kmutableproperty-kclass-and-kcallable-2", "ReflectProp.kt")
    }
}
