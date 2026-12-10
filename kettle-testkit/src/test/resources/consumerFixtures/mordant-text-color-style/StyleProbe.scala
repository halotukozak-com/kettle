package kettle.consumer.mordant

import com.github.ajalt.mordant.rendering.TextColors

object StyleProbe:
  def run: String =
    val styled = TextColors.red.invoke("hi")
    s"${styled.contains("hi")}|${styled.length}"
