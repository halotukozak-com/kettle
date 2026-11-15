package kettle.consumer.abstractdefaults
import kettle.sample.{Svc, Greeting}

object ScalaImplementorCheck:
  def runSvc: String = new Svc:
    def bar(x: Int) = "scala:" + x
    def two(a: String, b: Int) = a + b
  .bar()
  def runGreeting: String = (new Greeting {}).hello()
