package dev.kettle.coroutines

import dev.kettle.runtime.*
import kotlinx.coroutines.flow.FlowKt
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

class FlowOperatorTest:

  @Test
  def `onEach observes each emitted value before it reaches the downstream collector`(): Unit =
    val flow: Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3))
    val seen = ListBuffer[Int]()
    val decorated: Flow[Integer] = flow.onEach(v => seen += v.intValue(): Unit)
    val received = ListBuffer[Int]()
    val future = Future.fromSuspend[Unit](decorated.collectFlow(v => received += v.intValue(): Unit))
    Await.result(future, 5.seconds)
    assertEquals(List(1, 2, 3), seen.toList)
    assertEquals(List(1, 2, 3), received.toList)

  @Test
  def `filterIsInstance's reified overload throws when forced via reflection`(): Unit =
    val flow: Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1))
    val method = classOf[FlowKt].getMethod("filterIsInstance", classOf[kotlinx.coroutines.flow.Flow[?]])
    val ex = assertThrows(classOf[java.lang.reflect.InvocationTargetException], () => method.invoke(null, flow))
    assertTrue(ex.getCause.isInstanceOf[UnsupportedOperationException])
    assertTrue(ex.getCause.getMessage.contains("reified"))
