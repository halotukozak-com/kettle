package kettle.consumer

import kettle.annot.Typed

@Typed(`type` = classOf[String])
class TypedString

object TypedConsumer {
  def run(): String =
    classOf[TypedString].getAnnotation(classOf[Typed]).`type`.getName
}
