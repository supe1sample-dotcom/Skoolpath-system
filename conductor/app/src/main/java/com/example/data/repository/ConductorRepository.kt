package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.*
import com.example.data.device.GpsLocationMonitor
import com.example.data.device.NetworkMonitor
import com.example.data.device.TripTrackingService
import com.example.data.local.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.*

data class UndoFeedbackNotice(val studentName: String, val undoneAction: String, val restoredStatus: String, val time: String)
sealed interface ActionResult { data object Success: ActionResult; data class Error(val message: String): ActionResult }

class ConductorRepository(private val db: AppDatabase, private val prefs: ConductorPreferences,
    private val networkMonitor: NetworkMonitor, private val gpsMonitor: GpsLocationMonitor, private val api: BackendApi) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val actionMutex=Mutex()
    private val _undoFeedback=MutableStateFlow<UndoFeedbackNotice?>(null)
    val undoFeedback=_undoFeedback.asStateFlow()
    val prefsFlow=prefs.prefsFlow
    val deviceOnlineFlow=networkMonitor.isConnectedFlow
    val effectiveOnlineFlow=combine(deviceOnlineFlow,api.reachable){network,server->network&&server}
    val assignedStops=MutableStateFlow<Map<String,Map<String,Int>>>(emptyMap())
    private var polling: Job?=null
    fun observeTrips(schoolId:String, conductorId:String)=db.tripDao().observeTrips(schoolId,conductorId)
    fun observeStudents(schoolId:String)=db.studentDao().observeStudents(schoolId)
    fun observeAttendance(schoolId:String)=db.attendanceDao().observeAllAttendance(schoolId)
    fun observeSyncEvents()=db.syncEventDao().observeAllEvents()
    fun observeTripLogs()=db.tripLogDao().observeAllLogs()
    fun observeRoutePaths()=db.routePathDao().observeAllPaths()
    private fun currentSession(template:String)=api.snapshot?.rows("trip_sessions")?.filter { it.text("trip_template_id")==template }?.maxByOrNull { it.text("started_at") }
    private fun stamp(ms:Long=System.currentTimeMillis())=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US).apply { timeZone=TimeZone.getTimeZone("UTC") }.format(Date(ms))
    private suspend fun attempt(work:suspend ()->Unit):ActionResult=try { work();ActionResult.Success } catch(e:Exception){ActionResult.Error(e.message?:"Operation failed")}
    suspend fun restoreSession()=actionMutex.withLock {
        val actor=api.session
        if(actor==null||actor.text("role")!="conductor"||actor.text("expires_at")<=stamp()){
            api.session=null
            prefs.setLoggedIn(false)
            return@withLock
        }
        api.snapshot?.let { render(it) }
        runCatching { refresh() }
        prefs.setLoggedIn(api.signedIn && api.snapshot!=null)
        if(api.signedIn){startPolling();startGpsTrackingIfPermitted()}
    }
    private fun startPolling(){
        polling?.cancel()
        polling=scope.launch {
            com.example.data.device.RouteRecordingService.recover(api)
            var wait=5000L
            while(isActive&&api.signedIn){
                actionMutex.withLock {
                    if(api.session?.text("expires_at").orEmpty()<=stamp())api.session=null
                    if(api.signedIn){
                        val result=runCatching { api.sync();refresh() }
                        wait=if(result.isSuccess)5000L else (wait*2).coerceAtMost(30000L)
                        if(result.isFailure)renderQueue()
                    }
                }
                if(api.signedIn)delay(wait)
            }
            if(!api.signedIn){TripTrackingService.stop(api.app);prefs.setLoggedIn(false)}
        }
    }
    private suspend fun refresh() {
        val data=api.refresh()
        render(data)
        if(data.rows("trip_sessions").none { it.text("status")=="ongoing"&&TripTrackingService.allowed(data,it.text("id")) })
            TripTrackingService.stop(api.app)
    }
    private fun day(iso:String):String=when(iso.take(10)){
        stamp().take(10)->"Today"
        stamp(System.currentTimeMillis()-86400000L).take(10)->"Yesterday"
        else->"Earlier"
    }
    private suspend fun render(data:JSONObject) {
        val identity=api.session?:return
        val school=identity.text("school_id");val user=identity.text("user_id")
        val profile=data.rows("users").firstOrNull { it.text("id")==user }
        val current=data.rows("trip_sessions").firstOrNull{it.text("status")=="ongoing"}
        val bus=data.rows("buses").firstOrNull{it.text("id")==current?.text("bus_id")}?:data.rows("buses").firstOrNull()
        if(current!=null&&prefs.getCurrent().selectedTripId!=current.text("trip_template_id"))prefs.setSelectedTripId(current.text("trip_template_id"))
        prefs.setServerProfile(school,user,profile?.text("full_name").orEmpty(),bus?.text("school_bus_number")?:"Backup",bus?.text("registration_number").orEmpty(),data.getJSONObject("school").text("school_name"),data.getJSONObject("school").text("timezone"),profile?.text("display_code").orEmpty())
        val sessions=data.rows("trip_sessions");val templates=data.rows("trip_templates")
        api.publishRouteSnapshot(identity,data)
        val trips=templates.mapIndexed { i,t ->
            val s=sessions.filter { it.text("trip_template_id")==t.text("id") }.maxByOrNull { it.text("started_at") }
            TripEntity(t.text("id"),school,user,data.rows("buses").firstOrNull { it.text("id")==t.text("bus_id") }?.text("school_bus_number").orEmpty(),t.text("trip_name"),if(t.text("trip_type")=="pickup")"Pickup" else "Drop",when(s?.text("status")){"ongoing"->"Running";"completed"->"Completed";else->"Not Started"},s?.text("started_at"),s?.text("ended_at"),t.text("route_id"),i)
        }
        val stopsById=data.rows("route_stops").associateBy {it.text("id")}
        assignedStops.value=data.rows("student_trip_assignments").filter { it.optBoolean("is_active",true) }
            .groupBy { it.text("trip_template_id") }.mapValues { (_,assignments) ->
                assignments.associate { it.text("student_id") to (stopsById[it.text("assigned_route_stop_id")]?.optInt("stop_sequence")?:0) }
            }
        val students=data.rows("students").mapIndexed { i,s ->
            StudentEntity(s.text("id"),school,s.text("admission_number"),s.text("full_name"),0,i)
        }
        val pendingEvents=api.queued()
        // Room keys attendance by template and student. Keep the same latest session as the trip card.
        val displayedSessions = sessions.groupBy { it.text("trip_template_id") }
            .values.map { group -> group.maxBy { it.text("started_at") } }
            .filter { it.text("status") in setOf("ongoing", "completed") }
            .associateBy { it.text("id") }
        val records=data.rows("attendance").mapNotNull { a ->
            val t = displayedSessions[a.text("trip_session_id")] ?: return@mapNotNull null
            val chain=pendingEvents.filter { it.text("trip_id")==t.text("id")&&it.text("student_id")==a.text("student_id") }
            val queued=chain.lastOrNull()?.takeIf{chain.withIndex().all{(i,e)->!e.rejected()&&e.optInt("expected_version")==a.optInt("version")+i}}
            val status=when(queued?.text("action")){"mark_boarded"->"boarded";"mark_deboarded"->"deboarded";"mark_absent"->"absent";"undo"->"pending";else->a.text("status")}
            AttendanceEntity(t.text("trip_template_id"),a.text("student_id"),school,status.replaceFirstChar { it.uppercase() },a.text("recorded_at").ifBlank { null },System.currentTimeMillis())
        }
        db.withTransaction {
            db.tripDao().clearAll();db.studentDao().clearAll();db.attendanceDao().clearAll();db.routePathDao().clearAll();db.tripLogDao().clearAll()
            db.tripDao().upsertAll(trips);db.studentDao().upsertAll(students);db.attendanceDao().upsertAll(records)
            db.routePathDao().upsertAll(data.rows("routes").map { r ->
                val stops=data.rows("route_stops").filter { it.text("route_id")==r.text("id") }.sortedBy { it.optInt("stop_sequence") }.map { rs -> data.rows("stops").firstOrNull { it.text("id")==rs.text("stop_id") }?.text("stop_name").orEmpty() }
                RoutePathEntity(r.text("id"),r.text("route_name"),stops.joinToString(" → "),"",stops.firstOrNull().orEmpty(),stops.getOrNull(1).orEmpty(),stops.lastOrNull().orEmpty(),0)
            })
            db.tripLogDao().upsertAll(sessions.flatMap { s -> listOfNotNull(
                TripLogEntity(s.text("id")+":start",s.text("trip_template_id"),s.text("trip_name_snapshot"),s.text("trip_type_snapshot"),day(s.text("started_at")),s.text("started_at").take(10),"Started",s.text("started_at"),0),
                if(s.text("ended_at").isNotBlank())TripLogEntity(s.text("id")+":end",s.text("trip_template_id"),s.text("trip_name_snapshot"),s.text("trip_type_snapshot"),day(s.text("ended_at")),s.text("ended_at").take(10),"Ended",s.text("ended_at"),1) else null) })
        };renderQueue()
    }
    private suspend fun renderQueue()=db.withTransaction {
        db.syncEventDao().clearAll()
        db.syncEventDao().upsertAll(api.queued().map { e -> SyncEventEntity(e.text("client_event_id").ifBlank { e.text("client_location_id") },e.text("client_event_id"),e.text("trip_id"),e.text("student_id").ifBlank { null },e.text("student_name"),if(e.rejected()) "Review: "+e.text("failure")+" "+e.text("reason") else e.text("action").ifBlank { "GPS" },e.text("device_recorded_at"),false,e.optLong("created_at")) })
    }
    suspend fun login(username:String,password:String,school:String):ActionResult=actionMutex.withLock { attempt {
        api.login(school.trim(),username.trim(),password,"conductor")
        try {
            prefs.setLastAction(null)
            refresh()
            prefs.setLoggedIn(true,api.session!!.text("user_id"))
            startPolling()
            startGpsTrackingIfPermitted()
        }catch(e:Exception){api.session=null;prefs.setLoggedIn(false);throw e}
    }}
    suspend fun reviewRejected(id:String):ActionResult=actionMutex.withLock { attempt {
        val current=api.refresh()
        api.archiveRejected(id)
        prefs.setLastAction(null)
        render(current)
    } }
    suspend fun signOut()=actionMutex.withLock {
        com.example.data.device.RouteRecordingService.signOut()
        TripTrackingService.stop(api.app)
        polling?.cancel()
        prefs.setLoggedIn(false)
        prefs.setLastAction(null)
        runCatching { api.logout() }
        api.session=null
    }
    suspend fun selectTrip(tripId:String)=prefs.setSelectedTripId(tripId)
    suspend fun toggleSimulatedConnectivity(){syncPendingIfOnline()}
    suspend fun synchronizeNow(manual:Boolean=true):ActionResult=actionMutex.withLock { attempt {
        val failed=api.sync(manual).firstOrNull { !it.optBoolean("ok") }
        refresh()
        if(failed!=null)throw Exception(failed.text("message"))
        check(api.queued().isEmpty()){"Events pending. Check sync details."}
    } }
    suspend fun syncPendingIfOnline(){if(api.signedIn&&networkMonitor.isCurrentlyConnected())synchronizeNow(manual=false)}
    suspend fun markAttendance(tripId:String,student:StudentEntity,newStatus:String,forceOverride:Boolean=false):ActionResult=actionMutex.withLock { attempt {
        val s=currentSession(tripId)?:throw Exception("Start the trip first");check(s.text("status")=="ongoing"){"Start the trip first"}
        val action=when(newStatus){"Boarded"->"mark_boarded";"Deboarded"->"mark_deboarded";"Absent"->"mark_absent";else->throw Exception("Invalid attendance")}
        val existing=db.attendanceDao().getRecord(tripId,student.id)
        check(existing!=null){"Student outside this roster"}
        val features=api.snapshot!!.getJSONObject("features")
        check(features.optBoolean("conductor.attendanceAccess")&&features.optBoolean("attendance.busAppMarking")){"Attendance disabled"}
        check(features.optBoolean("attendance.mark"+newStatus)){"Attendance action disabled"}
        if(existing.status!="Pending"){
            check(forceOverride){"Undo the last mark before changing attendance"}
            queueUndo(tripId,student.id,student.name)
        }
        val a=api.snapshot!!.rows("attendance").first { it.text("trip_session_id")==s.text("id")&&it.text("student_id")==student.id }
        val pending=nextVersion(a,s.text("id"),student.id)
        val mark=JSONObject().put("type","attendance").put("trip_id",s.text("id")).put("student_id",student.id).put("student_name",student.name).put("action",action).put("client_event_id",UUID.randomUUID().toString()).put("expected_version",pending).put("device_recorded_at",stamp()).put("created_at",System.currentTimeMillis())
        api.enqueue(mark);api.rememberMark(mark)
        prefs.setLastAction(LastAttendanceAction(tripId,student.id,student.name,"Pending",null,newStatus,formatNow()))
        render(api.snapshot!!);scope.launch { syncPendingIfOnline() }
    } }
    private fun nextVersion(a:JSONObject,trip:String,student:String):Int {
        var version=a.getInt("version")
        for(event in api.queued().filter{it.text("trip_id")==trip&&it.text("student_id")==student}){
            check(!event.rejected()&&event.getInt("expected_version")==version){"Resolve attendance conflict before editing"}
            version++
        }
        return version
    }
    private suspend fun queueUndo(template:String,student:String,name:String) {
        val s=checkNotNull(currentSession(template))
        check(s.text("status")=="ongoing"){"Completed trips cannot be changed"}
        val data=checkNotNull(api.snapshot)
        check(data.getJSONObject("features").optBoolean("conductor.attendanceCorrections")){"Corrections disabled"}
        val permissions=data.getJSONObject("features")
        check(permissions.optBoolean("attendance.undoAttendance")&&permissions.optBoolean("attendance.editAttendance")){"Undo disabled"}
        val trip=s.text("id")
        val a=data.rows("attendance").first{it.text("trip_session_id")==trip&&it.text("student_id")==student}
        val version=nextVersion(a,trip,student)
        val event=JSONObject().put("type","attendance").put("trip_id",trip).put("student_id",student)
            .put("student_name",name).put("action","undo").put("client_event_id",UUID.randomUUID().toString())
            .put("expected_version",version).put("device_recorded_at",stamp()).put("created_at",System.currentTimeMillis())
        val local=api.queued().lastOrNull{it.text("trip_id")==trip&&it.text("student_id")==student}?:api.lastMark()
        if(local!=null&&local.text("trip_id")==trip&&local.text("student_id")==student&&local.optInt("expected_version")==version-1){
            event.put("undo_of_client_event_id",local.eventId())
        }else{
            val events=(api.request("/trips/$trip/attendance-events") as JSONArray).objects()
            val target=events.firstOrNull{it.text("student_id")==student&&it.optInt("resulting_version")==version}
            check(target!=null){"Refresh the current attendance event before undo"}
            event.put("undo_of_event_id",target.text("id"))
        }
        api.enqueue(event)
    }
    suspend fun undoLastAttendanceAction():ActionResult=actionMutex.withLock { attempt {
        val last=prefs.getCurrent().lastAction?:throw Exception("Nothing to undo")
        queueUndo(last.tripId,last.studentId,last.studentName)
        prefs.setLastAction(null)
        render(api.snapshot!!)
        scope.launch { syncPendingIfOnline() }
        _undoFeedback.value=UndoFeedbackNotice(last.studentName,last.newStatus,"Pending",formatNow())
    } }
    suspend fun clearLastAction()=prefs.setLastAction(null)
    fun dismissUndoFeedback(){_undoFeedback.value=null}
    suspend fun saveStudentOrder(reordered:List<StudentEntity>){db.studentDao().upsertAll(reordered.mapIndexed { i,s->s.copy(orderIndex=i) })}
    suspend fun startTrip(tripId:String):ActionResult=actionMutex.withLock { attempt {
        check(api.snapshot?.rows("trip_templates")?.any{it.text("id")==tripId&&it.optBoolean("route_recorded")}==true){"Record route first"}
        try { api.request("/trips","POST",JSONObject().put("trip_template_id",tripId)) }
        catch(e:ApiFailure){
            val recovered=e.response?.optJSONObject("active_trip")
            if(e.status!=409||recovered?.text("trip_template_id")!=tripId||recovered.text("started_by_user_id")!=api.session?.text("user_id"))throw e
        }
        refresh()
        check(currentSession(tripId)?.text("status")=="ongoing"){"Trip start unconfirmed. Refresh before retrying."}
        prefs.setSelectedTripId(tripId);startGpsTrackingIfPermitted()
    } }
    suspend fun endTrip(tripId:String):ActionResult=actionMutex.withLock { attempt {
        api.sync();renderQueue()
        val s=currentSession(tripId)?:throw Exception("Trip unavailable")
        check(api.queued().none{it.text("trip_id")==s.text("id")}){"Sync or review all pending trip events before ending"}
        api.request("/trips/${s.text("id")}/end","POST",JSONObject())
        TripTrackingService.stop(api.app);prefs.setLastAction(null);refresh();prefs.updateGps("Offline",formatNow())
    } }
    suspend fun selectRoutePath(tripId:String,pathId:String){ }
    suspend fun addRoutePath(tripId:String,name:String,stops:String,distance:String){ }
    suspend fun updateSetting(confirmEndTrip:Boolean?=null,lockMarkedAttendance:Boolean?=null,pendingReminder:Boolean?=null,darkMode:Boolean?=null)=prefs.updateSettings(confirmEndTrip,lockMarkedAttendance,pendingReminder,darkMode)
    suspend fun resetDemoData(){runCatching { refresh() }}
    suspend fun refreshGpsStatusOnPermissionResult(){if(api.snapshot?.rows("trip_sessions")?.any { it.text("status")=="ongoing" }==true)startGpsTrackingIfPermitted()}
    private suspend fun startGpsTrackingIfPermitted(){
        val data=api.snapshot?:return
        val trip=data.rows("trip_sessions").firstOrNull{it.text("status")=="ongoing"}?:return
        if(!TripTrackingService.allowed(data,trip.text("id"))){TripTrackingService.stop(api.app);return}
        if(!gpsMonitor.hasLocationPermission()){prefs.updateGps("Permission denied");return}
        if(!gpsMonitor.isLocationServiceEnabled()){prefs.updateGps("Enable location");return}
        runCatching { TripTrackingService.start(api.app,trip.text("id")) }.onFailure { prefs.updateGps("Open app to resume tracking") }
    }
    suspend fun recordLiveGpsFix(statusLabel:String,lat:Double?,lng:Double?){prefs.updateGps(statusLabel,formatNow(),lat,lng)}
    fun cleanup(){gpsMonitor.stopTracking();scope.cancel()}
    companion object { fun formatNow()=SimpleDateFormat("hh:mm a",Locale.US).format(Date()) }
}

