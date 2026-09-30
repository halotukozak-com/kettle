package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import kotlinx.coroutines.Dispatchers

import scala.io.Source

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
    val report = Source.fromFile(sys.props("kettle.coroutines.derivationReport"))
    val lines =
      try report.getLines().toList
      finally report.close()
    assertFalse(lines.exists(l => l.contains("Dispatchers$.") && l.contains("skipped")))
    assertTrue(lines.exists(_.startsWith("Kettle: derived")))
