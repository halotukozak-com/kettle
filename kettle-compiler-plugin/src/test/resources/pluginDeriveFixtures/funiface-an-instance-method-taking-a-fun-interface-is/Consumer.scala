package kettle.consumer.funiface

import kettle.sample.Applier

object MemberFunIface {
  def run: Int = {
    val a = new Applier()
    a.apply(5, x => x + 100)
  }
}
