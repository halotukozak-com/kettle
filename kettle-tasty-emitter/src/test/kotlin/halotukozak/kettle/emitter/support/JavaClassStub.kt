package halotukozak.kettle.emitter.support

import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path
import javax.tools.ToolProvider

object JavaClassStub {
    /**
     * Compiles `package <packageName>; public class <simpleName> { public <simpleName>() {} }`
     * into [outDir] with the JDK compiler, producing a plain .class file with no TASTY attribute.
     * This is the companion class file a .tasty needs in order to be visible to scalac at all.
     */
    @IgnorableReturnValue
    fun compile(
        packageName: String,
        simpleName: String,
        outDir: Path,
    ): Path {
        val compiler = withClue("No system Java compiler available; run tests on a JDK, not a JRE") {
            ToolProvider.getSystemJavaCompiler().shouldNotBeNull()
        }
        val srcDir = Files.createTempDirectory("kettle-javastub-src")
        val pkgDir = srcDir.resolve(packageName.replace('.', '/'))
        Files.createDirectories(pkgDir)
        val srcFile = pkgDir.resolve("$simpleName.java")
        Files.writeString(
            srcFile,
            //language=java
            """
            package $packageName;
            public class $simpleName {
              public $simpleName() {}
            }

            """.trimIndent(),
        )
        Files.createDirectories(outDir)
        val exit = compiler.run(
            null,
            null,
            null,
            "-d",
            outDir.toAbsolutePath().toString(),
            srcFile.toAbsolutePath().toString(),
        )
        srcDir.toFile().deleteRecursively()
        withClue("javac failed for $packageName.$simpleName") { exit shouldEqual 0 }
        return outDir.resolve(packageName.replace('.', '/')).resolve("$simpleName.class")
    }
}
