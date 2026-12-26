package com.example.data

import android.content.Context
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
class ApiFailure(val status: Int, message: String,val response:JSONObject?=null): Exception(message)

/** Uses the existing HTTP API. No sample data, generated positions, or local auth decisions. */
open class BackendApi internal constructor(context:Context,
    private val vault:SessionPersistence=SessionStore(context.getSharedPreferences("backend_v1",Context.MODE_PRIVATE))) {
    companion object {
        @Volatile private var instance:BackendApi?=null
        fun get(context:Context)=instance?:synchronized(this) {
            instance?:BackendApi(context.applicationContext).also { instance=it }
        }
    }
    val app=context.applicationContext
    val reachable=kotlinx.coroutines.flow.MutableStateFlow(false)
    val routeSnapshot=kotlinx.coroutines.flow.MutableStateFlow<JSONObject?>(null)
    private val storage = context.getSharedPreferences("backend_v1", Context.MODE_PRIVATE)
    private val queueLock = Any()
    private val syncMutex = Mutex()
    @Volatile private var identity:JSONObject?=vault.read()
    var session: JSONObject?
        get() = identity
        set(value) { synchronized(queueLock){ vault.save(value);identity=value;routeSnapshot.value=null } }
    val signedIn get() = session != null
    internal fun publishRouteSnapshot(actor:JSONObject,data:JSONObject) = synchronized(queueLock) {
        if(session===actor)routeSnapshot.value=data
    }
    private fun key(name:String):String {
        val current=checkNotNull(session){"Sign in again"}
        return "${current.text("school_id")}:${current.text("user_id")}:$name"
    }
    var snapshot: JSONObject?
        get() = if(!signedIn)null else storage.getString(key("snapshot"), null)?.let { JSONObject(it) }
        set(value) { storage.edit().putString(key("snapshot"), value?.toString()).commit() }
    open suspend fun request(path: String, method: String = "GET", body: JSONObject? = null): Any = withContext(Dispatchers.IO) {
        val actor=session
        val connection = URL(BuildConfig.BACKEND_URL.trimEnd('/') + "/api/v1" + path).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.requestMethod = method
            connection.connectTimeout = 10000; connection.readTimeout = 15000
            connection.setRequestProperty("Content-Type", "application/json")
            actor?.text("token")?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) { connection.doOutput = true; connection.outputStream.use { it.write(body.toString().toByteArray()) } }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(actor===session){"Session changed"}
            reachable.value=true
            if (status !in 200..299) {
                val message = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrDefault("Request failed ($status)")
                if (status == 401 && !path.startsWith("/auth/")) session = null
                throw ApiFailure(status, message,runCatching{JSONObject(text)}.getOrNull())
            }
            if (text.trimStart().startsWith("[")) JSONArray(text) else JSONObject(text)
        } catch(e:java.io.IOException){reachable.value=false;throw e} finally { connection.disconnect() }
    }
    suspend fun login(code: String, staffCode: String, password: String, role: String) {
        val result = request("/auth/login", "POST", JSONObject().put("school_code", code).put("staff_code", staffCode.lowercase()).put("password", password).put("device_id", deviceId())) as JSONObject
        if (result.text("role") != role) throw ApiFailure(403, "$role account required")
        session = result
    }
    fun deviceId(): String = storage.getString("device", null) ?: UUID.randomUUID().toString().also { storage.edit().putString("device", it).commit() }
    suspend fun refresh():JSONObject {
        val actor=checkNotNull(session)
        val data=request("/me/snapshot") as JSONObject
        val who=data.getJSONObject("actor")
        check(who.text("userId")==actor.text("user_id")&&who.text("schoolId")==actor.text("school_id")&&who.text("role")=="conductor")
        data.put("features",request("/me/features"))
        synchronized(queueLock){check(session===actor);snapshot=data}
        return data
    }
    suspend fun logout() { try { request("/auth/logout", "POST", JSONObject()) } finally { session = null } }
    fun queued(): List<JSONObject> = synchronized(queueLock) { if(!signedIn)return emptyList(); JSONArray(storage.getString(key("queue"), "[]")).objects() }
    fun enqueue(event: JSONObject) = synchronized(queueLock) {
        val list = JSONArray(storage.getString(key("queue"), "[]")); list.put(event)
        check(storage.edit().putString(key("queue"), list.toString()).commit()) { "Unable to save offline event" }
    }
    private fun persist(events:List<JSONObject>){
        check(storage.edit().putString(key("queue"),JSONArray(events).toString()).commit()){"Could not persist acknowledgments"}
    }
    suspend fun sync(manual:Boolean=false):List<JSONObject> = syncMutex.withLock {
        val actor=session?:return@withLock emptyList()
        val batch=readyBatch(queued(),System.currentTimeMillis(),manual)
        if(batch.isEmpty())return@withLock emptyList()
        var results=emptyList<JSONObject>()
        try {
            val body=JSONObject().put("events",JSONArray(batch.map { it.wireEvent() }))
            results=(request("/sync","POST",body) as JSONObject).rows("results")
            results
        } finally {
            synchronized(queueLock){
                if(session===actor)persist(reconcile(queued(),batch,results,System.currentTimeMillis()))
            }
        }
    }
    suspend fun sendFix(fix:JSONObject,actor:JSONObject) {
        synchronized(queueLock){if(actor!==session)return;enqueue(fix)}
        syncMutex.withLock {
            if(session!==actor||queued().none{it.eventId()==fix.eventId()})return@withLock
            val payload=fix.wireEvent().apply { remove("type");remove("trip_id") }
            val result=request("/trips/${fix.text("trip_id")}/locations","POST",payload) as JSONObject
            if(result.optBoolean("stored")||result.optBoolean("duplicate"))synchronized(queueLock){
                if(session===actor)persist(queued().filterNot{it.eventId()==fix.eventId()})
            }
        }
    }
    suspend fun archiveRejected(id:String)=syncMutex.withLock {
        synchronized(queueLock) {
            val events=queued()
            val rejection=events.first{it.eventId()==id&&it.rejected()}
            val archive=JSONArray(storage.getString(key("rejected_history"),"[]"))
            val keep=events.filter { event->
                if(event.chain()!=rejection.chain())true else { archive.put(event);false }
            }
            check(storage.edit().putString(key("rejected_history"),archive.toString())
                .putString(key("queue"),JSONArray(keep).toString()).commit())
        }
    }
    fun rememberMark(event:JSONObject){
        check(storage.edit().putString(key("last_mark"),event.toString()).commit())
    }
    fun lastMark()=storage.getString(key("last_mark"),null)?.let { JSONObject(it) }
}
