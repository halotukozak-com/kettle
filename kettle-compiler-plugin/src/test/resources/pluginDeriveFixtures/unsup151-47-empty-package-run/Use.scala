object Use {
  def run: String = Plain(3).twice().toString + "," + greet("x") + "," + Reg.id()
}
