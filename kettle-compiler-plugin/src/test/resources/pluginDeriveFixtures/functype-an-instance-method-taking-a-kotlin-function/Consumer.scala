package kettle.consumer.functiontype

import kettle.sample.Transformer

object TransformerConsumer {
  def run: Int = new Transformer().transform(10, (x: Int) => x * 3)
}
