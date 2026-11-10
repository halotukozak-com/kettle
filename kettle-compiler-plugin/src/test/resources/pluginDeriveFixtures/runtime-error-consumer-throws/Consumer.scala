package kettle.consumer.rterr

object Consumer:
  def run: String =
    val guard = new kettle.sample.Guard(3)
    if guard.within(5) then "unreachable"
    else throw new IllegalStateException("fixture-over-limit")
