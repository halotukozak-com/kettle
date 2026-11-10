package kettle.consumer.abstractdefaults
import kettle.sample.{Svc, SvcImpl, Base, BaseImpl}

object Consumer:
  def run: String =
    val svcImpl = new SvcImpl()
    val svcRef: Svc = new SvcImpl()
    val baseImpl = new BaseImpl()
    val baseRef: Base = new BaseImpl()
    List(
      svcImpl.bar(),
      svcRef.bar(),
      svcImpl.two("a"),
      baseImpl.baz().toString,
      baseRef.baz().toString,
      svcImpl.bar(9),
    ).mkString("|")
