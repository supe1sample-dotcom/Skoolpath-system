package com.example.ui.screens
import com.example.*

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.data.*
import com.example.data.device.RouteRecordingService
import com.example.data.local.TripEntity
import org.json.JSONObject

@Composable
internal fun RouteActions(trip:TripEntity,enabled:Boolean):Boolean {
    val context=LocalContext.current
    val api=BackendApi.get(context)
    val state by RouteRecordingService.state.collectAsState()
    val snapshot=api.routeSnapshot.collectAsState().value
    val reachable by api.reachable.collectAsState()
    val template=snapshot?.rows("trip_templates")?.find {it.text("id")==trip.id}
    val recorded=template?.optBoolean("route_recorded")==true&&template?.text("id")==trip.id
    var dialog by remember(trip.id){mutableStateOf("")}
    var stop by remember(trip.id){mutableStateOf<JSONObject?>(null)}
    var name by remember(trip.id){mutableStateOf("")}
    var error by remember(trip.id){mutableStateOf("")}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){ grants ->
        if(grants[Manifest.permission.ACCESS_FINE_LOCATION]==true&&template?.text("id")==trip.id){
            runCatching {
                ContextCompat.startForegroundService(context,Intent(context,RouteRecordingService::class.java)
                    .putExtra("trip",trip.id).putExtra("bus",template?.text("bus_id")))
            }.onFailure {error="Unable to start location service"}
        }else error="Allow precise location to record"
    }
    if(state.trip==trip.id&&state.message.isNotEmpty())Text(state.message)
    if(state.trip.isEmpty()&&state.message.isNotEmpty())Text(state.message)
    if(error.isNotEmpty())Text(error)
    val service=RouteRecordingService.current
    val canMark=!recorded && state.trip==trip.id && state.canMark && service!=null
    Button(onClick={
        stop=service?.mark()
        if(stop!=null){name="";dialog="Add Stop"}
    },enabled=canMark){Text("+ Mark Stop")}
    if(recorded){
        val routeId=template?.text("route_id")
        if(snapshot!=null && !routeId.isNullOrBlank()){
            val route=snapshot.rows("routes").find { it.text("id")==routeId }
            val stops=snapshot.rows("stops").associateBy { it.text("id") }
            val pins=buildList {
                snapshot.optJSONObject("school")?.point()?.let { add(Pin("School",it)) }
                snapshot.rows("route_stops").filter { it.text("route_id")==routeId && it.optBoolean("is_active",true) }
                    .sortedBy { it.optInt("stop_sequence") }.forEach { link ->
                        val row=stops[link.text("stop_id")]
                        row?.point()?.let { add(Pin(link.text("stop_sequence")+". "+row.text("stop_name"),it)) }
                    }
                val session=snapshot.rows("trip_sessions").find { it.text("trip_template_id")==trip.id &&
                    it.text("status")=="ongoing" && it.text("bus_id")==template?.text("bus_id") }
                if(session!=null) snapshot.rows("bus_live_state").find { it.text("bus_id")==session.text("bus_id") &&
                    it.text("active_trip_session_id")==session.text("id") }?.let { live ->
                    val fresh=reachable && live.text("location_freshness")=="fresh" && live.text("connection_status")=="online"
                    live.point()?.let { add(Pin(if(fresh) "Bus" else "Last known bus position",it,session.text("id"),true,fresh)) }
                }
            }
            RoadMap(RouteMapData(route.routeLine(),pins),Modifier.fillMaxWidth().height(240.dp))
            route?.optDouble("distance_m")?.takeIf { it.isFinite() }?.let { Text("Distance: ${it.toInt()} m") }
        }
        Text("Route Status: Recorded · Total Stops: ${template?.optInt("stop_count")}")
        return true
    }
    val mode=state.status
    val duration="%02d:%02d:%02d".format(state.seconds/3600,state.seconds/60%60,state.seconds%60)
    val summary="Recording Duration: $duration\nStops Recorded: ${state.names.size}"

    when {
        state.trip!=trip.id&&mode.isNotEmpty()&&service!=null -> Text("Recording another trip")
        mode.isEmpty()||state.trip!=trip.id -> {
            Text("Route Status: Not Recorded")
            Button({dialog="Start Route Recording"},Modifier.fillMaxWidth(),enabled=enabled&&template?.text("id")==trip.id){
                Text("Record Route")
            }
        }
        mode=="waiting" -> Text("Waiting for a fresh GPS location…")
        mode=="starting" -> Text("Authorizing recording… Internet connection required.")
        mode=="finishing" -> Text("Capturing final GPS location…")
        mode=="completed" -> Text("Recording saved. Waiting for internet connection to complete synchronization.")
        mode=="failed" -> {
            Text("● Failed Trip Record",color=MaterialTheme.colorScheme.error)
            if(state.offline)Text("Reconnect to close the failed recording and record again.")
            var dismissed by remember(service){mutableStateOf(false)}
            if(!dismissed)AlertDialog(onDismissRequest={dismissed=true},title={Text("Route Recording Failed")},
                text={Text("GPS signal was unavailable for more than 30 seconds. Please restart route recording from the beginning.")},
                confirmButton={TextButton(enabled=service==null,onClick={
                    RouteRecordingService.state.value=com.example.data.device.RecordingUi()
                    dialog="Start Route Recording"
                }){Text("Record Again")}})
            else Button(onClick={dismissed=false}){Text("Recording details")}
        }
        else -> {
            if(mode=="interrupted")Text("● Recording Interrupted\nGPS signal interrupted. Trying to reconnect...",color=Color(0xffa45b00))
            else Text(if(mode=="resumed")"● Recording Resumed" else "● Recording",color=Color(0xff207642))
            if(state.offline)Text("Internet disconnected — Saving locally")
            Text(summary)
            Text("Recorded Stops",style=MaterialTheme.typography.titleMedium)
            state.names.forEachIndexed { i,label -> Text("${i+1}. $label") }

            Button(onClick={dialog="Complete Route Recording"},enabled=state.canMark){Text("Complete Recording")}
        }
    }
    if(dialog.isNotEmpty()&&mode!="failed"){
        AlertDialog(onDismissRequest={dialog=""},title={Text(dialog)},text={
            when(dialog){
                "Add Stop" -> OutlinedTextField(name,{if(it.length<=255)name=it},singleLine=true,label={Text("Stop Name *")},placeholder={Text("Enter stop name")})
                "Start Route Recording" -> Text("Start recording the route from your current location? Travel along the complete route and mark each stop during recording.")
                else -> Text("Are you sure you want to complete this route recording?\n$summary")
            }
        },dismissButton={TextButton({dialog=""}){Text("Cancel")}},confirmButton={
            TextButton(enabled=when(dialog){"Add Stop" -> canMark && name.isNotBlank();"Complete Route Recording" -> state.canMark;else -> true},onClick={
                when(dialog){
                    "Add Stop" -> stop?.let {service?.save(it,name)}
                    "Start Route Recording" -> {
                        val requests=mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
                        if(Build.VERSION.SDK_INT>=33)requests.add(Manifest.permission.POST_NOTIFICATIONS)
                        permission.launch(requests.toTypedArray())
                    }
                    "Complete Route Recording" -> service?.complete()
                }
                dialog=""
            }){Text(when(dialog){"Add Stop" -> "Save Stop";"Start Route Recording" -> "Start Recording";else -> "Complete Recording"})}
        })
    }
    return false
}
