package kettle.consumer.facadeclash

object FacadeClashConsumer:
  def run: Int =
    val m = new kettle.sample.resource.Marker(40)
    kettle.sample.`Res$package`.resource(m.n)
