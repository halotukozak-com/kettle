package kettle.consumer.jvmfieldvar
import kettle.jvmfieldvar.Settings

object Consumer:
  def run: String =
    val before = s"${Settings.level}${Settings.name}${Settings.fixed}"
    Settings.level = 5
    Settings.name = "m"
    s"$before|${Settings.level}${Settings.name}${Settings.fixed}"
