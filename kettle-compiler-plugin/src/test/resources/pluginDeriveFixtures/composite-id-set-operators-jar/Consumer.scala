package kettle.consumer.compositeid

import kettle.sample.*

object Consumer:
  def run: String =
    val id = new CompositeId
    val col = new Column[EntityID[Integer]]("c")
    id.set(col, new EntityID[Integer](Integer.valueOf(2)))
    id.update(col, new EntityID[Integer](Integer.valueOf(3)))
    id(col) = new EntityID[Integer](Integer.valueOf(4))
    id.values.toArray.mkString("|")
