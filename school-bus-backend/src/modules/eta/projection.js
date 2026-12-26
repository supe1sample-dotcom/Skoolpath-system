import { tracking } from '../gps/tracking.js';

// Keep the route, live provenance and estimates in the same statement snapshot.
export function stopRows(trip,filter='') {
  return `(SELECT json_agg(json_build_object(
    'destination_override',(SELECT management_features->'destinations'->p.route_id::text FROM schools WHERE id=p.school_id),
    'has_override',(SELECT coalesce((management_features->'destinations') ? p.route_id::text,false) FROM schools WHERE id=p.school_id),
    'id',e.id,'school_id',p.school_id,'trip_session_id',p.trip_session_id,'route_id',p.route_id,
    'route_stop_id',p.route_stop_id,'stop_sequence',p.stop_sequence,'progress_status',p.status,
    'estimated_arrival_at',e.estimated_arrival_at,'remaining_seconds',e.remaining_seconds,
    'calculated_at',e.calculated_at,'updated_at',e.updated_at,'source_location_at',p.eta_source_at,
    'eta_quality',p.eta_quality,'current_run',e.calculated_at=p.eta_evaluated_at)
    ORDER BY p.stop_sequence)
    FROM trip_stop_progress p LEFT JOIN trip_stop_eta e ON e.school_id=p.school_id
      AND e.trip_session_id=p.trip_session_id AND e.route_stop_id=p.route_stop_id
    WHERE p.trip_session_id=${trip} ${filter}) AS eta_rows`;
}

export const selectedStop=(student,parent,fallback)=>`coalesce((
  SELECT sel.route_stop_id FROM parent_stop_selections sel JOIN trip_stop_progress member
    ON member.school_id=sel.school_id AND member.trip_session_id=t.id AND member.route_stop_id=sel.route_stop_id
  WHERE sel.school_id=t.school_id AND sel.student_id=${student} AND sel.parent_user_id=${parent}
    AND sel.trip_template_id=t.trip_template_id),${fallback})`;

export const parentStop=stopRows('l.active_trip_session_id',`AND p.route_stop_id=${selectedStop("a.student_id","$1","ss.assigned_route_stop_id")}`);

function stops(row) {
  const rows=row.eta_rows ?? [];
  delete row.eta_rows;
  const destinations=(process.env.ETA_SCHOOL_ROUTE_STOP_IDS ?? '').toLowerCase().split(',').map(s=>s.trim());
  for (const item of rows) {
    // Use the same date representation as pg-backed REST rows.
    for (const key of ['calculated_at','updated_at','source_location_at','estimated_arrival_at']) {
      if (item[key]) item[key]=new Date(item[key]).toISOString();
    }
    item.school_destination=item.has_override ? item.destination_override===item.route_stop_id : destinations.includes(item.route_stop_id);
    delete item.destination_override;
    delete item.has_override;
    item.eta_availability=item.progress_status!=='upcoming' ? 'reached' :
      row.connection_status!=='online' ? 'offline' :
      row.location_freshness==='stale' ? 'stale' :
      !row.tracking_available || !item.current_run || Date.parse(item.source_location_at)!==+row.last_location_at ?
        'unavailable' : 'fresh';
    delete item.current_run;
    if (item.eta_availability!=='fresh') item.remaining_seconds=item.estimated_arrival_at=null;
  }
  return rows;
}

function fields(item) {
  return {route_stop_id:item?.route_stop_id ?? null,estimated_arrival_at:item?.estimated_arrival_at ?? null,
    remaining_seconds:item?.remaining_seconds ?? null,calculated_at:item?.calculated_at ?? null,
    eta_quality:item?.eta_quality ?? null,eta_availability:item?.eta_availability ?? 'unavailable',
    progress_status:item?.progress_status ?? null};
}

export function childEta(row) {
  return Object.assign(tracking(row),fields(stops(row)[0]));
}

export function fleetEta(row) {
  tracking(row);
  row.stop_etas=stops(row);
  const school=row.stop_etas.filter(s=>s.school_destination);
  row.school_eta=school.length===1 ? school[0] : null;
  return row;
}

export function staffState(row) {
  const items=stops(tracking(row));
  if (!items.length) return [{...row,...fields(null)}];
  return items.map(item=>({...row,...fields(item),stop_sequence:item.stop_sequence,
    school_destination:item.school_destination}));
}

export function activeEstimates(rows) {
  return rows.flatMap(row=>stops(tracking(row)).filter(s=>s.eta_availability==='fresh'));
}
