object Use {
  def label(s: Shape): String = s match {
    case c: Circle => "circle" + c.radius
  }

  def run: String = label(Shapes.circle()) + "," + Pt(1, 2).x + "," + (Shapes.color() == Color.GREEN)
}
