package kettle.consumer.nonce

import kettle.sample.*

object NonceUse:
  def run: String =
    List(
      new NonceManager(Key("a")).describe(),
      new NonceManager(Key("b"), "X").describe(),
      new NonceManager(Key("c"), "Y", 5L).describe()
    ).mkString("|")
