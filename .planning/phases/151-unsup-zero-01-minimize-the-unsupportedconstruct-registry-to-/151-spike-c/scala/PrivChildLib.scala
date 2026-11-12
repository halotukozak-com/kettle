package spike

sealed trait S

object S:
  class Pub extends S
  private class Priv extends S
  def make(n: Int): S = if n > 0 then Pub() else Priv()

class Top extends S
private class PrivTop extends S
