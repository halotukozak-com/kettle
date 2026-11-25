package kettle.consumer.propgetterclash
import kettle.sample.Cell

object UseCell {
  def run: String = {
    val cell = Cell(10)
    val property: Int = cell.value
    val function: Int = cell.value()
    property.toString + ":" + function.toString
  }
}
