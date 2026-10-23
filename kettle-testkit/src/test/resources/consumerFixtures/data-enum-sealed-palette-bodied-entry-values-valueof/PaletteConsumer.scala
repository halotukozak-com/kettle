package kettle.consumer
import kettle.dataenum.Palette
object PaletteConsumer {
  def run(): Int = Palette.values.length + Palette.valueOf("GREEN").ordinal
}
