package kettle.consumer.delegation
import kettle.sample.{Backing, Store}

object DelegatedVar {
  def run: String = {
    val s = new Store(new Backing())
    val before = s.cursor
    s.cursor = 9
    before.toString + "->" + s.cursor.toString
  }
}
