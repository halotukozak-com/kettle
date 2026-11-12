package kettle.consumer

import kettle.sample.{Plain, Secret}

object Use {
  def label(p: Plain): String = p match {
    case Plain.RED => "r"
    case Plain.GREEN => "g"
  }

  def run: String =
    Secret.TWO.reveal().toString + Plain.values.map(label).mkString +
      Plain.valueOf("GREEN").ordinal.toString + Secret.ONE.ordinal.toString
}
