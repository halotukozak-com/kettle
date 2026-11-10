package kettle.kmpdefault
expect fun greet(name: String = "world"): String
expect fun sum3(a: Int, b: Int = 10, c: Int = 100): Int
expect fun middle(a: Int, b: Int = 1, c: Int): Int
expect class Greeter(prefix: String = "hi") { fun hello(name: String = "common-default"): String }
