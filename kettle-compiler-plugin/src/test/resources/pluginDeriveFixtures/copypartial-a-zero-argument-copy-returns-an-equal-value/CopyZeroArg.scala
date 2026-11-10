package kettle.consumer.copies

object CopyZeroArg:
  def run: String =
    val p = kettle.sample.Person("ann", 30)
    val q = p.copy()
    q.name + ":" + q.age + "|" + (p == q).toString
