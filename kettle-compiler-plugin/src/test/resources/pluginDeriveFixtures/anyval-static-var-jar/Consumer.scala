package kettle.consumer.anyvalstaticvar

import kettle.anyvalstaticvar.*

object Consumer:
  def run: String =
    cursor = Tag("moved")
    Registry.main = Tag("object-moved")
    Shelf.last = Slot(5)
    val scala = List(cursor.name, Registry.main.name, Shelf.last.index).mkString("/")
    List(scala, viaKotlin(), cursor.name, Registry.main.name, Shelf.last.index).mkString("|")
