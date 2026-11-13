package halotukozak.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.io.Source
import scala.util.Using

/**
 * SC4 re-check (not a new fix): `DispatchersTest` already exercises `actual object Dispatchers` and its own
 * `actual val`s; nothing in this module's own pre-existing coverage reaches coroutines' two `actual
 * typealias`es or its `actual fun newFixedThreadPoolContext`. This class closes exactly that gap, against the
 * real, unmodified `kotlinx-coroutines-core-jvm:1.8.0` derived jar, and proves the dotted-common-source-file
 * facade fix (the `CompletionHandler.common.kt`/`internal.Synchronized.common.kt` units) on its own real
 * consumer rather than only on the derivation report.
 */
class ExpectActualShapesTest:

  @Test
  def `actual fun newFixedThreadPoolContext returns the dispatcher its actual typealias names`(): Unit =
    val d: kotlinx.coroutines.CloseableCoroutineDispatcher =
      kotlinx.coroutines.newFixedThreadPoolContext(1, "kettle-kmp")
    try assertNotNull(d)
    finally d.close()

  @Test
  def `actual typealias to a JDK exception class is nameable`(): Unit =
    val e: kotlinx.coroutines.CancellationException = new java.util.concurrent.CancellationException("x")
    assertEquals("x", e.getMessage)

  @Test
  def `typealias declared in a dotted common source file is nameable and invocable`(): Unit =
    var seen = 0
    val h: kotlinx.coroutines.CompletionHandler = (_: Throwable) => { seen += 1 }
    h.invoke(null)
    assertEquals(1, seen)

  @Test
  def `derivation skipped no expect-actual-shaped unit`(): Unit =
    val lines = Using.resource(Source.fromFile(sys.props("kettle.coroutines.derivationReport"))): report =>
      report.getLines().toList
    assertFalse(lines.exists(_.contains("common$package")))
    val forbidden = List(
      "CompletionHandler",
      "CancellationException",
      "CloseableCoroutineDispatcher",
      "newFixedThreadPoolContext",
      "Dispatchers$.",
    )
    assertFalse(lines.exists(l => l.contains("skipped") && forbidden.exists(l.contains)))
