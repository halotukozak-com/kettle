package kettle.overloads1

@JvmOverloads
fun greet(name: String, loud: Boolean = false, tag: String = "x"): String =
    (if (loud) name.uppercase() else name) + "/" + tag
