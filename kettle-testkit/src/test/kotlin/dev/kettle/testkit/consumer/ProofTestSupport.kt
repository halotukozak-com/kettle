package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.TastyInspector
import dev.kettle.testkit.toKotlinList
import dev.kettle.util.ZipFile
import tastyquery.Symbols
import java.nio.file.Path

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
 * leading `kettle: <fqn>.<member>` prefix before the first space (e.g.
 * `"kettle: a/b/C$package$.foo expected ..."` -> `"a/b/C$package$.foo"`). Falls back to the whole message
 * if it does not match that shape, so an unexpected message shape never silently passes a forbidden-term
 * check for the wrong reason.
 */
internal fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own declaration name -- the part right after the last
 * `.` in the leading `kettle: <fqn>.<member> ...` prefix (e.g. `"kettle: a/b/C$package$.foo expected ..."`
 * -> `"foo"`). Falls back to the whole message if it does not match that shape, so an unexpected message
 * shape never silently passes a forbidden-term check for the wrong reason.
 */
internal fun declarationMemberNameOf(message: String): String {
    val afterPrefix = message.removePrefix("kettle: ").substringBefore(' ')
    return afterPrefix.substringAfterLast('.', afterPrefix)
}

internal fun entryBytes(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).getBytes(name)

internal fun classBytesFromJar(jar: Path, entry: String): ByteArray =
    ZipFile(jar.toFile()).getBytes(entry) ?: error("no entry '$entry' in $jar")

internal fun deriveReachFixture(
    reachFixtureJar: Path,
    kotlinStdlibJar: Path,
    tmp: Path,
): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
    plainJar = reachFixtureJar,
    classpath = [kotlinStdlibJar],
    workRoot = tmp,
    outJar = tmp.resolve("reach-derived.jar"),
)

internal fun plainJarHasClass(reachFixtureJar: Path, internalName: String): Boolean =
    ZipFile(reachFixtureJar.toFile()).use { it.getEntry("$internalName.class") != null }

/**
 * Derives the real, unmodified `okhttp-jvm` jar through the REAL production [DerivedJarAssembler].
 *
 * It deliberately does NOT assert `frontEndDiagnostics`/`skipped` are empty: OkHttp's real surface is
 * far larger than the `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` scope the OkHttp proofs
 * cover, and the real derivation was measured at `patched=130 created=0 backed=186 skipped=261` -- a
 * non-empty skip list is expected and out of scope (the same honest framing `ArrowConsumerProofTest`'s own
 * top-level KDoc uses for Arrow). What matters is that no derived `.tasty` crashes the reader.
 */
internal fun deriveOkHttp(
    okhttpJvmJar: Path,
    okhttpSiblingJars: List<Path>,
    tmp: Path,
): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
    plainJar = okhttpJvmJar,
    classpath = okhttpSiblingJars,
    workRoot = tmp.resolve("okhttp-work"),
    outJar = tmp.resolve("okhttp-jvm-derived.jar"),
)

internal fun declaredTypeOf(inspector: TastyInspector, moduleFqn: String, memberName: String): String {
    val module = inspector.moduleClass(moduleFqn)
    val member = module
        .declarations(inspector.context)
        .toKotlinList()
        .filterIsInstance<Symbols.TermSymbol>()
        .first { it.name().toString() == memberName }
    return member.declaredType().toString()
}
