package kettle.consumer

import kettle.annot.Levels

@Levels
class NoLevels

object LevelsConsumer {
  def run(): String =
    "[" + classOf[NoLevels].getAnnotation(classOf[Levels]).levels.length.toString + "]"
}
