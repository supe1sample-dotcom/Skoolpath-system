export function registerDemo({ pool, fail, must, route, admin }) {
  route('post', '/demo/reset', async request => {
    admin(request);
    if(request.body?.confirmation!=='DEMO-OAK-001') throw fail(400,'INVALID_INPUT','confirmation must be DEMO-OAK-001');
    const school=(await pool.query('SELECT school_code FROM schools WHERE id=$1',[request.actor.schoolId])).rows[0];
    must(school?.school_code==='DEMO-OAK-001');
    await pool.query('SELECT reset_oakridge_demo($1,$2)',[request.tokenDigest,request.body.confirmation]);
    return {ok:true,school_code:'DEMO-OAK-001',reauthentication_required:true};
  });
}
