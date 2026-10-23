package kettle.consumer.kotlinlogging
import io.github.oshai.kotlinlogging.KotlinLogging
object NamedProbe:
  def run: String =
    // This probe's resolved classpath carries zero SLF4J/Logback/JUL provider (the library bundles all
    // three bridge adapters inside its own jar, and its own auto-detection logic probes for THOSE bundled
    // classes rather than the real provider, so it mis-selects Slf4jLoggerFactory and crashes with a
    // NoClassDefFoundError -- reproduced independent of Kettle via a plain Java call against the same two
    // jars with zero Scala/Kettle involvement). The library's own documented `kotlin-logging-to-direct`
    // system property forces its in-scope, no-backend fallback before any KotlinLogging call -- a plain
    // java.lang.System call, never touching anything Kettle derives.
    System.setProperty("kotlin-logging-to-direct", "true")
    val log = KotlinLogging.logger("kettle.wave2.named")
    log.name + "|" + (!log.name.isBlank).toString() + "|" + log.isInfoEnabled(null).toString()
