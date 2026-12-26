package com.example

import com.example.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class SyncQueueTest {
    @Test fun locationRetryPreservesAccuracyAndIdentity(){
        val fix=JSONObject().put("client_location_id","fix").put("type","location")
            .put("trip_id","trip").put("accuracy_meters",42.5)
        val retry=readyBatch(listOf(fix),1000).single().wireEvent()
        assertEquals("fix",retry.eventId())
        assertEquals(42.5,retry.getDouble("accuracy_meters"),0.0)
    }
    private fun event(id:String,student:String)=JSONObject().put("client_event_id",id)
        .put("type","attendance").put("trip_id","trip").put("student_id",student)
        .put("student_name","Local").put("created_at",100)
    private fun ack(id:String,outcome:String,ok:Boolean)=JSONObject().put("id",id).put("outcome",outcome).put("ok",ok)
    @Test fun missingOrUnconfirmedResultsStayDurable(){
        val batch=listOf(event("a","one"),event("b","two"),event("c","three"),event("d","four"))
        val results=listOf(ack("b","duplicate",true),ack("a","applied",true),ack("c","unknown",true))
        val remaining=reconcile(batch,batch,results,1000)
        assertEquals(listOf("c","d"),remaining.map{it.eventId()})
        assertTrue(readyBatch(remaining,1100).isEmpty())
        assertEquals(2,readyBatch(remaining,1100,manual=true).size)
        assertEquals(2,readyBatch(remaining,3100).size)
        val wire=remaining.first().wireEvent()
        for(k in listOf("student_name","created_at","failure","reason","attempts","retry_at"))assertFalse(wire.has(k))
    }
    @Test fun rejectedDependenciesBlockOnlyTheirOwnStudent(){
        val queue=listOf(event("a","one"),event("b","one"),event("c","two"))
        val kept=reconcile(queue,queue.take(1),listOf(ack("a","conflict",false)),0)
        assertTrue(kept.first().rejected())
        assertEquals(listOf("c"),readyBatch(kept,100000).map{it.eventId()})
        assertEquals(listOf("c"),readyBatch(kept,0,manual=true).map{it.eventId()})
        assertEquals(3,kept.size)
    }
}
