package kettle.consumer.mangledsetter

import kettle.sample.{grow, kotlinProps, Base, Meters, Props}

final class ScalaProps extends Props {
  var size: Int = 1
  var height: Meters = Meters(2)
}

final class ScalaBase extends Base {
  var count: Int = 5
}

object Consumer {
  def run: String = {
    val concrete = new ScalaProps
    val viaKotlin = grow(concrete)
    val props: Props = concrete
    props.size = 7
    props.height = Meters(8)
    val kotlin = kotlinProps()
    kotlin.size = 1
    kotlin.height = Meters(2)
    List(viaKotlin, grow(props), grow(kotlin), new ScalaBase().tick()).mkString("|")
  }
}
