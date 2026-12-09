package kettle.consumer.companionmembers
import kettle.companionmembers.*

object Consumer:
  def run: String =
    val before = s"${Config.level}${Config.fixed}"
    Config.level = 7
    s"$before|${Config.level}|${Calc + 1}|${Calc(1)}|${Calc(1, 2)}"
