package kettle.consumer.getterjvmname

import kettle.sample.*

object Consumer:
  def run: String =
    val digest = new Digest(21)
    val wrapper = new Wrapper(digest) {}
    val holder = new Holder
    s"${digest.hash}:${digest.size}:${wrapper.delegate.seed}:${holder.part.compareTo(1)}"
