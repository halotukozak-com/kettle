package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import dev.kettle.runtime.*
import dev.kettle.coroutines.TestCoroutines.*
import kotlinx.coroutines.flow.FlowKt

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

class FlowCollectorTest:

  @Test
  def `a Scala FlowCollector collects a real flowOf end to end, in order`(): Unit =
    val flow: kotlinx.coroutines.flow.Flow[Integer] =
      FlowKt.flowOf(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3))
    val received = ListBuffer[Integer]()
    val future = Future.fromSuspend[Unit] { flow.collectFlow(v => { received += v; () }) }
    Await.result(future, 5.seconds)
    assertEquals(List(1, 2, 3), received.toList.map(_.intValue()))

  @Test
  def `collecting an empty flow completes with zero emissions`(): Unit =
    val flow: kotlinx.coroutines.flow.Flow[Integer] = FlowKt.emptyFlow()
    val received = ListBuffer[Integer]()
    val future = Future.fromSuspend[Unit] { flow.collectFlow(v => { received += v; () }) }
    Await.result(future, 5.seconds)
    assertTrue(received.isEmpty)

  @Test
  def `a FlowCollector body that itself suspends collects every value in order`(): Unit =
    val flow: kotlinx.coroutines.flow.Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1), Integer.valueOf(2))
    val received = ListBuffer[Integer]()
    val future = Future.fromSuspend[Unit] {
      flow.collectFlow(v => suspendThen[Unit, Unit](delay(10)) { _ => received += v; () })
    }
    Await.result(future, 5.seconds)
    assertEquals(List(1, 2), received.toList.map(_.intValue()))

  @Test
  def `a failure inside a suspending emit body fails the collecting future`(): Unit =
    val flow: kotlinx.coroutines.flow.Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1))
    val future = Future.fromSuspend[Unit] {
      flow.collectFlow(_ => suspendThen[Unit, Unit](delay(10)) { _ => throw IllegalStateException("boom") })
    }
    val thrown = assertThrows(classOf[IllegalStateException], () => Await.result(future, 5.seconds))
    assertEquals("boom", thrown.getMessage)
