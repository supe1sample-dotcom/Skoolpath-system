import { Client } from 'pg';
import { createHash, randomBytes, scryptSync } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';
import { ownerConnection } from '../../src/config/env.js';

export const SCHOOL_CODE = 'DEMO-OAK-001';
export const demoId = label => {
  const hex = createHash('sha256').update(`${SCHOOL_CODE}:v1:${label}`).digest('hex');
  return `${hex.slice(0,8)}-${hex.slice(8,12)}-4${hex.slice(13,16)}-a${hex.slice(17,20)}-${hex.slice(20,32)}`;
};
const pad = n => String(n).padStart(3, '0');
const given = ['Aarav','Ananya','Vihaan','Diya','Arjun','Ishita','Kabir','Myra','Rohan','Saanvi','Aditya','Kavya','Reyansh','Aadhya','Vivaan','Tara','Krishna','Nisha','Dev','Meera','Siddharth','Riya','Aryan','Pari','Pranav','Zoya','Laksh','Sneha','Harsh','Nandini','Karan','Pooja','Yash','Divya','Nikhil','Aditi','Dhruv','Avni','Ishan','Rhea'];
const surnames = ['Sharma','Patel','Reddy','Nair','Mehta','Rao','Iyer','Menon','Desai','Singh','Bhat','Joshi','Gupta','Pillai','Das','Shetty','Kapoor','Bose','Kulkarni','Verma','Shah','Saxena','Malhotra','Krishnan','Agarwal','Choudhary','Sengupta','Hegde','Bansal','Chatterjee'];
const areas = ['Gachibowli','Kondapur','Madhapur','Hafeezpet','Nallagandla','Tellapur','Manikonda','Nanakramguda','Kokapet','Narsingi','Gopanpally','Serilingampally','Chandanagar','Miyapur','Kukatpally','Bachupally','Pragathi Nagar','Jubilee Hills','Banjara Hills','Shaikpet','Raidurg','Khajaguda','Puppalaguda','Alkapur','Gandipet','Osman Nagar','Kollur','Financial District','Lingampally','Masjid Banda'];
const landmarks = ['Community Park','Lake View Apartments','Library Junction','Garden Residences','Community Hall','Market Road','Sports Centre','Oak Avenue'];
const name = n => `${given[n % given.length]} ${surnames[Math.floor(n / given.length) % surnames.length]}`;
export function buildMasterData() {
  const users = [
    { key:'admin:1', role:'school_admin', name:'Anita Raman', email:'admin@oakridge.example.invalid' },
    ...Array.from({length:2}, (_,i) => ({key:`fleet:${i+1}`, role:'fleet_manager', name:['Vikram Menon','Priya Reddy'][i], email:`fleet${i+1}@oakridge.example.invalid`})),
    ...Array.from({length:40}, (_,i) => ({key:`conductor:${i+1}`, role:'conductor', name:name(i+81), email:`conductor${pad(i+1)}@oakridge.example.invalid`, assignment:i<30?`OAK-${pad(i+1)}`:'Backup'})),
    ...Array.from({length:900}, (_,i) => ({key:`parent:${i+1}`, role:'parent', name:name(i+240), email:`parent${pad(i+1)}@oakridge.example.invalid`}))
  ];
  const buses = Array.from({length:30}, (_,i) => ({number:i+1, capacity:i<15?40:50, area:areas[i]}));
  // Thirty households per bus: ten sibling pairs and twenty single-child households.
  const students = buses.flatMap(bus => Array.from({length:40}, (_,i) => {
    const family = i<20 ? Math.floor(i/2) : i-10;
    const parent = (bus.number-1)*30+family+1;
    return {number:(bus.number-1)*40+i+1, bus:bus.number, parent, stop:family%8+1,
      name:`${given[(i+bus.number)%given.length]} ${surnames[(parent-1)%surnames.length]}`,
      className:String(i%12+1), section:['A','B','C'][family%3]};
  }));
  return {users,buses,students};
}

