export function registerTripTemplates({ route, scoped, staff, activeAssignment }) {
  route('get', '/me/trip-templates', request => { staff(request); return scoped(request, async client => request.actor.role === 'conductor'
    ? (await client.query(`SELECT t.* FROM recorded_templates t WHERE t.is_active AND t.conductor_user_id=$1 AND EXISTS (SELECT 1 FROM bus_staff_assignments a WHERE a.bus_id=t.bus_id AND a.school_id=t.school_id AND a.user_id=$1 AND a.staff_role='conductor' AND ${activeAssignment})`, [request.actor.userId])).rows
    : (await client.query('SELECT * FROM recorded_templates WHERE is_active')).rows); });
}
