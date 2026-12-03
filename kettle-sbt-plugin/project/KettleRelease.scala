import java.io.{ByteArrayInputStream, ByteArrayOutputStream, File}
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files

import org.bouncycastle.bcpg.{ArmoredOutputStream, HashAlgorithmTags}
import org.bouncycastle.openpgp.{PGPSecretKey, PGPSecretKeyRingCollection, PGPSignature, PGPSignatureGenerator, PGPUtil}
import org.bouncycastle.openpgp.operator.bc.{
  BcKeyFingerprintCalculator,
  BcPBESecretKeyDecryptorBuilder,
  BcPGPContentSignerBuilder,
  BcPGPDigestCalculatorProvider,
}

/** Release version and signing, read from the same names as the Gradle build. */
object KettleRelease {
  val KeyEnv = "ORG_GRADLE_PROJECT_signingInMemoryKey"
  val PasswordEnv = "ORG_GRADLE_PROJECT_signingInMemoryKeyPassword"

  private val ReleasePattern = """\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?""".r

  /** `-DreleaseVersion`, validated like the Gradle build's `-PreleaseVersion`. */
  val releaseVersion: Option[String] = sys.props.get("releaseVersion").map { version =>
    require(!version.endsWith("-SNAPSHOT"), s"releaseVersion must not be a snapshot: $version")
    require(
      ReleasePattern.pattern.matcher(version).matches,
      s"releaseVersion must be MAJOR.MINOR.PATCH[-prerelease]: $version",
    )
    version
  }

  /** Writes `<file>.asc`, an armored detached signature made with the key from the environment. */
  def sign(file: File): File = {
    val (key, password) = signingKey()
    val secretKey = signingSecretKey(key)
    val privateKey = secretKey.extractPrivateKey(
      new BcPBESecretKeyDecryptorBuilder(new BcPGPDigestCalculatorProvider).build(password.toCharArray),
    )
    val generator = new PGPSignatureGenerator(
      new BcPGPContentSignerBuilder(secretKey.getPublicKey.getAlgorithm, HashAlgorithmTags.SHA512),
      secretKey.getPublicKey,
    )
    generator.init(PGPSignature.BINARY_DOCUMENT, privateKey)
    generator.update(Files.readAllBytes(file.toPath))
    val bytes = new ByteArrayOutputStream
    val armored = new ArmoredOutputStream(bytes)
    generator.generate().encode(armored)
    armored.close()
    val signature = new File(file.getPath + ".asc")
    Files.write(signature.toPath, bytes.toByteArray)
    signature
  }

  private def signingKey(): (String, String) = {
    def env(name: String) = sys.env.get(name).filter(_.trim.nonEmpty)
    (env(KeyEnv), env(PasswordEnv)) match {
      case (Some(key), Some(password)) => (key, password)
      case (key, password) =>
        val missing = Seq(KeyEnv -> key, PasswordEnv -> password).collect { case (name, None) => name }
        sys.error(s"Signing a release needs ${missing.mkString(", ")} in the environment")
    }
  }

  private def signingSecretKey(armoredKey: String): PGPSecretKey = {
    val rings = new PGPSecretKeyRingCollection(
      PGPUtil.getDecoderStream(new ByteArrayInputStream(armoredKey.getBytes(UTF_8))),
      new BcKeyFingerprintCalculator,
    )
    val keys = for {
      ring <- iterate(rings.getKeyRings)
      key <- iterate(ring.getSecretKeys)
      if key.isSigningKey && !key.isPrivateKeyEmpty
    } yield key
    keys.headOption.getOrElse(sys.error(s"$KeyEnv holds no secret signing key"))
  }

  private def iterate[A](iterator: java.util.Iterator[A]): Vector[A] = {
    val out = Vector.newBuilder[A]
    while (iterator.hasNext) out += iterator.next()
    out.result()
  }
}
