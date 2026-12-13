package kettle.consumer.settings

import com.russhwolf.settings.PropertiesSettings

object SettingsProbe:
  def run: String =
    val settings = PropertiesSettings(java.util.Properties())
    settings.putString("name", "kettle")
    settings.putInt("cups", 3)
    s"${settings.getString("name", "none")} ${settings.getInt("cups", 0)} ${settings.size}"
