package kettle.consumer.copies

object CopyLeading:
  def run: String =
    val p = kettle.sample.Person("ann", 30)
    val q = p.copy(age = 31)
    q.name + ":" + q.age
