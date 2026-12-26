package com.example.data.device

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.*
import com.example.data.local.ConductorPreferences
import com.example.data.repository.ConductorRepository
import kotlinx.coroutines.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class TripTrackingService:Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val monitor by lazy { GpsLocationMonitor(this) }
    private val prefs by lazy { ConductorPreferences(applicationContext) }
    private val api by lazy { BackendApi.get(this) }
    private var running:String?=null
    private var lastCapture=0L
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val trip=intent?.getStringExtra("trip")
        val actor=api.session
        if(trip==null||actor==null||!monitor.hasLocationPermission()||!allowed(api.snapshot,trip)){
            stopSelf();return START_NOT_STICKY
        }
        if(running==trip)return START_NOT_STICKY
        running=trip
        val channel="trip_location"
        if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel,"Trip location",NotificationManager.IMPORTANCE_LOW))
        val notice=NotificationCompat.Builder(this,channel)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("SkoolPath · Active trip")
            .setContentText("Sharing bus location with your school")
            .setOngoing(true).build()
        try { startForeground(14,notice) }catch(e:SecurityException){stopSelf();return START_NOT_STICKY}
        monitor.startTracking { reading ->
            if(api.session!==actor||!allowed(api.snapshot,trip)){stopSelf();return@startTracking}
            val time=reading.capturedAtMillis
            if(reading.latitude!=null && time-lastCapture<BuildConfig.GPS_INTERVAL_MS)return@startTracking
            if(reading.latitude!=null)lastCapture=time
            scope.launch {
                prefs.updateGps(reading.statusLabel,ConductorRepository.formatNow(),reading.latitude,reading.longitude)
                if(reading.latitude==null||reading.longitude==null||api.session!==actor)return@launch
                val captured=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US).apply {
                    timeZone=TimeZone.getTimeZone("UTC")
                }.format(Date(time))
                val event=JSONObject().put("type","location").put("trip_id",trip)
                    .put("client_location_id",UUID.randomUUID().toString()).put("device_recorded_at",captured)
                    .put("created_at",time).put("latitude",reading.latitude).put("longitude",reading.longitude)
                reading.accuracyMeters?.let { event.put("accuracy_meters",it.toDouble()) }
                try { api.sendFix(event,actor) }
                catch(e:ApiFailure){if(e.status in listOf(401,403,404,409))stopSelf()}
                catch(e:Exception){prefs.updateGps("Upload pending") }
            }
        }
        scope.launch {
            while(isActive&&api.session===actor&&allowed(api.snapshot,trip)){
                try {
                    api.request("/trips/$trip/heartbeat","POST",JSONObject())
                }catch(e:ApiFailure){if(e.status in listOf(401,403,404,409))break}
                catch(e:java.io.IOException){ /* Next contact uses server time. */ }
                delay(30000)
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        monitor.stopTracking()
        scope.cancel()
        super.onDestroy()
    }
    companion object {
        fun allowed(data:JSONObject?,trip:String):Boolean {
            val features=data?.optJSONObject("features")?:return false
            return features.optBoolean("conductor.gpsAccess")&&features.optBoolean("liveGps.busAppGpsCollection")&&
                data.rows("trip_sessions").any { it.text("id")==trip&&it.text("status")=="ongoing" }
        }
        fun start(context:Context,trip:String){
            ContextCompat.startForegroundService(context,Intent(context,TripTrackingService::class.java).putExtra("trip",trip))
        }
        fun stop(context:Context){context.stopService(Intent(context,TripTrackingService::class.java))}
    }
}
