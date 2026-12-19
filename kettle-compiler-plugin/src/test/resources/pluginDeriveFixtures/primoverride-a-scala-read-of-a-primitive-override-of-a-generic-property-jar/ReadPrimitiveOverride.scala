package kettle.consumer.primoverride

import kettle.sample.{IntBoxImpl, IntCellImpl}

object ReadPrimitiveOverride {
  def run: String = {
    val cell = new IntCellImpl()
    new IntBoxImpl().v.toString + "," + cell.value.toString
  }
}
