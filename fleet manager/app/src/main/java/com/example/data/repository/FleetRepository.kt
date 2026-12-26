package com.example.data.repository

import android.app.Application
import com.example.data.*
import com.example.data.local.*
import com.example.data.seed.FleetSeedData
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

class FleetRepository(application:Application, private val scope:CoroutineScope, private val preferences:FleetPreferences) {
    private val labels = application.getSharedPreferences("fleet_display_numbers", 0)

    // Called under the repository lock. Never reuse a retired number.
    private fun displayNumber(school: String, kind: String, id: String): Long {
        val prefix = "$school/$kind/"
        val key = prefix + id
        if (labels.contains(key)) return labels.getLong(key, 0)
        val next = labels.getLong(prefix, if (kind == "route") 100L else 0L) + 1
        labels.edit().putLong(prefix, next).putLong(key, next).apply()
        return next
    }

    private val api=BackendApi(application)
    private val lock=Mutex()
    private val state=MutableStateFlow<FleetSnapshot?>(null)
    private var events:Job?=null
    private val refresh=Channel<Unit>(Channel.CONFLATED)
    val sessionFlow=MutableStateFlow(SessionState())
    val notice=MutableStateFlow("")
    val notificationSettingsFlow=preferences.notificationSettingsFlow
    val themeModeFlow=preferences.themeModeFlow
    suspend fun setThemeMode(mode:ThemeMode)=preferences.setThemeMode(mode)
    suspend fun updateNotificationSetting(key:String,enabled:Boolean)=preferences.updateNotificationSetting(key,enabled)

