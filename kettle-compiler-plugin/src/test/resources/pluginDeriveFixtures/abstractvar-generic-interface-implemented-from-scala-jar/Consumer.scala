package kettle.consumer.absvargeneric

import kettle.sample.*

final class StringCell extends KotlinCell[String]("a")

final class IdCell extends KotlinCell[Id](Id(1))

final class AbstractStringCell extends AbstractCell[String]:
  var value: String = "x"

final class AbstractIdCell extends AbstractCell[Id]:
  var value: Id = Id(5)

object Consumer:
  def run: String =
    val cell = new StringCell
    val previous = swap(cell, "b")
    val asCell: Cell[String] = cell
    asCell.value = "c"
    val ids = new IdCell
    swap(ids, Id(2))
    val abstractCell = new AbstractStringCell
    val abstractPrevious = swapAbstract(abstractCell, "y")
    val abstractIds = new AbstractIdCell
    swapAbstract(abstractIds, Id(6))
    s"$previous ${cell.value} ${ids.value.raw} $abstractPrevious ${abstractCell.value} ${abstractIds.value.raw}"
