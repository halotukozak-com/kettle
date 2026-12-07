package kettle.consumer

import kettle.sample.{current, cursor, cursor_=, first, Registry, Shelf, Slot, Tag}

object TagsUse:
  def run: String =
    val top: Tag = current
    val slot: Slot = first
    val main: Tag = Registry.main
    val last: Slot = Shelf.last
    cursor = Tag("moved")
    List(top.name, slot.index, main.name, last.index, cursor.name).mkString("|")
