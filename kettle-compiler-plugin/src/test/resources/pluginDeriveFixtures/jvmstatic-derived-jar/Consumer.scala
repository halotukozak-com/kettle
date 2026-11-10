package kettle.consumer.jvmstatic
import kettle.jvmstatic.{Registry, Holder}

object Consumer:
  def run: String = s"${Registry.answer}|${Registry.greeting}|${Registry.plain}|${Holder.shared}"
