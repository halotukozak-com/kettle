package kettle.consumer.const3

import kettle.const3.*

object Consumer {
  def run: String = s"${Cfg.DEFAULT}|${Cfg.TAG}|${Cfg(4).total()}"
}
