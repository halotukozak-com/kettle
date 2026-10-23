package kettle.consumer.kotlinlogging
import io.github.oshai.kotlinlogging.KotlinLogging
object LambdaProbe:
  def run: String =
    // Same unrelated classpath-detection crash as NamedProbe (reproduced independent of Kettle via plain
    // Java), sidestepped the same way.
    System.setProperty("kotlin-logging-to-direct", "true")
    val log1 = KotlinLogging.logger("kettle.wave2.named")
    val log2 = KotlinLogging.logger(() => ())
    log2.name + "|" + (log2.name != log1.name).toString() + "|" + (!log2.name.isBlank).toString()
