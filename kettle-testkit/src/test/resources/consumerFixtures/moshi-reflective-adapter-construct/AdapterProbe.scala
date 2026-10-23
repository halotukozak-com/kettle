package kettle.consumer.moshi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kettle.reflectivetarget.Gadget
object MoshiSetup:
  val factory = new KotlinJsonAdapterFactory()
  val moshi: Moshi = new Moshi.Builder().add(factory).build()
  val adapter = moshi.adapter(classOf[Gadget])
object AdapterProbe:
  def run: String =
    val g = MoshiSetup.adapter.fromJson("""{"label":"g"}""")
    g.getWeight.toString + "|" + g.getLabel + "|" +
      MoshiSetup.adapter.toJson(new Gadget("g", 3)) + "|" + (g == new Gadget("g", 7))
