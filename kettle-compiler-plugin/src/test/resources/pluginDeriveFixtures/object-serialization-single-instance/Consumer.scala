package kettle.consumer.objserial
import kettle.objserial.*

object Consumer:
  def run: String =
    val holder = decodeHolder("""{"config":{},"marker":{},"label":"x"}""")
    val scalaSide = List(
      encodeConfig(),
      encodeMarker(),
      encodeHolder(Holder(Config, Marker, "x")),
      decodeConfig("{}") eq Config,
      decodeMarker("{}") eq Marker,
      holder.config eq Config,
      holder.marker eq Marker,
      holder.label,
      describeSerializers(),
    ).mkString("|")
    val matches = scalaSide == kotlinSide()
    s"$matches|$scalaSide"
