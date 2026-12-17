package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object FamilyProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindEagerSingleton(b)[List[String]](null, null, _ => List("x"))
        bindSingletonOf(b)[Option[String]](() => Some("y"), null, null, true)
    )
    val direct = di.direct
    val got: List[String] = instance(direct)[List[String]]()
    got.toString + "\n" + di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
