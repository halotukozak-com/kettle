package kettle.consumer.kmpkinds

object AnnotationKind:
  def run: String =     classOf[kettle.kmpkinds.Tagged].isAnnotationPresent(classOf[kettle.kmpkinds.MyAnno]).toString + "|" +
      classOf[kettle.kmpkinds.Untagged].isAnnotationPresent(classOf[kettle.kmpkinds.MyAnno]).toString
