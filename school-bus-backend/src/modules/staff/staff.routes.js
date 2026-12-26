export function registerStaff({ lockManagement, fail, required, route, scoped, admin, passwordHash, management }) {
  route('post', '/users', request => {
    admin(request);
    const name = required(request.body?.full_name, 'full_name');
    const staff = ['conductor','fleet_manager'].includes(request.body?.role);
    const email = staff && request.body.email == null ? null : required(request.body?.email, 'email').toLowerCase();
    const password = request.body?.password;
    const role = required(request.body?.role, 'role');
    const phone = management.normalizePhone(request.body?.phone_number ?? null);
    if (!management.validPassword(password))
      throw fail(400,'INVALID_INPUT','Password must contain 4-12 characters without surrounding spaces');
    const fields=['full_name','email','password','role','phone_number'];
    if (role==='conductor') fields.push('bus_id','trip_template_ids');
    if (Object.keys(request.body).some(field=>!fields.includes(field)) || name.length>255 || (email!==null && (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length>254)) || (role==='fleet_manager' && !management.phone(phone)) || (phone!==null&&!management.phone(phone)) || !['school_admin','fleet_manager','conductor','parent'].includes(role)) throw fail(400,'INVALID_INPUT','Invalid account profile, role or password');
    return scoped(request, async client => {
      await lockManagement(client,request);
      await management.feature(client,request,role==='parent'?'studentManagement':role==='school_admin'?'administrativeSettings':'conductorManagement');
      if (role==='conductor' && !phone && !email && (await client.query(`
        SELECT 1 FROM school_memberships m JOIN users u ON u.id=m.user_id
        WHERE m.school_id=$1 AND m.role='conductor' AND lower(trim(u.full_name))=lower(trim($2))
        LIMIT 1`,[request.actor.schoolId,name])).rowCount)
        throw fail(409,'CONFLICT','Duplicate conductor name. Supply a distinct phone number or review the existing account.');
      const user = (await client.query('INSERT INTO users(full_name,email,password_hash,phone_number) VALUES($1,$2,$3,$4) RETURNING id,full_name,email,phone_number', [name,email,passwordHash(password),phone])).rows[0];
      const {rows:[membership]}=await client.query('INSERT INTO school_memberships(school_id,user_id,role,confirmed_fleet_phone,fleet_password_enabled) VALUES($1,$2,$3,$4,$5) RETURNING display_code',
        [request.actor.schoolId,user.id,role,role==='fleet_manager'?phone:null,role==='fleet_manager']);
      if (request.body.trip_template_ids!==undefined) await management.assignTrips(client,request,user.id,request.body.trip_template_ids);
      if (request.body.bus_id!==undefined) await management.assignConductor(client,request,request.body.bus_id,user.id);
      await management.audit(client,request,'create','users',user.id,null,{...user,role});
      return { ...user, role, ...membership };
    });
  });
}
