package kettle.consumer.omissions

import kettle.sample.*
import kotlin.jvm.functions.Function0
import kotlin.jvm.functions.Function1

object OmissionConsumer:
  private def text(s: String): Function0[String] = new Function0[String]:
    def invoke(): String = s

  private def mapping(suffix: String): Function1[String, String] = new Function1[String, String]:
    def invoke(item: String): String = item + suffix

  def run: String =
    val items = java.util.List.of("a", "b")
    val positional = tag(5, block = text("x"))
    val named = tag(second = 7, block = text("y"))
    val both = tag(block = text("z"))
    val first = joinAll(items, "-", transform = mapping("!"))
    val post = joinAll(items, postfix = ">", transform = mapping("!"))
    val pre = joinAll(items, prefix = "<", transform = mapping("?"))
    val member = Printer("p").line(indent = 3, text = text("t"))
    val memberPositional = Printer("p").line(4, text = text("t"))
    val numbers = java.util.List.of("1", "2", "3", "4")
    val ext = numbers.pick(until = 2, render = mapping(""))
    val extFrom = numbers.pick(from = 2, render = mapping(""))
    List(positional, named, both, first, post, pre, member, memberPositional, ext, extFrom).mkString("\n")
