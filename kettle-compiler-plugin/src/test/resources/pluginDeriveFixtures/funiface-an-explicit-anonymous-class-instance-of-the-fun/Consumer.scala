package kettle.consumer.funiface

import kettle.sample.{IntTransformer, applyTransformer}

object ExplicitFunIface {
  def run: Int = {
    val t = new IntTransformer {
      def transform(x: Int): Int = x - 1
    }
    applyTransformer(5, t)
  }
}
