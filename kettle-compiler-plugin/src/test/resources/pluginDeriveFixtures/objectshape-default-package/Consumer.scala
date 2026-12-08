object Consumer:
  def run: String =
    val entry = Hosting.make(5)
    List(isSolo(Solo), greetWith(Solo), Solo.count, entry.id, new Hosting.Entry(6).id, greetWith(Base.Factory), greetWith(Base)).mkString("|")
