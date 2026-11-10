package kettle.consumer

object C {
  val direct: kettle.sample.Config = new kettle.sample.Config
  val made: kettle.sample.Config = kettle.sample.Config.create()
}
