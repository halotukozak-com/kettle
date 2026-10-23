package kettle.ref

object meters:
  opaque type Meters = Double
  def apply(v: Double): Meters = v
  def raw(m: Meters): Double = m
  def stretch(m: Meters): Meters = m * 2.0

object MetersProbe:
  def run: Double = meters.raw(meters.stretch(meters.apply(3.0)))
