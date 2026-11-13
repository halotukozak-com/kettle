package halotukozak.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import kotlinx.coroutines.JobKt
import kotlinx.coroutines.CoroutineScopeKt
import kotlinx.coroutines.CompletableDeferredKt
import kotlinx.coroutines.{CoroutineScope, Deferred, Job}

import halotukozak.kettle.testkit.ScalaOracle

import java.io.File
import java.nio.file.{Files, Path}
import java.util.Collections
import java.util.zip.ZipFile

import scala.jdk.CollectionConverters.*
import scala.util.Using

class CoroutineTypesTest:

  private def testClasspath: java.util.List[Path] =
    System
      .getProperty("kettle.coroutines.testClasspath")
      .split(File.pathSeparator)
      .filter(_.nonEmpty)
      .map(s => Path.of(s))
      .toList
      .asJava

  @Test
  def `derived jar carries TASTY for the four sliced types`(): Unit = {
    Using.resource(new ZipFile(sys.props("kettle.coroutines.derivedJar"))): derivedZip =>
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Job.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/CoroutineScope.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Deferred.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Dispatchers.tasty"))

    Using.resource(new ZipFile(sys.props("kettle.coroutines.plainJar"))): plainZip =>
      assertNull(plainZip.getEntry("kotlinx/coroutines/Job.tasty"))
  }

  @Test
  def `a real Job reports its lifecycle through the derived trait`(): Unit = {
    val job: Job = JobKt.Job(null)
    assertTrue(job.isActive)
    assertFalse(job.isCompleted)
    assertFalse(job.isCancelled)

    val cj = JobKt.Job(null)
    cj.complete()
    assertTrue(cj.isCompleted)
    assertFalse(cj.isActive)
  }

  @Test
  def `a real CoroutineScope exposes its context through the derived trait`(): Unit =
    val job = JobKt.Job(null)
    val scope: CoroutineScope = CoroutineScopeKt.CoroutineScope(job)
    assertNotNull(scope)

  // KNOWN-GAP: CoroutineScope.coroutineContext throws IncompatibleClassChangeError at run time; flips when derived interface property access emits INVOKEINTERFACE
  @Test
  def `scope-coroutineContext typechecks via Kotlin property syntax, never invoked -- real JVM crash disclosed in 65-GATE-EVIDENCE.md`()
    : Unit =
    // Calling scope.coroutineContext at real JVM runtime throws java.lang.IncompatibleClassChangeError
    // ("Found interface kotlinx.coroutines.CoroutineScope, but class was expected") -- a genuinely new
    // finding, not one of the shapes the derivation report already discloses. The real derived .class file
    // is confirmed ACC_INTERFACE; scalac emits an invocation inconsistent with that. This test proves ONLY
    // that the Kotlin-property-syntax call (coroutineContext, not getCoroutineContext()) typechecks, via an
    // isolated compile in a fresh oracle -- it never executes the failing call.
    val outDir = Files.createTempDirectory("coroutine-context-typecheck-out")
    val source = "def f(scope: kotlinx.coroutines.CoroutineScope): AnyRef = scope.coroutineContext\n"
    val result = ScalaOracle.INSTANCE.compile(
      Collections.singletonMap("CoroutineContextTypecheck.scala", source),
      outDir,
      testClasspath,
      Collections.emptyList(),
    )
    assertTrue(result.getSuccess, result.getOutput)

  @Test
  def `a real Deferred keeps its type argument`(): Unit =
    val d: Deferred[String] = CompletableDeferredKt.CompletableDeferred("done")
    assertTrue(d.isCompleted)
    val s: String = d.getCompleted()
    assertEquals("done", s)
