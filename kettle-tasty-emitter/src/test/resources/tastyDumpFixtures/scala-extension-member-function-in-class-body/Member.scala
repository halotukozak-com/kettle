package kettle.extref

class Bar(val z: String)

class Holder(val prefix: String):
  extension (b: Bar)
    def show(): String = prefix + b.z
