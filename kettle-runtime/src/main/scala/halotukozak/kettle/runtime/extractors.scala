package halotukozak.kettle.runtime

extension (companion: kotlin.Unit.type)
  def unapply(any: Any): Boolean = kotlin.Unit.asInstanceOf[AnyRef] == any.asInstanceOf[AnyRef]
