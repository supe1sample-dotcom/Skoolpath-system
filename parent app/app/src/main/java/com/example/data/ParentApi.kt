package com.example.data

import com.example.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*

internal class RequestFailure(val status:Int):Exception()
internal fun JSONObject.str(k:String)=if(isNull(k)) "" else getString(k)
internal fun JSONObject.rows(k:String)=optJSONArray(k)?.let { a->List(a.length()){a.getJSONObject(it)} }.orEmpty()
internal fun isUpdate(line:String)=line.startsWith("data:") && line.substringAfter(":").isNotBlank()
internal fun retryDelay(attempt:Int)=1000L shl attempt.coerceIn(0,5)

internal class ParentApi(private val origin:String=BuildConfig.BACKEND_URL) {
    init {
        val u=URL(origin)
        require(u.userInfo==null && u.query==null && u.ref==null && u.path.trim('/').isEmpty())
        require(u.protocol=="https" || BuildConfig.DEBUG && u.protocol=="http")
    }
    private fun open(path:String,token:String?) =
        (URL(origin.trimEnd('/')+"/api/v1"+path).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects=false
            useCaches=false
            connectTimeout=6000
            readTimeout=10000
            if(token!=null)setRequestProperty("Authorization","Bearer "+token)
        }
    suspend fun call(path:String,token:String?=null,body:JSONObject?=null,method:String=if(body==null)"GET" else "POST")=withContext(Dispatchers.IO){
        val c=open(path,token)
        try {
            c.requestMethod=method
            if(body!=null){
                c.setRequestProperty("Content-Type","application/json")
                c.doOutput=true
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            if(c.responseCode !in 200..299)throw RequestFailure(c.responseCode)
            JSONObject(c.inputStream.bufferedReader().use { it.readText() }.ifBlank{"{}"})
        } finally {c.disconnect()}
    }
    suspend fun events(token:String,changed:()->Unit)=withContext(Dispatchers.IO){
        val c=open("/events",token)
        try {
            c.readTimeout=45000
            c.setRequestProperty("Accept","text/event-stream")
            if(c.responseCode!=200)throw RequestFailure(c.responseCode)
            c.inputStream.bufferedReader().use { reader->
                changed()
                while(isActive)if(isUpdate(reader.readLine()?:break))changed()
            }
        } finally {c.disconnect()}
    }
}

internal fun parentLoginBody(school:String, admission:String, password:String):JSONObject =
    JSONObject().put("school_code",school).put("admission_number",admission)
        .put("password",password).put("device_id",java.util.UUID.randomUUID().toString())
