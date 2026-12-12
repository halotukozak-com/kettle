package halotukozak.kettle.coroutines

import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation
import kotlinx.coroutines.flow.{Flow, FlowKt}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*

class CollectionConvertersDerivedJarTest:

  @Test
  def `a Scala List converts with asJava to a java List the derived API accepts and the result converts back with asScala`()
    : Unit =
    val flow: Flow[Int] = FlowKt.asFlow(List(1, 2, 3).asJava)
    val collected = Await.result(
      Future.fromSuspend[java.util.List[? <: Int]](
        FlowKt
          .toList(flow, new java.util.ArrayList[Int](), summon[Continuation[java.util.List[? <: Int]]])
          .asInstanceOf[java.util.List[? <: Int] | CoroutineSuspended],
      ),
      5.seconds,
    )
    assertEquals(List(1, 2, 3), collected.asScala.toList)
