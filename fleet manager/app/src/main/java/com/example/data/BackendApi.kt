package com.example.data

import android.content.Context
import kotlinx.coroutines.isActive
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
fun JSONObject.rows(key: String): List<JSONObject> = optJSONArray(key)?.objects().orEmpty()
fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key, "")
class ApiFailure(val status: Int, message: String): Exception(message)

/** Uses the existing HTTP API. No sample data, generated positions, or local auth decisions. */
class BackendApi(context: Context) {
    private val storage = context.getSharedPreferences("backend_v1", Context.MODE_PRIVATE)
    private val vault = SessionStore(storage)
    var session:JSONObject? = null
        private set
    fun restore() { session=vault.read()?.takeIf { it.text("origin")==BuildConfig.BACKEND_URL && it.text("role")=="fleet_manager" } }
    fun clear() { session=null; vault.save(null) }
    @Volatile private var stream:HttpURLConnection?=null
    fun disconnect(){ stream?.disconnect() }
    suspend fun listen(token:String, invalidate:()->Unit)=withContext(Dispatchers.IO) {
        val c=URL(BuildConfig.BACKEND_URL.trimEnd('/')+"/api/v1/events").openConnection() as HttpURLConnection
        stream=c
        try {
            c.instanceFollowRedirects=false
            c.connectTimeout=8000
            c.readTimeout=20000
            c.setRequestProperty("Authorization","Bearer $token")
            c.setRequestProperty("Accept","text/event-stream")
            if(c.responseCode!=200) throw ApiFailure(c.responseCode,"Stream unavailable")
            invalidate()
            c.inputStream.bufferedReader().use { reader ->
                while(kotlin.coroutines.coroutineContext.isActive){
                    val line=reader.readLine() ?: break
                    if(line.startsWith("data:")) invalidate()
                }
            }
        } finally { c.disconnect() }
    }
    suspend fun request(path: String, method: String = "GET", body: JSONObject? = null): Any = withContext(Dispatchers.IO) {
        val connection = URL(BuildConfig.BACKEND_URL.trimEnd('/') + "/api/v1" + path).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.requestMethod = method
            connection.connectTimeout = 10000; connection.readTimeout = 15000
            connection.setRequestProperty("Content-Type", "application/json")
            session?.text("token")?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) { connection.doOutput = true; connection.outputStream.use { it.write(body.toString().toByteArray()) } }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrDefault("Request failed ($status)")
                
                throw ApiFailure(status, message)
            }
            if(text.isBlank()) JSONObject() else if (text.trimStart().startsWith("[")) JSONArray(text) else JSONObject(text)
        } finally { connection.disconnect() }
    }
    suspend fun login(school: String, manager: String, password: String) {
        val body = JSONObject().put("school_code", school).put("staff_code", manager)
            .put("role", "fleet_manager").put("password", password).put("device_id", deviceId())
        val result = request("/auth/login", "POST", body) as JSONObject
        if (result.text("role") != "fleet_manager" || result.text("token").isBlank())
            throw ApiFailure(403, "Fleet manager account required")
        session = result.put("origin", BuildConfig.BACKEND_URL)
        vault.save(session)
    }
    fun deviceId(): String = storage.getString("device", null) ?: UUID.randomUUID().toString().also { storage.edit().putString("device", it).commit() }
}
