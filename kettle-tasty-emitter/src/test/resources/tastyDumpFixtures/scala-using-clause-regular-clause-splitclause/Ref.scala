package kettle.reference

trait Logger:
  def log(msg: String): Unit

class Box(val value: Int)

def greetUsing(using logger: Logger): String = { logger.log("using"); "hello-using" }

def greetMixed(using logger: Logger)(name: String): String = { logger.log(name); "hello-" + name }

def greetUsingEmpty(using logger: Logger)(): String = { logger.log("empty"); "hello-empty" }

def greetCF: Logger ?=> String = { summon[Logger].log("cf"); "hello-cf" }
