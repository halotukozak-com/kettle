package kettle.consumer

object ConstructRun {
  def run: Int = new kettle.sample.Pick[kettle.sample.Person](new kettle.sample.Person("a", 1), new kettle.sample.Person("b", 2)).total()
}
