package kettle.consumer.internalvis

import kettle.sample.InternalWidget

object TouchInternalClass {
  def run: Int = new InternalWidget(5).x
}
