package kettle.reference2

trait Logger:
  def log(msg: String): Unit

class Box(val value: Int)

extension (using logger: Logger)(b: Box)
  def described: Int = { logger.log("d"); b.value }
