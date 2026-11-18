package kettle.consumer

import kettle.annot.Marker

@Marker
class MarkedFromScala

object MarkerConsumer {
  def run(): String =
    classOf[MarkedFromScala].isAnnotationPresent(classOf[Marker]).toString + "|" +
      classOf[kettle.annot.KotlinTagged].isAnnotationPresent(classOf[Marker]).toString
}
