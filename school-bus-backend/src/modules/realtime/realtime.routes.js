import { inbox } from '../notifications/notifications.routes.js';
import { createHash } from 'node:crypto';
import { effective, filterOperational } from '../../features.js';

const digest = value => createHash('sha256').update(JSON.stringify(value)).digest('hex');
const sessions = new Map();
const streams = new Set();
let draining=false;
export function drainStreams(){
  draining=true;
  for(const stream of streams) stream.end();
}
export function activeStreams() {
  return [...sessions.values()].reduce((sum,n)=>sum+n,0);
}

import { parentStop, childEta, stopRows, staffState } from '../eta/projection.js';
import { trackingColumns } from '../gps/tracking.js';

export function registerRealtime({ api, scoped, activeAssignment, tripScope, tripActor, authenticate, totals }) {
  api.get('/events', async (request, response, next) => {
    try {
      if(draining) return response.end();
      streams.add(response);
      response.once('close',()=>streams.delete(response));
      const { sessionId } = request.actor;
      const count = sessions.get(sessionId) || 0;
      if (count >= 4 || activeStreams() >= 64) return response.status(429).end();
      sessions.set(sessionId,count+1);
      let timer;
      response.once('close', () => {
        clearTimeout(timer);
        const remaining = sessions.get(sessionId)-1;
        if (remaining) sessions.set(sessionId,remaining);
        else sessions.delete(sessionId);
      });
      response.setTimeout(30000,()=>response.destroy());
      response.setHeader('Content-Type', 'text/event-stream');
      response.setHeader('Cache-Control', 'no-cache, no-store');
      response.setHeader('Connection', 'keep-alive');
      response.flushHeaders();
      let last = '';
      let previousRights, previousChanges;
      let sequence = 0;
      let previousPermissions = [];

      const send = async () => {
        const changes = {};
        const data = await scoped(request, async (client,policy) => {
          await client.query("SET LOCAL statement_timeout='8s'");
          const { role, userId } = request.actor;
          let permissions = [];
          if (role === 'parent') {
            permissions = (await client.query(`SELECT DISTINCT l.student_id AS id FROM parent_student_links l
            JOIN students s ON s.id=l.student_id AND s.school_id=l.school_id AND s.is_active
            WHERE l.parent_user_id=$1 AND l.is_active AND l.verification_status='verified'`, [userId])).rows;
          } else if (role === 'conductor') {
            permissions = (await client.query(`SELECT DISTINCT a.bus_id AS id FROM bus_staff_assignments a
            WHERE a.user_id=$1 AND a.staff_role='conductor' AND ${activeAssignment}`, [userId])).rows;
          }
          const currentPermissions = new Set(permissions.map(row => row.id));
          if (previousPermissions.some(id => !currentPermissions.has(id))) return null;
          previousPermissions = [...currentPermissions];
          const rights = digest([effective(policy,request.actor),role==='parent'
            ? previousPermissions.sort().map(id=>effective(policy,request.actor,id)) : []]);
          if (previousRights && previousRights !== rights) return null;
          previousRights = rights;
          const alerts = await inbox(client,request.actor,true);
          changes.notifications = digest(filterOperational(request,'/notifications',alerts,policy));
          if (role==='school_admin') {
            changes.management = (await client.query('SELECT count(*) AS revision FROM audit_logs')).rows[0].revision;
          }
          if (request.actor.role === 'parent') {
            return (await client.query(`SELECT a.student_id,a.status,a.version,t.id AS trip_id,t.status AS trip_status,${trackingColumns},${parentStop} FROM parent_student_links p JOIN attendance a ON a.student_id=p.student_id AND a.school_id=p.school_id JOIN trip_sessions t ON t.id=a.trip_session_id AND t.school_id=a.school_id LEFT JOIN bus_live_state l ON l.bus_id=t.bus_id AND l.school_id=t.school_id AND l.active_trip_session_id=t.id LEFT JOIN trip_session_students ss ON ss.trip_session_id=t.id AND ss.student_id=a.student_id AND ss.school_id=t.school_id WHERE p.parent_user_id=$1 AND p.is_active AND p.verification_status='verified' AND EXISTS (SELECT 1 FROM students s WHERE s.id=p.student_id AND s.school_id=p.school_id AND s.is_active) AND t.id=(SELECT tt.id FROM trip_sessions tt JOIN attendance aa ON aa.trip_session_id=tt.id WHERE aa.student_id=a.student_id AND tt.status='ongoing' ORDER BY tt.started_at DESC,tt.id DESC LIMIT 1) AND t.status='ongoing' ORDER BY a.student_id LIMIT 200`, [request.actor.userId])).rows.map(childEta);
          }
          return (await client.query(`SELECT t.id AS trip_id,t.status,t.bus_id,(SELECT sum(version) FROM attendance WHERE trip_session_id=t.id) AS revision,${totals},${trackingColumns},${stopRows('l.active_trip_session_id')} FROM trip_sessions t LEFT JOIN bus_live_state l ON l.bus_id=t.bus_id AND l.school_id=t.school_id AND l.active_trip_session_id=t.id WHERE t.status='ongoing' AND ${tripScope('t','$1','$2')} ORDER BY t.started_at DESC,t.id LIMIT 200`, tripActor(request))).rows.flatMap(staffState).slice(0,200);
        });
        if (response.destroyed || response.writableEnded) return;
        if (data === null || response.writableNeedDrain) return response.end();
        changes.attendance = digest(data.map(row=> {
          const revision = row.revision;
          delete row.revision;
          return row.attendance_totals ? [row.trip_id,revision] : null;
        }));
        const body = JSON.stringify(data);
        const fingerprint = digest(body);
        const refresh = Object.keys(changes).filter(key=>previousChanges && previousChanges[key]!==changes[key]);
        previousChanges = changes;
        // Periodically reconcile records outside the bounded live projection.
        if (++sequence % 6 === 0) refresh.push('snapshot');
        const frame = (type,json) => `event: ${type}\ndata: ${json}\nid: ${sequence}:${type}\n\n`;
        let output = fingerprint !== last ? frame('state',body) : '';
        last = fingerprint;
        if (refresh.length) output += frame('refresh',JSON.stringify(refresh));
        if (Buffer.byteLength(output)>512*1024) return response.end();
        response.write(output || ': heartbeat\n\n');
      };
      const poll = async () => {
        if (response.destroyed || response.writableEnded) return;
        try {
          const actor = await authenticate(request.tokenDigest);
          if (actor.sessionId !== request.actor.sessionId || actor.role !== request.actor.role || actor.userId !== request.actor.userId || actor.schoolId !== request.actor.schoolId) return response.end();
          await send();
          if (!response.destroyed && !response.writableEnded) timer = setTimeout(poll, 5000);
        } catch {
          response.end();
        }
      };
      await poll();
    } catch (error) { next(error); }
  });
}

