package kettle.consumer.copies

object CopyFullArity:
  def run: String =
    val p = kettle.sample.Person("ann", 30)
    val q = p.copy("cid", 9)
    q.name + ":" + q.age
