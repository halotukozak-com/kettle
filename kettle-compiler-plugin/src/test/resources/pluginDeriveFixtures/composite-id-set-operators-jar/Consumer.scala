package kettle.consumer.compositeid

import kettle.sample.*

object Consumer:
  def run: String =
    val id = new CompositeId
    val col = new Column[EntityID[Integer]]("c")
    id.set(col, new EntityID[Integer](Integer.valueOf(2)))
    id.values.toArray.mkString("|")