export async function seedOakridge(client, credentials) {
  const schoolId = demoId('school');
  const {users,buses,students} = buildMasterData();
  await client.query('BEGIN');
  try {
    await client.query('SELECT pg_advisory_xact_lock(hashtextextended($1,0))', [schoolId]);
    await client.query(`INSERT INTO schools(id,school_code,school_name,address,latitude,longitude)
      VALUES($1,$2,'Oakridge International School','Fictional demo campus, Gachibowli, Hyderabad',17.421000,78.340000)
      ON CONFLICT(id) DO NOTHING`, [schoolId,SCHOOL_CODE]);
    // Owner policies permit only this demo; application tenant policies are unchanged.
    await client.query("SELECT set_config('app.school_id',$1,true)", [schoolId]);
    const insert = async (table, key, fields) => {
      const data = {id:demoId(key),school_id:schoolId,...fields};
      const keys = Object.keys(data);
      await client.query(`INSERT INTO ${table}(${keys.join(',')}) VALUES(${keys.map((_,i)=>`$${i+1}`).join(',')}) ON CONFLICT(id) DO NOTHING`, Object.values(data));
    };
    for (const user of users) {
      const credential = credentials.find(c=>c.key===user.key);
      const salt = randomBytes(16).toString('hex');
      const password = user.role==='parent'?null:`scrypt:${salt}:${scryptSync(credential.password,salt,64).toString('hex')}`;
      await client.query('INSERT INTO users(id,full_name,email,password_hash) VALUES($1,$2,$3,$4) ON CONFLICT(id) DO NOTHING', [demoId(user.key),user.name,user.email,password]);
      await insert('school_memberships',`membership:${user.key}`,{user_id:demoId(user.key),role:user.role});
    }
    for (const bus of buses) {
      const busId = demoId(`bus:${bus.number}`), routeId=demoId(`route:${bus.number}`);
      await insert('buses',`bus:${bus.number}`,{school_bus_number:`OAK-${pad(bus.number)}`,registration_number:`DEMO-TS-${pad(bus.number)}`,capacity:bus.capacity});
      await insert('bus_staff_assignments',`staff:${bus.number}`,{bus_id:busId,user_id:demoId(`conductor:${bus.number}`)});
      await insert('routes',`route:${bus.number}`,{route_name:`${bus.area} – Oakridge ${pad(bus.number)}`,description:'Fictional planning coordinates and estimated inter-stop times; not observed GPS or surveyed road routes.'});
      const angle = bus.number*2*Math.PI/30;
      for(let stop=1;stop<=8;stop++) {
        const distance = (9-stop)*(0.006+bus.number%4*0.001);
        await insert('stops',`stop:${bus.number}:${stop}`,{stop_name:`${bus.area} ${landmarks[stop-1]}`,address:`Fictional stop ${stop}, ${bus.area}, Hyderabad`,latitude: +(17.421+Math.cos(angle)*distance).toFixed(6),longitude:+(78.340+Math.sin(angle)*distance).toFixed(6)});
        await insert('route_stops',`route-stop:${bus.number}:${stop}`,{route_id:routeId,stop_id:demoId(`stop:${bus.number}:${stop}`),stop_sequence:stop,average_travel_seconds_from_previous_stop:stop===1?0:150+(bus.number+stop)%6*30});
      }
      for(const type of ['pickup','drop']) await insert('trip_templates',`template:${bus.number}:${type}`,{bus_id:busId,route_id:routeId,trip_name:`${bus.area} ${type==='pickup'?'Morning Pickup':'Afternoon Drop'}`,trip_type:type,scheduled_departure_time:type==='pickup'?'07:00:00':'15:30:00'});
    }
    for(const student of students) {
      const studentId=demoId(`student:${student.number}`);
      await insert('students',`student:${student.number}`,{admission_number:`OAK-${String(student.number).padStart(4,'0')}`,full_name:student.name,class_name:student.className,section:student.section});
      await insert('parent_student_links',`parent-link:${student.number}`,{parent_user_id:demoId(`parent:${student.parent}`),student_id:studentId,relationship:'guardian',verification_status:'verified',verified_at:new Date().toISOString()});
      for(const type of ['pickup','drop']) await insert('student_trip_assignments',`assignment:${student.number}:${type}`,{student_id:studentId,trip_template_id:demoId(`template:${student.bus}:${type}`),route_id:demoId(`route:${student.bus}`),assigned_route_stop_id:demoId(`route-stop:${student.bus}:${student.stop}`)});
    }
    await client.query('COMMIT');
    return {schoolId,users:users.length,students:students.length,buses:buses.length};
  } catch(error) { await client.query('ROLLBACK'); throw error; }
}

if (process.argv[1] && resolve(process.argv[1])===resolve(import.meta.filename)) {
  const target = process.argv[2];
  const connection=ownerConnection(target);
  const directory=resolve(import.meta.dirname,'../../private');
  const file=resolve(directory,`oakridge-${target}-credentials.json`);
  const {users,students}=buildMasterData();
  mkdirSync(directory,{recursive:true});
  let credentials;
  if(existsSync(file)) credentials=JSON.parse(readFileSync(file,'utf8'));
  else {
    credentials=users.map(user=>({...user,user_id:demoId(user.key),school_code:SCHOOL_CODE,
      ...(user.role==='parent'?{phone:'0000000000',otp:'0000',authentication:'Explicitly enabled demo-only OTP; not SMS',admission_numbers:students.filter(s=>`parent:${s.parent}`===user.key).map(s=>`OAK-${String(s.number).padStart(4,'0')}`)}:{password:randomBytes(18).toString('base64url')})}));
    // Save before committing: a failed seed can safely reuse these exact credentials.
    writeFileSync(file,JSON.stringify(credentials,null,2),{flag:'wx',mode:0o600});
  }
  if(credentials.length!==943 || users.some(u=>!credentials.some(c=>c.key===u.key && (u.role==='parent'||typeof c.password==='string'&&c.password.length>=12)))) throw new Error('Credential file is incomplete; refusing seed');
  const client=new Client(connection);
  try {
    await client.connect();
    // Never produce a new credential list for existing accounts whose passwords it cannot match.
    const existing=(await client.query('SELECT password_hash FROM users WHERE id=$1',[demoId('admin:1')])).rows[0];
    if(existing) {
      const [,salt,digest]=existing.password_hash.split(':');
      if(scryptSync(credentials.find(c=>c.key==='admin:1').password,salt,64).toString('hex')!==digest) throw new Error('Credential file does not match existing demo; restore the original private credential file');
    }
    console.log(await seedOakridge(client,credentials));
    console.log(`Credentials: ${file}`);
  } catch(error) { console.error(error.message); process.exitCode=1; }
  finally { await client.end(); }
}
