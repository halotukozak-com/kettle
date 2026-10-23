package kettle.consumer.moshi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kettle.reflectivetarget.Gadget
object MoshiSetup:
  val factory = new KotlinJsonAdapterFactory()
  val moshi: Moshi = new Moshi.Builder().add(factory).build()
  val adapter = moshi.adapter(classOf[Gadget])
object MissingProbe:
  def run: String =
    try
      MoshiSetup.adapter.fromJson("{}")
      "no-exception"
    catch
      case e: com.squareup.moshi.JsonDataException => e.getMessage
