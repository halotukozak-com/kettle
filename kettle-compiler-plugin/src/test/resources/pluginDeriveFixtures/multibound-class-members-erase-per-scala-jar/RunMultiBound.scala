package kettle.consumer

import kettle.sample.*

object RunMultiBound {
  def run: String = {
    val p = new Pick[Person](new Person("ann", 3), new Person("bob", 4))
    val r = new Ranked[String]("b")
    s"${p.first.name()}|${p.second.age()}|${p.total()}|${p.swap(p.second).name()}|${r.beats("a")}|${r.held()}"
  }
}
