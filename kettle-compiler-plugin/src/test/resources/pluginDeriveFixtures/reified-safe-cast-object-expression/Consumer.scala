package kettle.consumer.safecastobject

import kettle.sample.{Animal, Cat, Dog, instance, kindOf, kotlinDirect, labelOf}

object Consumer {
  def run: String = {
    val dogs = instance[Animal, Dog]()
    val cats = instance[Animal, Cat]()
    val rex = new Dog("rex")
    val tom = new Cat("tom")
    val fromScala = List(
      dogs.getOrModify(rex).toString,
      dogs.getOrModify(tom).toString,
      cats.getOrModify(tom).toString,
      cats.getOrModify(null).toString,
      dogs.reverseGet(rex).toString,
      kindOf[Dog]().test(rex).toString,
      kindOf[Dog]().test(tom).toString,
      labelOf[Cat]().toString
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
