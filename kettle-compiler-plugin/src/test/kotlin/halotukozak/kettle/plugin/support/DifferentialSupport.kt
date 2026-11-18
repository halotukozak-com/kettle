package halotukozak.kettle.plugin.support

import halotukozak.kettle.metadata.MetadataExtractionResult
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.util.NES
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import java.nio.file.Files
import java.nio.file.Path

class DifferentialCompilation(val oracle: KModule, val metadata: MetadataExtractionResult,)

/**
 * Compiles every `.kt` under [fixtureSrcDir] once through the shipped IR-plugin path (the oracle) and points the
 * metadata front-end at that same compile's `.class` output directory. Kettle's own `.tasty`/sidecar artifacts
 * go to a separate output directory so the metadata front-end sees a clean, plain `.class` directory.
 */
fun compileDifferentialFixture(
    fixtureSrcDir: Path,
    fixtureLabel: String,
    tmp: Path
): DifferentialCompilation {
    val kotlinStdlibJar = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )
    val files = Files.walk(fixtureSrcDir).use { stream ->
        stream.filter { it.toString().endsWith(".kt") }.sorted().toList()
    }
    val result = KettleCompilation.compileFiles(files, outputDir = tmp.resolve("kettle-out").toFile())
    withClue("$fixtureLabel compilation failed") { result.shouldCompile() }
    return DifferentialCompilation(
        oracle = result.extractedModules.single(),
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [kotlinStdlibJar]),
    )
}

fun assertClassesEqual(
    oracle: KModule,
    metadataModule: KModule,
    simpleName: String
) {
    val expected = normalizeStandaloneClass(classIn(oracle, simpleName))
    val actual = normalizeStandaloneClass(classIn(metadataModule, simpleName))
    withClue("class $simpleName diverges between the IR oracle and the metadata path") { actual shouldEqual expected }
}

/** Depth-first search across every file's top-level classes AND their nested/companion classes. */
fun classIn(module: KModule, simpleName: String): KClassDecl {
    val search = DeepRecursiveFunction<List<KClassDecl>, KClassDecl?> { classes ->
        for (c in classes) {
            if (c.simpleName == NES(simpleName)) return@DeepRecursiveFunction c
            callRecursive(c.nested)?.let { return@DeepRecursiveFunction it }
        }
        return@DeepRecursiveFunction null
    }
    for (file in module.files) {
        search(file.classes)?.let { return it }
    }
    fail("class $simpleName not found in module (files: ${module.files.map { it.fileName }})")
}

/** Normalizes a single extracted class by wrapping it in a throwaway one-class [KModule] and reusing the
 * PUBLIC [KModuleNormalizer.normalize] entry point -- keeps callers from reaching into that object's
 * private per-class helper. */
fun normalizeStandaloneClass(c: KClassDecl): KClassDecl = KModuleNormalizer
    .normalize(KModule(files = [KFileDecl(packageName = NES("x"), fileName = NES("x.kt"), classes = [c])]))
    .files
    .single()
    .classes
    .single()

fun renameFunction(
    module: KModule,
    packageName: String,
    fileName: String,
    className: String,
    oldName: String,
    newName: String,
): KModule = module.copy(
    files = module.files.map { f ->
        if (f.packageName == NES(packageName) && f.fileName == NES(fileName)) {
            f.copy(
                classes = f.classes.map { c ->
                    if (c.simpleName == NES(className)) {
                        c.copy(
                            functions = c.functions.map { fn ->
                                if (fn.name == NES(oldName)) fn.copy(name = NES(newName)) else fn
                            },
                        )
                    } else {
                        c
                    }
                },
            )
        } else {
            f
        }
    },
)
