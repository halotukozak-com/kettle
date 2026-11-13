package halotukozak.kettle.coroutines

import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.io.Source
import scala.util.Using

class DispatchersTest:

  @Test
  def `Default IO and Unconfined resolve to the real dispatchers`(): Unit =
    assertEquals("Dispatchers.Default", Dispatchers.Default.toString)
    assertEquals("Dispatchers.IO", Dispatchers.IO.toString)
    assertEquals("Dispatchers.Unconfined", Dispatchers.Unconfined.toString)

  @Test
  def `Main resolves without dispatching`(): Unit =
    assertTrue(Dispatchers.Main.toString.startsWith("Dispatchers.Main"))

  @Test
  def `members are stable singletons`(): Unit =
    assertSame(Dispatchers.Default, Dispatchers.Default)
    assertSame(Dispatchers.IO, Dispatchers.IO)

  @Test
  def `derivation skipped no Dispatchers member`(): Unit =
    val lines = Using.resource(Source.fromFile(sys.props("kettle.coroutines.derivationReport"))): report =>
      report.getLines().toList
    assertFalse(lines.exists(l => l.contains("Dispatchers$.") && l.contains("skipped")))
    assertTrue(lines.exists(_.startsWith("Kettle: derived")))
