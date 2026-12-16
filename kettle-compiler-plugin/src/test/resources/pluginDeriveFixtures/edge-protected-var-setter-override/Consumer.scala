package kettle.consumer.protectedvar

import kettle.sample.{Base, KotlinBase, KotlinNamed, Named}

final class VarBase extends Base {
  protected var level: Int = 100
}

final class PairBase extends Base {
  private var stored = 200
  protected def level: Int = stored
  protected def level_=(value: Int): Unit = stored = value
}

final class ScalaNamed extends Named {
  var label: String = "scala"
  var isOpen: Boolean = false
}

object Consumer {
  private def reopen(named: Named): String = {
    named.label = named.label + "!"
    named.isOpen = true
    s"${named.label} ${named.describe()}"
  }

  def run: String = {
    val bumps = List(new KotlinBase(), new VarBase(), new PairBase()).map(_.bump())
    val named = List(new KotlinNamed(), new ScalaNamed()).map(reopen)
    (bumps ++ named).mkString("|")
  }
}