    init {
        scope.launch {
            while(isActive) {
                withTimeoutOrNull(30000) { refresh.receive() }
                lock.withLock {
                    if(api.session!=null) runCatching { hydrate() }.onFailure { failed(it) }
                }
            }
        }
    }
    private fun clear(){
        events?.cancel()
        api.disconnect()
        state.value=null
        FleetSeedData.livePins=emptyList()
        FleetSeedData.liveRoutes=emptyMap()
        FleetSeedData.routesDirectory=emptyList()
        FleetSeedData.roster=emptyMap()
        sessionFlow.value=SessionState()
        api.clear()
    }
    private fun failed(error:Throwable) {
        if(error is ApiFailure && error.status in listOf(401,403)){
            clear()
            notice.value="Session expired or access withdrawn. Sign in again."
        } else {
            state.value?.let { cached ->
                sessionFlow.value=cached.profile.copy(isOfflineMode=true)
            }
            notice.value="Offline • last known data only. Retrying…"
        }
    }
    private fun connect(){
        val token=api.session!!.getString("token")
        events=scope.launch {
            var wait=1000L
            while(isActive){
                runCatching { api.listen(token){ wait=1000L; refresh.trySend(Unit) } }
                ensureActive()
                refresh.trySend(Unit)
                delay(wait)
                wait=(wait*2).coerceAtMost(30000)
            }
        }
    }
    suspend fun restore()=lock.withLock {
        runCatching {
            api.restore()
            if(api.session!=null) { connect(); hydrate() }
        }.onFailure { failed(it) }
        Unit
    }
    suspend fun signIn(school: String, manager: String, password: String): Result<Unit> = lock.withLock {
        runCatching {
            clear()
            api.login(school, manager, password)
            hydrate()
            connect()
        }.onFailure { clear() }
    }
    suspend fun signOut()=lock.withLock {
        events?.cancel()
        runCatching { api.request("/auth/logout","POST",JSONObject()) }
        clear()
        notice.value=""
    }
    private suspend fun hydrate(){
        val identity=checkNotNull(api.session)
        val permissions=api.request("/me/features") as JSONObject
        fun enabled(key:String)=permissions.optBoolean(key,true)
        val data=api.request("/me/snapshot") as JSONObject
        val actor=data.getJSONObject("actor")
        if(actor.text("role")!="fleet_manager" || actor.text("userId")!=identity.text("user_id") ||
            actor.text("schoolId")!=identity.text("school_id") || data.getJSONObject("school").text("id")!=identity.text("school_id"))
            throw ApiFailure(403,"Account mismatch")
        val live=if(enabled("fleetManager.liveMap") && enabled("liveGps.fleetLiveMap"))
            (api.request("/fleet/live") as JSONArray).objects() else emptyList()
        val records=mutableListOf<JSONObject>()
        if(enabled("fleetManager.tripRecords")) do {
            val page=(api.request("/trips?status=completed&limit=200&offset="+records.size) as JSONArray).objects()
            records.addAll(page)
        } while(page.size==200)
        val snapshot=withContext(Dispatchers.Default){ FleetSnapshot(data,live,records,::displayNumber) }
        FleetSeedData.livePins=if(enabled("fleetManager.liveMap") && enabled("liveGps.fleetLiveMap")) snapshot.livePins else emptyList()
        FleetSeedData.liveRoutes=if(FleetSeedData.livePins.isEmpty()) emptyMap() else snapshot.liveRoutes
        FleetSeedData.routesDirectory=snapshot.routes
        FleetSeedData.roster=snapshot.roster
        state.value=snapshot
        sessionFlow.value=snapshot.profile
        val disabled=listOf("liveMap","tripRecords","alerts","tripManagement","busManagement","conductorManagement").filterNot { enabled("fleetManager."+it) }
        notice.value="Admin required for setup changes"+if(disabled.isEmpty()) "" else " • Restricted: "+disabled.joinToString()
    }
    suspend fun setOfflineMode(offline:Boolean){ refresh.trySend(Unit) }
    private fun deny(){ if(!sessionFlow.value.isOfflineMode) notice.value="School administrator access required" }
    private fun <T> denied():Result<T>{ deny(); return Result.failure(IllegalAccessException(notice.value)) }
    fun generateTempPassword()="Admin only"
    suspend fun markAlertRead(alert:AlertEntity)=lock.withLock {
        val id=state.value?.data?.rows("notifications")?.singleOrNull { it.keyId()==alert.id && alert.schoolId==sessionFlow.value.schoolId }?.getString("id") ?: return@withLock
        runCatching { api.request("/notifications/$id/read","PATCH",JSONObject()); hydrate() }.onFailure { failed(it) }
        Unit
    }
    suspend fun setTripStatus(trip:TripEntity,nextStatus:String):Result<String> =lock.withLock {
        runCatching {
            val data=checkNotNull(state.value).data
            check(trip.schoolId==sessionFlow.value.schoolId && !sessionFlow.value.isOfflineMode)
            val template=data.rows("trip_templates").single { it.keyId()==trip.id }.getString("id")
            if(nextStatus=="Ongoing") api.request("/trips","POST",JSONObject().put("trip_template_id",template))
            else {
                require(nextStatus=="Completed") { "Only active trips can be completed" }
                val id=data.rows("trip_sessions").single { it.text("trip_template_id")==template && it.text("status")=="ongoing" }.getString("id")
                api.request("/trips/$id/end","POST",JSONObject())
            }
            refresh.trySend(Unit)
            nextStatus
        }.onFailure { if(it is ApiFailure && it.status==401) failed(it) else notice.value=it.message ?: "Update failed" }
    }
    fun observeBuses(schoolId:String)=combine(state,sessionFlow) { snapshot,session ->
        val buses=snapshot?.takeIf { it.profile.schoolId==schoolId }?.buses.orEmpty()
        if(session.isOfflineMode) buses.map { it.copy(status="Cached",mapXFraction=-1f,etaText="--") } else buses
    }
    fun observeConductors(schoolId:String)=state.map { it?.takeIf { it.profile.schoolId==schoolId }?.conductors.orEmpty() }
    fun observeTrips(schoolId:String)=state.map { it?.takeIf { it.profile.schoolId==schoolId }?.trips.orEmpty() }
    fun observeAlerts(schoolId:String)=state.map { it?.takeIf { it.profile.schoolId==schoolId }?.alerts.orEmpty() }
    fun observeRecords(schoolId:String)=state.map { it?.takeIf { it.profile.schoolId==schoolId }?.records.orEmpty() }
    fun observeBusById(id:Long,schoolId:String)=observeBuses(schoolId).map { list -> list.find { it.id==id } }
    fun observeConductorById(id:Long,schoolId:String)=observeConductors(schoolId).map { list -> list.find { it.id==id } }
    fun observeTripById(id:Long,schoolId:String)=observeTrips(schoolId).map { list -> list.find { it.id==id } }
    fun observeTripsByBus(number:String,schoolId:String)=observeTrips(schoolId).map { list -> list.filter { it.busNumber==number } }
    suspend fun addBus(
        schoolId: String,
        busNumber: String,
        registrationNumber: String,
        existingBuses: List<BusEntity>,
        status: String = "Offline",
        tripType: String = "Pickup",
        capacityCount: Int = 28
    ): Result<Long> = denied()
    suspend fun updateBus(
        bus: BusEntity,
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        existingBuses: List<BusEntity>
    ): Result<Unit> = denied()
    suspend fun deleteBus(busId: Long, schoolId: String): Result<Unit> = denied()
    suspend fun refreshBusTelemetry(busId: Long, schoolId: String, timestamp: String) { refresh.trySend(Unit) }
    suspend fun refreshAllBusTelemetry(schoolId: String, timestamp: String) { refresh.trySend(Unit) }
    suspend fun stepSimulatedTelemetry(schoolId: String, timestamp: String) { refresh.trySend(Unit) }
    suspend fun addConductor(
        schoolId: String,
        fullName: String,
        phone: String,
        username: String,
        existingConductors: List<ConductorEntity>
    ): Result<Long> = denied()
    suspend fun updateConductor(
        conductor: ConductorEntity,
        newName: String,
        newPhone: String
    ): Result<Unit> = denied()
    suspend fun toggleConductorStatus(conductor: ConductorEntity): String { deny(); return conductor.status }
    suspend fun deleteConductor(conductorId: Long, schoolId: String) = deny()
    suspend fun addTrip(
        schoolId: String,
        name: String,
        tripType: String,
        busNumber: String,
        conductorName: String,
        existingTrips: List<TripEntity>,
        status: String = "Scheduled",
        scheduledTime: String? = null
    ): Result<Long> = denied()
    suspend fun updateTrip(
        trip: TripEntity,
        newName: String,
        newType: String,
        newBus: String,
        newConductor: String,
        existingTrips: List<TripEntity>,
        newStatus: String = trip.status,
    ): Result<Unit> = denied()
    suspend fun toggleTripStatus(trip: TripEntity): String = setTripStatus(trip,if(trip.status=="Ongoing") "Completed" else "Ongoing").getOrDefault(trip.status)
    suspend fun deleteTrip(tripId: Long, schoolId: String) = deny()
    suspend fun deleteAlert(alertId: Long, schoolId: String) = deny()
}
