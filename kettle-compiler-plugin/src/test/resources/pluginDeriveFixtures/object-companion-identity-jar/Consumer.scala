package kettle.consumer.companionidentity
import kettle.companionidentity.*

object Consumer:
  def run: String =
    List(
      isOwnerCompanion(Owner),
      isOwnerCompanion(Owner.Companion),
      isFactoryCompanion(Factory),
      isFactoryCompanion(Factory.Fac),
    ).mkString(",") + "|" + List(nameOf(Owner), nameOf(Factory)).mkString(",")
