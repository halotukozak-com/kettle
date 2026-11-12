package spike

class Host(val id: Int)

object Host:
  class Plain(outer: Host, val q: Int)
  class Mid(outer: Host)
  object Mid:
    class Leaf(outer: Mid, val z: Int)
