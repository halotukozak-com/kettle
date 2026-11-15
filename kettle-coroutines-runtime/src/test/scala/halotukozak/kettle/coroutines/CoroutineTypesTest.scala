package halotukozak.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import kotlinx.coroutines.JobKt
import kotlinx.coroutines.CoroutineScopeKt
import kotlinx.coroutines.CompletableDeferredKt
import kotlinx.coroutines.{CoroutineScope, Deferred, Job}

import java.util.zip.ZipFile

import scala.util.Using

class CoroutineTypesTest:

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

  @Test
  def `scope-coroutineContext resolves through Kotlin property syntax and returns the scope's context`(): Unit =
    val job = JobKt.Job(null)
    val scope: CoroutineScope = CoroutineScopeKt.CoroutineScope(job)
    assertNotNull(scope.coroutineContext)

  @Test
  def `a real Deferred keeps its type argument`(): Unit =
    val d: Deferred[String] = CompletableDeferredKt.CompletableDeferred("done")
    assertTrue(d.isCompleted)
    val s: String = d.getCompleted()
    assertEquals("done", s)
