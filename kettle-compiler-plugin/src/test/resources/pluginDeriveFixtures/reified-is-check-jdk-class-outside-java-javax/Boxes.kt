package kettle.sample.boxes

import org.w3c.dom.Node

class Box(val item: Any?)

inline fun <reified T> holds(box: Box): Boolean = box.item !is Node && box.item is T

fun greet(name: String): String = "hello " + name
