package fx
import kotlin.reflect.*

class User
class Box<T>
object Outer { class Inner }

fun eUser(): KType = typeOf<User>()
fun eListUser(): KType = typeOf<List<User>>()
fun eNullList(): KType = typeOf<List<User?>?>()
fun eMap(): KType = typeOf<Map<String, List<Int>>>()
fun eInt(): KType = typeOf<Int>()
fun eIntN(): KType = typeOf<Int?>()
fun eStar(): KType = typeOf<List<*>>()
fun eArray(): KType = typeOf<Array<String>>()
fun eAny(): KType = typeOf<Any>()
fun eInner(): KType = typeOf<Outer.Inner>()
fun eBox(): KType = typeOf<Box<User>>()
fun eMutable(): KType = typeOf<MutableList<User>>()
fun eOut(): KType = typeOf<List<out User>>()
fun eString(): KType = typeOf<String>()
fun eStringN(): KType = typeOf<String?>()
fun eLong(): KType = typeOf<Long>()
fun eBool(): KType = typeOf<Boolean>()
fun eSet(): KType = typeOf<Set<User>>()
fun eNestedBox(): KType = typeOf<Box<List<User>>>()
fun eFwdList(): KType = typeOf<List<User>>()
fun eFwdListN(): KType = typeOf<List<User>?>()
fun eTwoArgs(): KType = typeOf<Map<String, User>>()

inline fun <reified T> gen(): KType = typeOf<T>()
inline fun <reified T> genN(): KType = typeOf<T?>()
inline fun <reified T> genL(): KType = typeOf<List<T>>()
inline fun <reified T> genOrNull(): KType? = try { typeOf<T>() } catch (e: Throwable) { null }
fun eListListUser(): KType = typeOf<List<List<User>>>()
