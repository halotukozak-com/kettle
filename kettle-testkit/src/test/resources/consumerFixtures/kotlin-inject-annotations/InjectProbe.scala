package kettle.consumer.kotlininject

import me.tatarka.inject.annotations.Inject

@Inject
class Greeter(val name: String)

object InjectProbe:
  def run: String = new Greeter("kettle").name
