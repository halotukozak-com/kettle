package kettle.consumer.settings

import com.russhwolf.settings.{PropertiesSettings, get, set}

object SettingsReifiedProbe:
  def run: String =
    val settings = PropertiesSettings(java.util.Properties())
    set[Int](settings)("cups", 3)
    String.valueOf(get[Int](settings)("cups"))
