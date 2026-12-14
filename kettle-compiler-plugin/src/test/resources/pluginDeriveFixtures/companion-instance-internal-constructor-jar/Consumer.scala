package kettle.consumer.cell

import kettle.sample.*

object Consumer:
  def run: String =
    val companion: Cell.Companion = Cell
    List(Cell(1).peek(), Cell[String]("a").peek(), new Cell(2).peek(), companion.of(3).peek()).mkString(",")
