package kettle.consumer.funiface

import kettle.sample.applyTransformer

object TopLevelFunIface {
  def run: Int = applyTransformer(5, x => x * 2)
}
