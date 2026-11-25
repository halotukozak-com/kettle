package kettle.ref

object Registry {
  val label: String = "registry"
}

object Outer {
  object Inner
}

class User {
  def use(r: Registry.type, i: Outer.Inner.type): Registry.type = r
}
