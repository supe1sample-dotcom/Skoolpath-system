import { uuid, fail, required, id, must, page } from './shared/validation.js';
import { scoped, staff, admin, currentTripLocation, liveTripScope, activeAssignment, tripScope, tripActor, tripForWrite, linkedChild } from './shared/authorization.js';
import { totals, summary, lockEvent, checkCapture } from './shared/trip-events.js';
import { apiError, publicError } from './shared/errors.js';
import { registerAuthentication } from './modules/authentication/authentication.routes.js';
import { registerNotifications } from './modules/notifications/notifications.routes.js';
import { registerEta } from './modules/eta/eta.routes.js';
import { registerBuses } from './modules/buses/buses.routes.js';
import { registerStudents } from './modules/students/students.routes.js';
import { registerParents } from './modules/parents/parents.routes.js';
import { registerSnapshot } from './modules/snapshot/snapshot.routes.js';
import { registerDemo } from './modules/demo/demo.routes.js';
import { registerStaff } from './modules/staff/staff.routes.js';
import { registerTripTemplates } from './modules/trip-templates/trip-templates.routes.js';
import { registerRealtime } from './modules/realtime/realtime.routes.js';
import { registerOfflineSync } from './modules/offline-sync/offline-sync.routes.js';
import { registerGps } from './modules/gps/gps.routes.js';
import { registerAttendance } from './modules/attendance/attendance.routes.js';
import { registerRecordings } from './modules/trips/recordings.js';
import { registerTrips } from './modules/trips/trips.routes.js';
import { readPolicy, effective } from './features.js';
import { timestamp, registerManagement, enforceFeatures, lockManagement } from './management.js';
import { Router } from 'express';
import { randomBytes, scryptSync, timingSafeEqual, createHash } from 'node:crypto';
import { pool, schoolTransaction } from './config/database.js';

export const api = Router();
const hash = value => createHash('sha256').update(value).digest('hex');
const route = (method, path, handler) => api[method](path, async (request, response, next) => { try { const result = await handler(request, response); if (!response.headersSent) response.json(result); } catch (error) { next(error); } });

const { passwordHash, authenticate } = registerAuthentication({ lockManagement, randomBytes, scryptSync, timingSafeEqual, pool, schoolTransaction, api, hash, fail, required, id, route, scoped });

registerSnapshot({ route, scoped, activeAssignment });

registerParents({ lockManagement, id, must, route, scoped, linkedChild });

registerDemo({ pool, fail, must, route, admin });

const management = registerManagement({route,scoped,admin,must,fail,passwordHash});

registerStaff({ lockManagement, fail, required, route, scoped, admin, passwordHash, management });

registerRecordings({route,scoped});
registerTripTemplates({ route, scoped, staff, activeAssignment });

registerStudents({ id, must, route, scoped, linkedChild });

registerTrips({ timestamp, enforceFeatures, lockManagement, uuid, fail, id, must, route, scoped, staff, activeAssignment, tripScope, tripActor, tripForWrite, page, summary });

const { applyAttendance } = registerAttendance({ readPolicy, effective, timestamp, enforceFeatures, fail, required, id, must, route, scoped, staff, tripScope, tripActor, tripForWrite, page, lockEvent, checkCapture });

const { applyLocation } = registerGps({ timestamp, enforceFeatures, fail, id, must, route, scoped, staff, currentTripLocation, tripForWrite, lockEvent, checkCapture });

registerOfflineSync({ timestamp, uuid, fail, id, route, scoped, staff, applyAttendance, applyLocation, publicError });

registerBuses({ route, scoped, staff, liveTripScope, activeAssignment, tripActor });
registerEta({ id, route, scoped, staff, tripScope, tripActor });
registerNotifications({ fail, id, route, scoped });

registerRealtime({ api, scoped, activeAssignment, tripScope, tripActor, authenticate, totals });

export { apiError, publicError, passwordHash };
