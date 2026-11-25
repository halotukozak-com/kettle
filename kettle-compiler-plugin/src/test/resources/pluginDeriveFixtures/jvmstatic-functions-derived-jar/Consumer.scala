package kettle.consumer.jvmstatic
import kettle.jvmstatic.{Registry, Holder}

object Consumer:
  def run: String = s"${Registry.twice(4)}|${Registry.first(java.util.List.of("a", "b"))}|${Registry.greet("k")}|${Registry.plain(1)}|${Holder.shared(3)}"
