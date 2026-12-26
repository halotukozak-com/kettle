package kettle.consumer.defaultclashsametyped

import kettle.sample.layout
import kotlin.jvm.functions.Function1

object Consumer:
  private def cell: Function1[Int, String] = n => "n" + n

  def run: String =
    val full = layout(7, 8, 9, cell)
    val positional = layout(7, 8, cell = cell)
    val named = layout(padding = 4, cell = cell)
    val spacing = layout(spacing = 3, cell = cell)
    List(full, positional, named, spacing).mkString("\n")
