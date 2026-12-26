package com.example.data

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.MainActivity
import com.example.data.model.*

internal fun presentable(alert:SafeRideNotification,prefs:ChildNotificationPrefs?,seen:Set<String>)=
    !alert.isRead && alert.id !in seen && prefs?.isEnabled(alert.prefKey)==true

internal class ParentAlerts(private val app:Application){
    private val manager=app.getSystemService(NotificationManager::class.java)
    private val channel="trip_updates"
    fun clear(){manager.cancelAll()}
    fun show(account:String,alerts:List<SafeRideNotification>,prefs:Map<String,ChildNotificationPrefs>){
        if(Build.VERSION.SDK_INT>=33 && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        if(!manager.areNotificationsEnabled())return
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(channel,"Trip updates",NotificationManager.IMPORTANCE_DEFAULT))
        val store=app.getSharedPreferences("presented_"+account,Context.MODE_PRIVATE)
        val seen=store.getStringSet("ids",emptySet()).orEmpty().toMutableSet()
        val visible=alerts.filter { !it.isRead && prefs[it.childId]?.isEnabled(it.prefKey)==true }.map { it.id }.toSet()
        manager.activeNotifications.filter { it.tag !in visible }.forEach { manager.cancel(it.tag,it.id) }
        for(item in alerts.asReversed()){
            if(!presentable(item,prefs[item.childId],seen))continue
            val intent=Intent(app,MainActivity::class.java).apply {
                action="com.example.OPEN_ALERTS"
                flags=Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val tap=PendingIntent.getActivity(app,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            @Suppress("DEPRECATION")
            val builder=if(Build.VERSION.SDK_INT>=26)Notification.Builder(app,channel) else Notification.Builder(app)
            manager.notify(item.id,1,builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(item.title).setContentText(item.childName+" · "+item.message)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true)
                .setContentIntent(tap).setAutoCancel(true).build())
            seen.add(item.id)
        }
        store.edit().putStringSet("ids",seen).apply()
    }
}
