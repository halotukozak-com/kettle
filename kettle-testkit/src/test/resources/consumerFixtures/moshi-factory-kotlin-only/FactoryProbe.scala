package kettle.consumer.moshi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kettle.reflectivetarget.Gadget
object MoshiSetup:
  val factory = new KotlinJsonAdapterFactory()
  val moshi: Moshi = new Moshi.Builder().add(factory).build()
  val adapter = moshi.adapter(classOf[Gadget])
object FactoryProbe:
  def run: String =
    val empty = java.util.Collections.emptySet[java.lang.annotation.Annotation]()
    String.valueOf(MoshiSetup.factory.create(classOf[Gadget], empty, MoshiSetup.moshi)) + "|" +
      String.valueOf(MoshiSetup.factory.create(classOf[String], empty, MoshiSetup.moshi))
