package kettle.consumer.monoalias
object MonoAliasProbe:
  def run: String =
    val c: kettle.monoalias.Clock = kettle.monoalias.newClock()
    val l: kettle.monoalias.Lock = kettle.monoalias.newLock()
    l.lock()
    val held = l.isLocked()
    l.unlock()
    kettle.monoalias.stamp(c) + "|" + c.now() + "|" + held + "|" + l.isLocked()
