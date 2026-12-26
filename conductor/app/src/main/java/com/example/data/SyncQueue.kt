package com.example.data

import org.json.JSONObject

internal fun JSONObject.eventId()=text("client_event_id").ifBlank { text("client_location_id") }
internal fun JSONObject.wireEvent()=JSONObject(toString()).apply {
    for(field in listOf("student_name","created_at","failure","retry_at","attempts","reason"))remove(field)
}
internal fun JSONObject.rejected()=text("failure") in setOf("invalid","unauthorized","conflict")
internal fun JSONObject.chain()=if(text("type")=="attendance")text("trip_id")+":"+text("student_id") else eventId()

internal fun readyBatch(queue:List<JSONObject>,now:Long,manual:Boolean=false):List<JSONObject> {
    val blocked=mutableSetOf<String>()
    return queue.asSequence().filter {
        if(it.rejected()||(!manual&&it.optLong("retry_at")>now))blocked.add(it.chain())
        it.chain() !in blocked
    }.take(100).toList()
}

internal fun reconcile(queue:List<JSONObject>,batch:List<JSONObject>,results:List<JSONObject>,now:Long):List<JSONObject> {
    val sent=batch.map { it.eventId() }.toSet()
    val byId=results.groupBy { it.text("id") }
    return queue.filter { event ->
        if(event.eventId() !in sent)return@filter true
        val ack=byId[event.eventId()]?.singleOrNull()
        if(ack?.optBoolean("ok")==true && ack.text("outcome") in setOf("applied","duplicate"))return@filter false
        val attempts=(event.optInt("attempts")+1).coerceAtMost(6)
        event.put("attempts",attempts).put("retry_at",now+1000L*(1 shl attempts))
            .put("failure",ack?.text("outcome")?:"retryable")
            .put("reason",ack?.text("message")?:"Awaiting server confirmation")
        true
    }
}
