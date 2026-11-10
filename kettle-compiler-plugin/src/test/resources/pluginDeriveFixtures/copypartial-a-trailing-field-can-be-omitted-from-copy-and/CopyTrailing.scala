package kettle.consumer.copies

object CopyTrailing:
  def run: String =
    val p = kettle.sample.Person("ann", 30)
    val q = p.copy(name = "bob")
    q.name + ":" + q.age
