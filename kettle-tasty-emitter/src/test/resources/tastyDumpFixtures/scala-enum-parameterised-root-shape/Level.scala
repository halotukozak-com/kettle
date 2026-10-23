package kettle.ref

enum Level(val rank: Int):
  case Low extends Level(1)
  case High extends Level(2)
