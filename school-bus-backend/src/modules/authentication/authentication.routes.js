import { perMinute } from '../../shared/rate-limit.js';

export function registerAuthentication({ lockManagement, randomBytes, scryptSync, timingSafeEqual, pool, schoolTransaction, api, hash, fail, required, id, route, scoped }) {
  const limitLogin = perMinute(10);

  function passwordHash(password) {
    const salt = randomBytes(16).toString('hex');
    return `scrypt:${salt}:${scryptSync(password, salt, 64).toString('hex')}`;
  }
  function verifyPassword(password, stored) {
    const valid = /^scrypt:[a-f0-9]{32}:[a-f0-9]{128}$/i.test(stored ?? '');
    const parts = (valid ? stored : `scrypt:${'0'.repeat(32)}:${'0'.repeat(128)}`).split(':');
    const actual = Buffer.from(parts[2], 'hex');
    const candidate = scryptSync(password, parts[1], actual.length);
    return timingSafeEqual(actual, candidate) && valid;
  }

  route('post', '/auth/login', async request => {
    limitLogin(request.ip);
    const body=request.body ?? {};
    const parent=body.admission_number!==undefined;
    const staff=body.staff_code!==undefined;
    const identifier=parent?'admission_number':staff?'staff_code':'email';
    const role=parent?'parent':staff?(body.role??'conductor'):null;
    if ([body.admission_number,body.staff_code,body.email].filter(v=>v!==undefined).length!==1 ||
        (staff && !['conductor','fleet_manager'].includes(role)) || (!staff && body.role!==undefined && body.role!==role))
      throw fail(400,'INVALID_INPUT','Use one valid login identifier');
    const value=required(body[identifier],identifier);
    const login=parent?value:value.toLowerCase();
    required(body.password,'password');
    const password=body.password;
    const schoolCode=required(body.school_code,'school_code');
    const deviceId=required(body.device_id,'device_id');
    if (login.length>(parent?255:254) || password.length>1024 || schoolCode.length>128 || deviceId.length>256)
      throw fail(400,'INVALID_INPUT','Login field is too long');
    const denied=()=>fail(401,'INVALID_CREDENTIALS','Invalid credentials');
    const schools=await pool.query('SELECT id,school_code FROM schools WHERE (school_code=$1 OR display_code=lower($1)) AND is_active',[schoolCode]);
    const school=schools.rows[0];
    if (schools.rowCount!==1 || (school.school_code==='DEMO-OAK-001' && process.env.NODE_ENV==='production')) {
      verifyPassword(password,null);
      throw denied();
    }
    return schoolTransaction(school.id,school.id,async client=>{
      await lockManagement(client,{actor:{schoolId:school.id}});
      const query=parent ? `
        SELECT u.id,c.password_hash FROM students s
        JOIN student_credentials c ON c.student_id=s.id
        JOIN parent_student_links l ON l.student_id=s.id AND l.parent_user_id=c.parent_user_id
        JOIN users u ON u.id=c.parent_user_id
        WHERE s.admission_number=$1 AND s.is_active AND s.full_name IS NOT NULL AND s.class_name IS NOT NULL
          AND l.is_active AND l.verification_status='verified' AND u.is_active
          AND NOT EXISTS (SELECT 1 FROM parent_student_links x WHERE x.student_id=s.id AND x.is_active AND x.id<>l.id)`
        : staff ? `SELECT u.id,u.password_hash FROM school_memberships m JOIN users u ON u.id=m.user_id
          WHERE m.display_code=$1 AND m.role=$2 AND m.is_active AND u.is_active
            AND (m.role<>'fleet_manager' OR m.fleet_password_enabled)`
        : 'SELECT id,password_hash FROM users WHERE lower(email)=$1 AND is_active';
      const matches=await client.query(query,staff?[login,role]:[login]);
      const user=matches.rows[0];
      if (!verifyPassword(password,user?.password_hash) || matches.rowCount!==1) throw denied();
      const memberships=await client.query('SELECT role FROM school_memberships WHERE user_id=$1 AND is_active',[user.id]);
      const actual=memberships.rows[0]?.role;
      if (memberships.rowCount!==1 || (role ? actual!==role : !['school_admin','conductor'].includes(actual))) throw denied();
      await client.query("SELECT set_config('app.user_id',$1,true)",[user.id]);
      const token=randomBytes(32).toString('base64url');
      const session=await client.query("INSERT INTO auth_sessions(user_id,school_id,refresh_token_hash,device_id,expires_at) VALUES($1,$2,$3,$4,now()+interval '7 days') RETURNING expires_at",[user.id,school.id,hash(token),deviceId]);
      return {token,expires_at:session.rows[0].expires_at,user_id:user.id,school_id:school.id,role:actual};
    });
  });

  api.use(['/auth/parent','/auth/fleet','/auth/demo-parent'],(_request,_response,next)=>next(fail(404,'NOT_FOUND','Not found')));

  async function authenticate(digest) {
    const session = (await pool.query(`SELECT session.*,s.school_code FROM lookup_api_session($1) session
    JOIN users u ON u.id=session.session_user_id AND u.is_active
    JOIN schools s ON s.id=session.session_school_id AND s.is_active`, [digest])).rows[0];
    if (!session) throw fail(401,'UNAUTHORIZED','Invalid session');
    const membership = await schoolTransaction(session.session_school_id, session.session_user_id, async client =>
      (await client.query(`SELECT role,count(*) OVER()::int AS total FROM school_memberships WHERE user_id=$1 AND is_active
      ORDER BY CASE role WHEN 'school_admin' THEN 1 WHEN 'fleet_manager' THEN 2 WHEN 'conductor' THEN 3 ELSE 4 END`, [session.session_user_id])).rows[0]);
    const demo=session.school_code==='DEMO-OAK-001';
    const blockedDemo=demo && (process.env.NODE_ENV==='production');
    if (membership?.total!==1 || blockedDemo) throw fail(401,'UNAUTHORIZED','Invalid session');
    return { userId: session.session_user_id, schoolId: session.session_school_id, role: membership.role, sessionId: session.session_id };
  }

  api.use(async (request, _response, next) => {
    const token = request.headers.authorization?.match(/^Bearer (\S+)$/i)?.[1];
    if (!token) throw fail(401,'UNAUTHORIZED','Bearer token required');
    request.tokenDigest = hash(token);
    request.actor = await authenticate(request.tokenDigest);
    next();
  });

  route('post', '/auth/logout', request => scoped(request, async client => { await client.query('UPDATE auth_sessions SET revoked_at=now() WHERE id=$1', [request.actor.sessionId]); return { ok: true }; }));
  route('get', '/me', request => request.actor);
  return { passwordHash, authenticate };
}


