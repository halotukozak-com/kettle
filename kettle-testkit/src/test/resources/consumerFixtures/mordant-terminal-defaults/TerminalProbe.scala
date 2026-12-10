package kettle.consumer.mordant

import com.github.ajalt.mordant.rendering.AnsiLevel
import com.github.ajalt.mordant.terminal.Terminal

object TerminalProbe:
  def run: String =
    val terminal = new Terminal(ansiLevel = AnsiLevel.NONE)
    s"${terminal.info.ansiLevel}|${terminal.tabWidth}"
