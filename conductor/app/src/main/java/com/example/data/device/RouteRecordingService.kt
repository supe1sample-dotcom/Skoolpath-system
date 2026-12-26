package com.example.data.device

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.location.*
import android.os.*
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

internal fun recordingState(gap:Long) = when(gap) {
    in 0..9999L -> "recording"
    in 10000..30000L -> "interrupted"
    else -> "failed"
}
internal fun canMarkStop(age:Long)=age in 0..3000L
internal fun usableFix(age:Long, interval:Long, accuracy:Float, latitude:Double, longitude:Double)=
    canMarkStop(age) && interval>0 && accuracy in 0f..100f && latitude in -90.0..90.0 && longitude in -180.0..180.0
private fun now() = SystemClock.elapsedRealtime()
private fun stamp(time:Long) = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US).apply {
    timeZone=TimeZone.getTimeZone("UTC")
}.format(Date(time))
private fun uuid() = UUID.randomUUID().toString()

internal data class RecordingUi(val trip:String="", val status:String="", val seconds:Long=0,
    val names:List<String> = emptyList(), val offline:Boolean=false, val message:String="", val canMark:Boolean=false)

class RouteRecordingService:Service(),LocationListener {
    companion object {
        internal val state=MutableStateFlow(RecordingUi())
        internal var current:RouteRecordingService?=null
            private set
        suspend fun signOut()=withContext(Dispatchers.Main.immediate){
            current?.let { service ->
                if(service.active||service.status=="starting")service.end("failed")
                service.finishService("")
            }
            state.value=RecordingUi()
        }
        private fun store(api:BackendApi, actor:JSONObject)=SessionStore(api.app.getSharedPreferences(
            "recording_"+actor.text("school_id")+"_"+actor.text("user_id"),MODE_PRIVATE))
        suspend fun recover(api:BackendApi) {
            val actor=api.session?:return
            if(current!=null)return
            val saved=withContext(Dispatchers.IO){store(api,actor).read()}
            withContext(Dispatchers.Main){
                if(api.session!==actor||current!=null)return@withContext
                state.value=RecordingUi()
                if(saved!=null)runCatching {
                    androidx.core.content.ContextCompat.startForegroundService(api.app,Intent(api.app,RouteRecordingService::class.java))
                }.onFailure { state.value=RecordingUi(message="Reopen the app to recover recording") }
            }
        }
    }
    private val api by lazy {BackendApi.get(this)}
    private val gps by lazy {getSystemService(LocationManager::class.java)}
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private lateinit var actor:JSONObject
    private lateinit var vault:SessionStore
    private lateinit var data:JSONObject
    private val trip get()=data.text("trip_template_id")
    private val status get()=data.text("status")
    private val active get()=status=="recording"||status=="interrupted"
    private val gap get()=now()-data.optLong("last")
    private val points get()=data.getJSONArray("points")
    private val stops get()=data.getJSONArray("stops")
    private val boot get()=Settings.Global.getInt(contentResolver,Settings.Global.BOOT_COUNT,-1)
    private var resumedUntil=0L
    private var offline=false
    private var sending=false
    private var next=0L
    private var error=""
    private var finishing=false
    private fun publish(){
        val label=when {
            status=="recording"&&finishing -> "finishing"
            status=="recording"&&now()<resumedUntil -> "resumed"
            else -> status
        }
        val duration=if(active) now()-data.getLong("start") else data.optLong("duration")
        state.value=RecordingUi(trip,label,duration.coerceAtLeast(0)/1000,
            data.rows("stops").map { it.text("name") },offline,error,active&&!finishing&&canMarkStop(gap))
    }
    private fun persist(){
        try { vault.save(data);publish() }
        catch(e:Exception){finishService("Storage error. Reopen to recover recording.")}
    }
    private fun finishService(message:String){
        gps.removeUpdates(this)
        state.value=if(api.session===actor)RecordingUi(trip,message=message) else RecordingUi()
        scope.cancel()
        stopSelf()
    }
    private fun end(result:String){
        gps.removeUpdates(this)
        data.put("duration",now()-data.getLong("start")).put("status",result)
        persist()
        next=0
    }
    override fun onBind(intent:Intent?)=null
    private fun listen():Boolean {
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return false
        return try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,3000L,0f,this)
            true
        }catch(e:SecurityException){false}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(current!=null)return START_STICKY
        actor=api.session?:run {stopSelf();return START_NOT_STICKY}
        vault=store(api,actor)
        val channel="route_recording"
        if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel,"Route recording",NotificationManager.IMPORTANCE_LOW))
        try {
            startForeground(19,NotificationCompat.Builder(this,channel).setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("SkoolPath · Route recording").setContentText("Recording or syncing your route").setOngoing(true).build())
        } catch(e:RuntimeException){
            state.value=RecordingUi(message="Allow precise location and open the app to record")
            stopSelf();return START_NOT_STICKY
        }
        current=this
        val id=intent?.getStringExtra("trip")
        val saved=vault.read()
        if(saved==null&&id==null){stopSelf();return START_NOT_STICKY}
        data=saved?:JSONObject().put("id",uuid()).put("trip_template_id",id).put("bus_id",intent?.getStringExtra("bus"))
            .put("status","waiting").put("points",JSONArray()).put("stops",JSONArray()).put("start",now()).put("boot",boot)
        finishing=data.optBoolean("finishing")
        if(active&&(data.optInt("boot")!=boot||recordingState(gap)=="failed"))end("failed")
        if(status=="waiting"&&(!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)||!listen())){
            finishService("Enable GPS and precise location");return START_NOT_STICKY
        }
        if(active&&!listen())end("failed")
        scope.launch {
            while(isActive){
                if(api.session!==actor||actor.text("expires_at")<=stamp(System.currentTimeMillis())){
                    if(active)end("failed")
                    finishService("Sign in to synchronize recording");break
                }
                if(status=="starting"&&(data.optInt("boot")!=boot||recordingState(gap)=="failed")){
                    // A lost start response may have reserved the bus. Abort by the original UUID.
                    end("failed")
                }
                if(status=="waiting"&&now()-data.getLong("start")>30000){
                    finishService("GPS signal unavailable. Try again.");break
                }
                if(active){
                    val mode=recordingState(gap)
                    if(mode=="failed"||now()-data.getLong("start")>43200000L)end("failed")
                    else if(mode!=status){data.put("status",mode);persist()}
                }
                publish()
                if(!sending&&status!="waiting"&&now()>=next){
                    next=now()+3000
                    sending=true
                    launch { try { upload() } finally {sending=false} }
                }
                delay(250)
            }
        }
        return START_STICKY
    }
    override fun onLocationChanged(fix:Location){
        if(api.session!==actor||!scope.isActive||(!active&&status!="waiting"))return
        val tick=fix.elapsedRealtimeNanos/1000000
        if(!fix.hasAccuracy()||!usableFix(now()-tick,tick-data.optLong("last"),fix.accuracy,fix.latitude,fix.longitude))return
        if(active&&(recordingState(gap)=="failed"||tick-data.getLong("start")>43200000)){end("failed");return}
        if(status=="waiting"){
            gps.removeUpdates(this)
            data.put("start",tick).put("status","starting")
        }
        else {
            if(status=="interrupted")resumedUntil=now()+3000
            data.put("status","recording")
        }
        val seq=data.optInt("count")+1
        points.put(JSONObject().put("event_id",uuid()).put("sequence",seq).put("latitude",fix.latitude)
            .put("longitude",fix.longitude).put("accuracy",fix.accuracy.toDouble()).put("captured_at",stamp(fix.time))
            .put("elapsed_ms",tick-data.getLong("start")))
        data.put("last",tick).put("count",seq).put("lastTime",fix.time)
        if(finishing)end("completed") else persist()
    }
    override fun onProviderEnabled(provider:String){}
    override fun onProviderDisabled(provider:String){}
    @Deprecated("Legacy listener")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    internal fun mark():JSONObject? {
        val age=gap
        if(!active||finishing||!canMarkStop(age)||api.session!==actor)return null
        return JSONObject().put("event_id",uuid()).put("sequence",stops.length()+1)
            .put("point_sequence",data.getInt("count")).put("captured_at",stamp(data.getLong("lastTime")+age))
    }
    internal fun save(stop:JSONObject,name:String){
        if(active&&!finishing&&canMarkStop(gap)&&name.isNotBlank()&&name.length<=255&&'\u0000' !in name&&stop.getInt("sequence")==stops.length()+1&&api.session===actor){
            stops.put(stop.put("name",name.trim()));persist()
        }
    }
    internal fun complete(){
        if(active&&gap in 0..9999L&&api.session===actor){
            finishing=true
            data.put("finishing",true)
            persist()
        }
    }
    private suspend fun upload(){
        val base="/route-recordings"
        val mode=status
        try {
            if(mode=="starting"){
                api.request(base,"POST",JSONObject().put("id",data.text("id")).put("bus_id",data.text("bus_id"))
                    .put("trip_template_id",trip).put("point",points.getJSONObject(0)))
                if(status!="starting")return
                points.remove(0)
                data.put("status","recording")
                if(data.optInt("boot")!=boot||recordingState(gap)=="failed"||!listen())end("failed")
            } else {
                val batch=if(mode=="failed")emptyList() else data.rows("points").take(100)
                val last=batch.lastOrNull()?.getInt("sequence")?:data.getInt("count")
                val ack=data.optInt("ack")
                val names=if(mode=="failed")emptyList() else data.rows("stops").drop(ack).takeWhile {it.getInt("point_sequence")<=last}.take(100)
                val more=mode!="failed"&&(points.length()>batch.size||ack+names.size<stops.length())
                val sent=if(more)"recording" else mode
                api.request("$base/${data.text("id")}/sync","POST",JSONObject().put("status",sent)
                    .put("points",JSONArray(batch)).put("stops",JSONArray(names))
                    .put("point_count",last).put("stop_count",ack+names.size))
                if(sent=="completed"||sent=="failed"){
                    vault.save(null)
                    if(sent=="completed")finishService("Route recorded successfully.")
                    else {publish();scope.cancel();stopSelf()}
                    return
                }
                repeat(batch.size){points.remove(0)}
                data.put("ack",ack+names.size)
                if(more)next=0
            }
            offline=false
            error=""
            persist()
        }catch(e:ApiFailure){
            if(e.status==401){
                if(active||mode=="starting")end("failed")
                finishService("Sign in to synchronize recording")
                return
            }
            if(e.status in listOf(400,403,404,409,422)){
                if(mode=="failed"&&e.status==404){
                    vault.save(null)
                    publish();scope.cancel();stopSelf();return
                }
                if((active||mode=="completed")&&e.status in listOf(400,409,422)){
                    error=e.message?:"Recording rejected"
                    end("failed");return
                }
                if(mode=="starting")vault.save(null)
                finishService(e.message?:"Recording rejected")
            }else offline=true
        }catch(e:java.io.IOException){offline=true}
        catch(e:Exception){if(scope.isActive)finishService("Reopen app to recover recording")}
    }
    override fun onDestroy(){
        scope.cancel()
        gps.removeUpdates(this)
        current=null
        if(state.value.status=="failed")state.value=state.value.copy(offline=false,message="Ready to restart recording")
        super.onDestroy()
    }
}
