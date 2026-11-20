package kettle.objecttype.lib

object Registry {
    val label: String = "registry"
}

class Outer {
    object Inner {
        val tag: String = "inner"
    }

    companion object Companion {
        val kind: String = "companion"
    }
}

class Plain
