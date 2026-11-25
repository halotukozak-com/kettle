package kettle.consumer.safecast

import kettle.sample.{Animal, Cat, Dog, instance}

object Consumer {
  def run: String = {
    val dogs = instance[Animal, Dog]()
    val cats = instance[Animal, Cat]()
    val rex = new Dog("rex")
    val tom = new Cat("tom")
    List(
      dogs.getOrModify(rex).toString,
      dogs.getOrModify(tom).toString,
      cats.getOrModify(tom).toString,
      cats.getOrModify(null).toString,
      dogs.reverseGet(rex).toString
    ).mkString(",")
  }
}
