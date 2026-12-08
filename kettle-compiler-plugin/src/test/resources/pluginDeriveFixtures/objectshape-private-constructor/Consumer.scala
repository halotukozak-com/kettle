package kettle.consumer.shapethree
import kettle.shapethree.*

object Consumer:
  def run: String =
    List(
      new Plain("abc").v, new Plain("abc", 2).v,
      WithCompanion.of(7).v, new WithCompanion("ab").v, new WithCompanion("xy", 5).v, WithCompanion("abc", 1).v,
      OnlyFactory.of(9).v,
      isOnlyFactory(OnlyFactory),
      Solo.tag
    ).mkString("|")
