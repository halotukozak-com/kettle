package spike

class Outer {
    object Registry { fun tag(): String = "reg" }
    enum class Mode { A, B }
}
