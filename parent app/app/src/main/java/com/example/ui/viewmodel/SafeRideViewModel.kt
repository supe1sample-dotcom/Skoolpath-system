package com.example.ui.viewmodel

import android.app.Application
import android.net.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.model.*
import com.example.data.repository.SafeRideRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.*
import org.json.JSONObject
import java.util.UUID

data class SafeRideUiState(
    val selectedChildId:String="", val attendanceChildId:String="", val school:String="",
    val themeMode:ThemeMode=ThemeMode.SYSTEM,val parentPhone:String="", val parentName:String="", val parentInitials:String="",
    val children:List<ChildBusInfo> = emptyList(),val notifications:List<SafeRideNotification> = emptyList(),
    val prefsByChild:Map<String,ChildNotificationPrefs> = emptyMap(),
    val attendanceByChild:Map<String,List<AttendanceRecord>> = emptyMap(),
    val isSignedOut:Boolean=true,val lastSavedStopName:String?=null,val lastAddedStudentName:String?=null,
    val message:String="",val busy:Boolean=false,val isRefreshingHome:Boolean=false
){
    val isRefreshingEta get()=isRefreshingHome
    val isAttendanceLoading get()=isRefreshingHome
    val activeBusCount get()=children.filter { it.isRunning }.distinctBy { it.runningBusId ?: it.id }.size
    val nextArrivalMinutes get()=children.mapNotNull { it.etaMinutes }.minOrNull()
    val unreadNotificationCount get()=notifications.count { !it.isRead }
    fun getChild(childId:String)=children.find { it.id==childId }
    fun offline()=copy(message="Offline · cached data",isRefreshingHome=false,children=children.map {
        it.copy(latitude=null,longitude=null,etaMinutes=null,location="Offline · "+it.location.removePrefix("Offline · "),lastUpdatedLabel="Unavailable")
    })
}
class SafeRideViewModel(app:Application):AndroidViewModel(app){
    private val state=MutableStateFlow(SafeRideUiState())
    val uiState=state.asStateFlow()
    private val presenter=ParentAlerts(app)
    private val api=ParentApi()
    private val store=SessionStore(app.getSharedPreferences("parent_auth_"+com.example.BuildConfig.BACKEND_URL.hashCode(),0))
    private val repo=SafeRideRepository(app)
    private var session=store.read()
    private var stream:Job?=null
    private var foreground=true
    private val lock=Mutex()
    private var alerts=listOf<SafeRideNotification>()
    private var hidden=setOf<String>()
    private var previous=setOf<String>()
    private val network=app.getSystemService(ConnectivityManager::class.java)
    private val callback=object:ConnectivityManager.NetworkCallback(){
        override fun onAvailable(network:Network){ viewModelScope.launch { connect() } }
        override fun onLost(network:Network){viewModelScope.launch { if(session!=null)state.update{it.offline()} }}
    }
    init{
        network.registerDefaultNetworkCallback(callback)
        viewModelScope.launch { repo.themeMode.distinctUntilChanged().collect { theme->state.update { it.copy(themeMode=theme) } } }
        connect()
    }
    override fun onCleared(){ network.unregisterNetworkCallback(callback) }
    fun setAppInForeground(value:Boolean){foreground=value;connect()}
    private fun connect(){
        stream?.cancel()
        val actor=session?:return
        if(!foreground)return
        stream=viewModelScope.launch {
            val changes=kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            launch {
                var tries=0
                while(isActive){
                    try{api.events(actor.getString("token")){tries=0;changes.trySend(Unit)}}
                    catch(e:Exception){ensureActive();changes.trySend(Unit)}
                    delay(retryDelay(tries++))
                }
            }
            while(isActive){
                refresh(actor)
                withTimeoutOrNull(20000){changes.receive()}
                delay(500)
            }
        }
    }
    private suspend fun refresh(actor:JSONObject,write:suspend(String)->Unit={}){
        lock.withLock {
            if(actor!==session)return
            try{
                val token=actor.getString("token")
                write(token)
                val data=api.call("/me/snapshot",token)
                val who=data.getJSONObject("actor")
                check(who.str("userId")==actor.getString("user_id") && who.str("schoolId")==actor.getString("school_id"))
                val flags=data.linked().associate { s->
                    val id=UUID.fromString(s.getString("id")).toString()
                    id to api.call("/me/features?student_id="+id,token)
                }
                val next=data.projectParent(flags)
                if(actor!==session)return
                alerts=next.notifications
                if(foreground)runCatching { presenter.show(who.str("schoolId")+"_"+who.str("userId"),alerts,next.prefsByChild) }
                state.update { old-> next.copy(themeMode=old.themeMode,
                    selectedChildId=next.getChild(old.selectedChildId)?.id?:next.selectedChildId,
                    attendanceChildId=next.getChild(old.attendanceChildId)?.id?:next.attendanceChildId,
                    notifications=alerts.filterNot { it.id in hidden },lastSavedStopName=old.lastSavedStopName,
                    lastAddedStudentName=old.lastAddedStudentName,message=if(next.children.isEmpty())"No verified children" else "") }
            }catch(e:Exception){
                currentCoroutineContext().ensureActive()
                if(actor!==session)return
                when((e as? RequestFailure)?.status){
                    401,403->clear("Session or access changed. Sign in again.")
                    else->state.update { if(e is java.io.IOException)it.offline() else it.offline().copy(message="Could not refresh · cached data") }
                }
            }
        }
    }
    private fun clear(reason:String){
        session=null;stream?.cancel()
        alerts=emptyList();hidden=emptySet();previous=emptySet()
        state.value=SafeRideUiState(themeMode=state.value.themeMode,message=reason)
        store.save(null)
        presenter.clear()
    }
    fun logOut(){
        val token=session?.str("token")
        clear("")
        if(token!=null)viewModelScope.launch { runCatching { api.call("/auth/logout",token,JSONObject()) } }
    }
    fun login(school:String,admission:String,password:String){
        if(state.value.busy || session!=null)return
        state.update { it.copy(busy=true,message="") }
        viewModelScope.launch {
            try{
                require(school.length in 1..80 && admission.length in 1..100)
                val result=api.call("/auth/login",body=parentLoginBody(school,admission,password))
                check(result.str("role")=="parent" && result.str("token").isNotBlank())
                store.save(result);session=result;connect()
            }catch(e:Exception){
                state.update { it.copy(message=when((e as? RequestFailure)?.status){
                    429->"Please wait before trying again."
                    401,403->"Invalid school code, admission number or password."
                    else->"Unable to sign in. Check your connection and try again."
                }) }
            }finally{state.update { it.copy(busy=false) }}
        }
    }
    private fun perform(write:suspend(String)->Unit={}){
        val actor=session?:return
        viewModelScope.launch { refresh(actor,write) }
    }
    fun refreshAllEtas(){if(session!=null){state.update{it.copy(isRefreshingHome=true)};perform()}}
    fun refreshEta(childId:String){if(state.value.getChild(childId)!=null)refreshAllEtas()}
    fun setThemeMode(mode:ThemeMode){viewModelScope.launch { repo.setThemeMode(mode) }}
    fun selectChild(id:String){if(state.value.getChild(id)!=null)state.update{it.copy(selectedChildId=id, attendanceChildId=id)}}
    fun selectAttendanceChild(id:String){if(state.value.getChild(id)!=null)state.update{it.copy(attendanceChildId=id, selectedChildId=id)}}
    fun addStudentByVerification(school:String,number:String):Boolean{
        val child=state.value.children.singleOrNull { it.admissionNumber.equals(number,true) && state.value.school.equals(school,true) }?:return false
        state.update{it.copy(selectedChildId=child.id,attendanceChildId=child.id,lastAddedStudentName=child.name)}
        return true
    }
    fun clearAddedStudentFeedback(){state.update{it.copy(lastAddedStudentName=null)}}
    fun clearSavedStopFeedback(){state.update{it.copy(lastSavedStopName=null)}}
    fun saveStopForChild(id:String,template:String,name:String){
        val child=state.value.getChild(id)?:return
        if (child.template != template) return
        val stop=child.stops.singleOrNull { it.name==name }?:return
        val owner=session
        perform { token->
            api.call("/me/children/$id/stop",token,JSONObject().put("trip_template_id",child.template).put("route_stop_id",stop.stopId),"PUT")
            if(owner===session)state.update{it.copy(lastSavedStopName=name)}
        }
    }
    private fun preference(id:String,key:String,value:Any){
        if(id in state.value.prefsByChild)perform { api.call("/me/children/$id/notification-preferences",it,JSONObject().put(key,value),"PATCH") }
    }
    fun toggleNotificationPref(id:String,key:NotificationPrefKey){
        val p=state.value.prefsByChild[id]?:return
        preference(id,key.name.lowercase()+"_enabled",!p.isEnabled(key))
    }
    fun setNearStopInterval(id:String,minutes:Int){preference(id,"near_stop_minutes",minutes)}
    fun markNotificationRead(id:String){if(alerts.any { it.id==id })perform { api.call("/notifications/$id/read",it,JSONObject(),"PATCH") }}
    fun markAllNotificationsRead(){
        val ids=state.value.notifications.filterNot { it.isRead }.map { it.id }
        perform { token->ids.forEach { api.call("/notifications/$it/read",token,JSONObject(),"PATCH") } }
    }
    private fun display(ids:Set<String>){previous=hidden;hidden=ids;state.update{it.copy(notifications=alerts.filterNot { n->n.id in ids })}}
    fun dismissNotification(id:String)=display(hidden+id)
    fun clearAllNotifications()=display(alerts.map { it.id }.toSet())
    fun undoClearNotifications()=display(previous)
    fun restoreNotifications()=display(emptySet())
}



