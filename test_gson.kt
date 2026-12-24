import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
fun main() {
    val type = object : TypeToken<Map<String, String>>() {}.type
    val map = mapOf("A" to "B")
    println(Gson().toJson(map))
}
