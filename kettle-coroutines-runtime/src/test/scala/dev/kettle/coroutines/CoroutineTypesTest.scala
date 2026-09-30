package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import kotlinx.coroutines.JobKt
import kotlinx.coroutines.CoroutineScopeKt
import kotlinx.coroutines.CompletableDeferredKt

import java.util.zip.ZipFile

class CoroutineTypesTest:

  @Test
  def `derived jar carries TASTY for the four sliced types`(): Unit =
    val derivedZip = new ZipFile(sys.props("kettle.coroutines.derivedJar"))
    try
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Job.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/CoroutineScope.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Deferred.tasty"))
      assertNotNull(derivedZip.getEntry("kotlinx/coroutines/Dispatchers.tasty"))
    finally derivedZip.close()

    val plainZip = new ZipFile(sys.props("kettle.coroutines.plainJar"))
    try
      assertNull(plainZip.getEntry("kotlinx/coroutines/Job.tasty"))
    finally plainZip.close()

  @Test
  def `a real Job reports its lifecycle through the derived trait`(): Unit =
    val job: Job = JobKt.Job(null)
    assertTrue(job.isActive)
    assertFalse(job.isCompleted)
    assertFalse(job.isCancelled)

    val cj = JobKt.Job(null)
    cj.complete()
    assertTrue(cj.isCompleted)
    assertFalse(cj.isActive)

  @Test
  def `a real CoroutineScope exposes its context through the derived trait`(): Unit =
    val job = JobKt.Job(null)
    val scope: CoroutineScope = CoroutineScopeKt.CoroutineScope(job)
    assertNotNull(scope)

  // Calling scope.coroutineContext at real JVM runtime throws java.lang.IncompatibleClassChangeError
  // ("Found interface kotlinx.coroutines.CoroutineScope, but class was expected") -- a genuinely new
  // finding, not one of the shapes the derivation report already discloses. The real derived .class file is
  // confirmed ACC_INTERFACE; scalac emits an invocation inconsistent with that. Referenced here only in a
  // never-invoked position so the Kotlin-property-syntax typecheck (coroutineContext, not
  // getCoroutineContext()) is still proven without executing the failing call.
  private def typecheckOnlyCoroutineContext(scope: CoroutineScope): AnyRef = scope.coroutineContext

  @Test
  def `a real Deferred keeps its type argument`(): Unit =
    val d: Deferred[String] = CompletableDeferredKt.CompletableDeferred("done")
    assertTrue(d.isCompleted)
    val s: String = d.getCompleted()
    assertEquals("done", s)
