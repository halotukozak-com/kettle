package kettle.other

def otherRef(): kettle.ref.AtomicRef[String] = new java.util.concurrent.atomic.AtomicReference[String]("x")
