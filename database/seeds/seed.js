import { Client } from 'pg';
import { createHash } from 'node:crypto';
import { ownerConnection } from '../../src/config/env.js';
import { config } from 'dotenv';
import { resolve } from 'node:path';

const target = process.argv[2];
const connection = ownerConnection(target);
let client = new Client(connection);
const id = (label) => {
  const hex = createHash('sha256').update(`school-bus-fictional-v1:${label}`).digest('hex');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-4${hex.slice(13, 16)}-a${hex.slice(17, 20)}-${hex.slice(20, 32)}`;
};

const schools = [
  ['DEMO-NORTH', 'Demo North School'],
  ['DEMO-SOUTH', 'Demo South School'],
];
const people = [
  ['North Admin', 'school_admin', 0], ['South Admin', 'school_admin', 1],
  ['North Fleet Manager', 'fleet_manager', 0], ['South Fleet Manager', 'fleet_manager', 1],
  ['North Conductor One', 'conductor', 0], ['North Conductor Two', 'conductor', 0],
  ['South Conductor One', 'conductor', 1], ['South Conductor Two', 'conductor', 1],
  ['North Parent One', 'parent', 0], ['North Parent Two', 'parent', 0],
  ['North Parent Three', 'parent', 0], ['South Parent One', 'parent', 1],
  ['South Parent Two', 'parent', 1], ['South Parent Three', 'parent', 1],
];

try {
  await client.connect();
  const found = await client.query('SELECT current_database() AS database, current_user AS role');
  if (found.rows[0].database !== connection.database || found.rows[0].role !== connection.user) {
    throw new Error('Connected to an unexpected database or role');
  }
  const required = ['schools', 'users', 'school_memberships', 'students', 'parent_student_links',
    'student_guardian_contacts', 'buses', 'bus_staff_assignments', 'routes', 'stops',
    'route_stops', 'trip_templates', 'student_trip_assignments'];
  for (const name of required) {
    const result = await client.query('SELECT to_regclass($1) AS table_name', [`public.${name}`]);
    if (!result.rows[0].table_name) throw new Error(`Run migrations first: ${name} is missing`);
  }
  await client.query('BEGIN');
  for (const [code, name] of schools) {
    await client.query(`INSERT INTO schools (id, school_code, school_name) VALUES ($1, $2, $3)
      ON CONFLICT (school_code) DO NOTHING`, [id(code), code, name]);
  }
  for (let index = 0; index < people.length; index++) {
    const [name, role, schoolIndex] = people[index];
    const email = `demo.person${index + 1}@example.invalid`;
    await client.query(`INSERT INTO users (id, full_name, email) VALUES ($1, $2, $3)
      ON CONFLICT (email) DO NOTHING`, [id(email), name, email]);
  }
  await client.query('COMMIT');
  await client.end();

  config({ path: resolve(import.meta.dirname, '../../.env'), override: true, quiet: true });
  if (process.env.DB_USER !== 'school_bus_app' || !process.env.DB_PASSWORD) {
    throw new Error('App credentials are required in .env for school-scoped seed records');
  }
  client = new Client({ host: connection.host, port: connection.port, database: connection.database,
    user: process.env.DB_USER, password: process.env.DB_PASSWORD, connectionTimeoutMillis: 5000 });
  await client.connect();
  await client.query('BEGIN');
  for (let index = 0; index < people.length; index++) {
    const [, role, schoolIndex] = people[index];
    const schoolCode = schools[schoolIndex][0];
    const email = `demo.person${index + 1}@example.invalid`;
    await client.query("SELECT set_config('app.school_id', $1, true)", [id(schoolCode)]);
    await client.query(`INSERT INTO school_memberships (school_id, user_id, role)
      VALUES ($1,$2,$3) ON CONFLICT (school_id, user_id, role) DO NOTHING`,
    [id(schoolCode), id(email), role]);
  }
  for (let schoolIndex = 0; schoolIndex < schools.length; schoolIndex++) {
    const code = schools[schoolIndex][0];
    const schoolId = id(code);
    await client.query("SELECT set_config('app.school_id', $1, true)", [schoolId]);
    for (let busNumber = 1; busNumber <= 2; busNumber++) {
      const busId = id(`${code}:bus:${busNumber}`);
      await client.query(`INSERT INTO buses (id, school_id, school_bus_number, registration_number, capacity)
        VALUES ($1,$2,$3,$4,40) ON CONFLICT (id) DO NOTHING`,
      [busId, schoolId, `DEMO-${busNumber}`, `TEST-${schoolIndex + 1}-${busNumber}`]);
      const conductorEmail = `demo.person${5 + schoolIndex * 2 + busNumber - 1}@example.invalid`;
      await client.query(`INSERT INTO bus_staff_assignments (id, school_id, bus_id, user_id)
        VALUES ($1,$2,$3,$4) ON CONFLICT (id) DO NOTHING`,
      [id(`${code}:staff:${busNumber}`), schoolId, busId, id(conductorEmail)]);
      const routeId = id(`${code}:route:${busNumber}`);
      await client.query(`INSERT INTO routes (id, school_id, route_name) VALUES ($1,$2,$3)
        ON CONFLICT (id) DO NOTHING`, [routeId, schoolId, `Demo Route ${busNumber}`]);
      for (let sequence = 1; sequence <= 5; sequence++) {
        const stopId = id(`${code}:stop:${busNumber}:${sequence}`);
        const routeStopId = id(`${code}:route-stop:${busNumber}:${sequence}`);
        await client.query(`INSERT INTO stops (id, school_id, stop_name, latitude, longitude)
          VALUES ($1,$2,$3,$4,$5) ON CONFLICT (id) DO NOTHING`,
        [stopId, schoolId, `Demo Stop ${busNumber}-${sequence}`, 12.9 + schoolIndex * 0.1 + sequence * 0.001,
          77.5 + busNumber * 0.01 + sequence * 0.001]);
        await client.query(`INSERT INTO route_stops (id, school_id, route_id, stop_id, stop_sequence,
          average_travel_seconds_from_previous_stop) VALUES ($1,$2,$3,$4,$5,$6)
          ON CONFLICT (id) DO NOTHING`, [routeStopId, schoolId, routeId, stopId, sequence, sequence === 1 ? 0 : 300]);
      }
      for (const tripType of ['pickup', 'drop']) {
        const templateId = id(`${code}:template:${busNumber}:${tripType}`);
        await client.query(`INSERT INTO trip_templates
          (id, school_id, bus_id, route_id, trip_name, trip_type)
          VALUES ($1,$2,$3,$4,$5,$6) ON CONFLICT (id) DO NOTHING`,
        [templateId, schoolId, busId, routeId, `Demo ${tripType} ${busNumber}`, tripType]);
      }
    }
    for (let number = 1; number <= 10; number++) {
      const studentId = id(`${code}:student:${number}`);
      await client.query(`INSERT INTO students
        (id, school_id, admission_number, full_name, class_name, section)
        VALUES ($1,$2,$3,$4,$5,$6) ON CONFLICT (id) DO NOTHING`,
      [studentId, schoolId, `DEMO-${String(number).padStart(3, '0')}`,
        `Demo Student ${schoolIndex + 1}-${number}`, '5', 'A']);
      const parentIndex = (schoolIndex === 0 ? 8 : 11) + Math.floor((number - 1) / 4);
      const parentEmail = `demo.person${parentIndex + 1}@example.invalid`;
      const parentId = id(parentEmail);
      await client.query(`INSERT INTO parent_student_links
        (id, school_id, parent_user_id, student_id, relationship, verification_status, verified_at)
        VALUES ($1,$2,$3,$4,'guardian','verified',now()) ON CONFLICT (id) DO NOTHING`,
      [id(`${code}:link:${number}`), schoolId, parentId, studentId]);
      await client.query(`INSERT INTO student_guardian_contacts
        (id, school_id, student_id, guardian_name, phone_number, relationship)
        VALUES ($1,$2,$3,$4,$5,'guardian') ON CONFLICT (id) DO NOTHING`,
      [id(`${code}:contact:${number}`), schoolId, studentId, people[parentIndex][0],
        `+155500${schoolIndex + 1}${String(number).padStart(4, '0')}`]);
      const busNumber = number <= 5 ? 1 : 2;
      const routeId = id(`${code}:route:${busNumber}`);
      const routeStopId = id(`${code}:route-stop:${busNumber}:${(number - 1) % 5 + 1}`);
      for (const tripType of ['pickup', 'drop']) {
        await client.query(`INSERT INTO student_trip_assignments
          (id, school_id, student_id, trip_template_id, route_id, assigned_route_stop_id)
          VALUES ($1,$2,$3,$4,$5,$6) ON CONFLICT (id) DO NOTHING`,
        [id(`${code}:assignment:${number}:${tripType}`), schoolId, studentId,
          id(`${code}:template:${busNumber}:${tripType}`), routeId, routeStopId]);
      }
    }
  }
  if (target==='test') {
    process.env.DB_NAME=connection.database;
    const {prepareDemoTrips}=await import('../../tests/recorded-fixtures.js');
    for (const [code] of schools) await prepareDemoTrips(client,id(code),
      [1,2].flatMap(bus=>['pickup','drop'].map(type=>id(`${code}:template:${bus}:${type}`))));
  }
  await client.query('COMMIT');
  console.log(`Seeded fictional schools, users, 20 students, buses, routes, stops and assignments in ${connection.database}`);
} catch (error) {
  try { await client.query('ROLLBACK'); } catch { /* no open transaction */ }
  console.error(error.message);
  process.exitCode = 1;
} finally {
  await client.end();
}
