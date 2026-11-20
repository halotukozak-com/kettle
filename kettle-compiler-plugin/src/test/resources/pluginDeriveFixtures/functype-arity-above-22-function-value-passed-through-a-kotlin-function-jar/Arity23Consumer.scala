package kettle.consumer.arity23

import kettle.sample.{adder23, sumOf23}

object Arity23Consumer:
  def run: Int = sumOf23(adder23())
