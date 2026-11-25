package kettle.sample

class Item(val label: String)

val Item.shout: String
    get() = label.uppercase() + "!"
