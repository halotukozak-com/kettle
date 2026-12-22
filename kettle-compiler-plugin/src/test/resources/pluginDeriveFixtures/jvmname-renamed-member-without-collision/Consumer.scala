package kettle.consumer.jvmnamemember

import kettle.sample.*

object Consumer:
  def run: String =
    val key = new Key[Integer](5)
    val classOps = new ClassOps
    import classOps.*
    (key less Integer.valueOf(9)).text
