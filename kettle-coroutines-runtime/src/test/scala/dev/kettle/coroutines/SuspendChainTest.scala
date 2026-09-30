package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import dev.kettle.runtime.*
import dev.kettle.coroutines.TestCoroutines.*
import kotlinx.coroutines.CompletableDeferredKt

import java.util.concurrent.atomic.AtomicBoolean

class SuspendChainTest:

  @Test
  def `a step whose result type differs from the block's completes with the block's value`(): Unit =
    val deferred = freshScope().async[Integer]() {
      suspendThen[Unit, Integer](delay(10)) { _ => Integer.valueOf(42) }
    }
    assertEquals(Integer.valueOf(42), awaitValue(deferred))

  @Test
  def `nested steps chain two real suspensions`(): Unit =
    val deferred = freshScope().async[Integer]() {
      suspendThen[Unit, Integer](delay(10)) { _ =>
        suspendThen[Unit, Integer](delay(10)) { _ => Integer.valueOf(42) }
      }
    }
    assertEquals(Integer.valueOf(42), awaitValue(deferred))

  @Test
  def `a step can await another bridged Deferred`(): Unit =
    val scope = freshScope()
    val inner = scope.async[Integer]() { suspendThen[Unit, Integer](delay(10)) { _ => Integer.valueOf(20) } }
    val outer = scope.async[Integer]() { suspendThen[Integer, Integer](inner.await()) { v => Integer.valueOf(v + 1) } }
    assertEquals(Integer.valueOf(21), awaitValue(outer))

  @Test
  def `a call that does not suspend runs the next step inline`(): Unit =
    val done: Deferred[Integer] = CompletableDeferredKt.CompletableDeferred(Integer.valueOf(5))
    val deferred = freshScope().async[Integer]() {
      suspendThen[Integer, Integer](done.await()) { v => Integer.valueOf(v * 2) }
    }
    assertEquals(Integer.valueOf(10), awaitValue(deferred))

  @Test
  def `a failure after a real suspension fails the Deferred`(): Unit =
    val deferred = freshScope().async[Integer]() {
      suspendThen[Unit, Integer](delay(10)) { _ => throw IllegalStateException("boom") }
    }
    val thrown = assertThrows(classOf[IllegalStateException], () => awaitValue(deferred))
    assertEquals("boom", thrown.getMessage)

  @Test
  def `launch runs code after a real suspension without a hand-built continuation`(): Unit =
    val ran = AtomicBoolean(false)
    val job = freshScope().launch() { suspendThen[Unit, Unit](delay(10)) { _ => ran.set(true) } }
    awaitCompletion(job)
    assertTrue(ran.get)
    assertFalse(job.isCancelled)
