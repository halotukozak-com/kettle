package kettle.consumer.kreflect.rich

import kettle.kreflect.rich.Box
import scala.jdk.CollectionConverters.*

object RichConsumer {
  private def boxClass: kotlin.reflect.KClass[Box] = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Box])

  def light: String = {
    val k = boxClass
    k.getSimpleName + "|" + k.isInstance(new Box(2))
  }

  def rich: String = {
    val k = boxClass
    val members = k.getMembers.asScala.toList
    val names = members.map(_.getName).sorted.mkString(",")
    val triple = members.find(_.getName == "triple").get
    val box = new Box(5)
    val called = triple.call(box)
    val calledBy = triple.callBy(java.util.Map.of[kotlin.reflect.KParameter, AnyRef](triple.getParameters.get(0), box))
    names + "|" + triple.getParameters.size + "|" + triple.getReturnType + "|" + called + "|" + calledBy
  }

  def richAndLight: String = rich + "#" + light
}
