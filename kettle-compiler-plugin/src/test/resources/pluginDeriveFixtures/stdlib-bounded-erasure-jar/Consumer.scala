package kettle.consumer.boundederasure

import kotlin.text.*

object Consumer:
  def run: String =
    val blank = "  ".ifBlank(() => "was blank")
    val empty = "".ifEmpty(() => "was empty")
    val kept = "kept".ifEmpty(() => "unused")
    scala.List(blank, empty, kept).mkString("|")
