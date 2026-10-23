package kettle.ref

class Outer(val label: String):
  class Inner(val n: Int):
    def describe: String = label + ":" + n
