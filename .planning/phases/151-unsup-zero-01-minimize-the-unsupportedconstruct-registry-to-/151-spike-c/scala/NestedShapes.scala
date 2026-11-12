package spike

class Outer

object Outer:
  object Registry:
    def tag(): String = "reg"
  enum Mode:
    case A, B
