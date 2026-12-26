import {studentStopChoices} from '../store/studentStops';
import { mobileHint, mobileNumber, passwordHint, validPassword } from './accountValidation';
export const importModules = {
  students: {
    label: 'Students', permission: 'studentManagement',
    columns: ['Admission Number', 'Student Name', 'Class', 'Section', 'Assigned Trips', 'Assigned Stops', 'Parent', 'Phone', 'Password'],
    instructions: 'Enter comma-separated trip IDs and corresponding stop names in the same order. For names containing commas, use a JSON array of names. Leave both blank for no assignment. Blank student passwords are generated from the first four name letters and admission number.',
  },
  buses: {
    label: 'Buses', permission: 'busManagement',
    columns: ['Bus Number', 'Registration Number', 'Capacity'],
    instructions: 'Use unique bus and registration numbers and a positive whole number for capacity.',
  },
  conductors: {
    label: 'Conductors', permission: 'conductorManagement',
    columns: ['Full Name', 'Phone', 'Assigned Trips', 'Password'],
    instructions: 'Enter name, initial password (4-12 characters) and optional comma-separated unassigned trip IDs.',
  },
  fleetManagers: {
    label: 'Fleet Managers', permission: 'conductorManagement',
    columns: ['Full Name', 'Phone', 'Password'],
    instructions: 'Enter a name and a confirmed mobile number. Use the FM ID and supplied password to sign in. The school assigns FM IDs automatically.',
  },
  trips: {
    label: 'Trip Records', permission: 'tripManagement',
    columns: ['Trip Name', 'Bus Number', 'Conductor ID or Name', 'Type', 'Time'],
    instructions: 'Enter Pickup or Drop and an active conductor. Time is optional (24-hour HH:mm). Blank names use the bus and type. Import templates only, excluding journey history.',
  },
} as const;

export type ImportEntity = keyof typeof importModules;
type Cells = Record<string, string>;
type Bus = {id: string; school_bus_number: string; registration_number: string; is_active: boolean};
type Staff = {id: string; role: string; display_code?: string; full_name: string; phone_number?: string; is_active: boolean};
type Assignment = {bus_id: string; user_id: string; assigned_until?: string; assigned_from?: string; is_active: boolean};
type Template = {id:string;display_code:string;route_recorded:boolean;bus_id: string; route_id: string; trip_type: string; trip_name:string; scheduled_departure_time?:string; operating_days?:number[]; conductor_user_id?: string; is_active: boolean};
export type ImportSource = {
  students: {admission_number?: string}[];
  buses: Bus[];
  users: Staff[];
  routes: {id: string; route_name: string; is_active: boolean}[];
  bus_staff_assignments: Assignment[];
  trip_templates: Template[];
  trip_sessions: {bus_id: string; status: string}[];
};
export type PreviewRow = {
  number: number;
  cells: Cells;
  problem?: string;
  incomplete?: boolean;
  payload?: Record<string, unknown>;
};

const aliases: Record<string, string[]> = {
  'Admission Number': ['adm', 'Admission No', 'Admission ID'],
  'Student Name': ['Name', 'Full Name'],
  Class: ['Grade', 'Class Name'],
  Parent: ['Parent Name', 'Guardian', 'Guardian Name'],
  Phone: ['Phone Number', 'Mobile', 'Mobile Number', 'Parent Phone', 'Parent Mobile'],
  'Bus Number': ['Bus', 'Bus No', 'Number', 'School Bus Number'],
  'Registration Number': ['Registration', 'Registration No', 'Reg'],
  'Full Name': ['Name', 'Conductor Name', 'Fleet Manager Name'],
  Password: ['Initial Password'],
  'Conductor ID or Name': ['Conductor', 'Conductor ID', 'Conductor Name', 'Conductor ID/Name'],
  Type: ['Trip Type'],
};
const fold = (value?: string) => value?.trim().toLowerCase() || '';
const header = (value: string) => fold(value).replace(/[^a-z0-9]/g, '');
const busKey = (value: string) => fold(value).replace(/^bus[\s-]*(?=\d)/, '').replace(/^0+(?=\d+$)/, '');

export function mapSpreadsheet(entity: ImportEntity, rows: Cells[]) {
  if (!rows.length) throw Error('The spreadsheet contains no records.');
  const headers = Object.keys(rows[0]);
  const mapping = importModules[entity].columns.map(column => {
    const labels = [column, ...(aliases[column] || [])].map(header);
    const matching = headers.filter(key => labels.includes(header(key)));
    if (matching.length > 1) throw Error('Multiple columns match ' + column + '. Keep just one.');
    return [column, matching[0]] as const;
  });
  if (!mapping.some(([, key]) => key)) throw Error('No matching columns. Download the template and check your headers.');
  const mapped = rows.map((row, index) => ({
    number: index + 2,
    cells: Object.fromEntries(mapping.map(([column, key]) => [column, key ? (column === 'Password' ? row[key] : row[key]?.trim()) || '' : ''])),
  })).filter(row => Object.values(row.cells).some(Boolean));
  if (!mapped.length) throw Error('No records found in the template columns.');
  return mapped;
}

function group<T>(items: T[], key: (item: T) => string) {
  const grouped = new Map<string, T[]>();
  for (const item of items) {
    const value = key(item);
    const bucket = grouped.get(value);
    if (bucket) bucket.push(item);
    else grouped.set(value, [item]);
  }
  return grouped;
}

export function previewImport(entity: ImportEntity, rows: Pick<PreviewRow, 'cells' | 'number'>[],
  source: ImportSource): PreviewRow[] {
  const activeBuses = source.buses.filter(bus => bus.is_active);
  const exactBus = group(activeBuses, b => fold(b.school_bus_number));
  const matchingBus = group(activeBuses, b => busKey(b.school_bus_number));
  const admissions = new Set(source.students.map(s => fold(s.admission_number)));
  const busNumbers = new Set(source.buses.map(b => fold(b.school_bus_number)));
  const registrations = new Set(source.buses.map(b => fold(b.registration_number)));
  const conductorNames = new Set(source.users.filter(u => u.role === 'conductor').map(u => fold(u.full_name)));
  const staffPhones = new Set(source.users.map(u => mobileNumber(u.phone_number || '')));
  const conductors = source.users.filter(u => u.role === 'conductor' && u.is_active);
  const byId = group(conductors, u => fold(u.display_code));
  const byName = group(conductors, u => fold(u.full_name));
  const templates = source.trip_templates.filter(t=>t.is_active);
  const byCode=group(templates,t=>fold(t.display_code));
  const reserved=new Set<string>();
  const tripKey=(t:Pick<Template,'bus_id'|'trip_type'|'conductor_user_id'|'trip_name'>)=>
    [t.bus_id,t.trip_type,t.conductor_user_id,fold(t.trip_name)].join('/');
  const trips = new Set(templates.filter(t=>!t.scheduled_departure_time).map(tripKey));
  const departures=new Set<string>();
  const departureKeys=(bus:string,conductor:string|undefined,time:string)=>
    ['bus/'+bus+'/'+time,'staff/'+conductor+'/'+time];
  for(const t of templates){
    if(t.scheduled_departure_time && (!t.operating_days || t.operating_days.some(day=>day>=1 && day<=5))){
      const time=t.scheduled_departure_time.replace(/^(\d\d:\d\d):00$/,'$1');
      departureKeys(t.bus_id,t.conductor_user_id,time).forEach(k=>departures.add(k));
    }
  }

  return rows.map(({cells, number}) => {
    const row: PreviewRow = { number, cells };
    const invalid = (problem: string) => ({...row, problem});
    const phone = mobileNumber(cells.Phone || '');
    const busLabel=cells['Bus Number'];
    const userName = cells['Full Name'];
    if (Object.entries(cells).some(([key,value]) => value.length > (key === 'Password' ? 1024 : 255))) return invalid('Value too long');
    if (cells.Phone && !phone) return invalid(mobileHint);
    if (entity === 'buses') {
      const registration = cells['Registration Number'];
      const capacity = Number(cells.Capacity);
      if (!busLabel || !registration) return invalid('Enter bus and registration numbers');
      if (!Number.isInteger(capacity) || capacity < 1 || capacity > 2147483647) return invalid('Check capacity');
      if (busNumbers.has(fold(busLabel)) || registrations.has(fold(registration))) return invalid('Duplicate bus or registration');
      busNumbers.add(fold(busLabel));
      registrations.add(fold(registration));
      row.payload = {school_bus_number: busLabel, registration_number: registration, capacity};
      return row;
    }

    let bus: Bus | undefined;
    if (busLabel && fold(busLabel) !== 'unassigned') {
      const matches = exactBus.get(fold(busLabel)) ?? matchingBus.get(busKey(busLabel));
      if (!matches?.length) return invalid('Unknown or inactive bus');
      if(matches.length>1)return invalid('Ambiguous bus number');
      bus = matches[0];
    }

    const codes=cells['Assigned Trips'] ? cells['Assigned Trips'].split(',').map(fold) : [];
    const selected:Template[]=[];
    for(const code of codes){
      const matches=byCode.get(code);
      if(!code||matches?.length!==1) return invalid('Unknown or ambiguous trip ID');
      if(selected.includes(matches[0]))return invalid('Duplicate trip ID');
      selected.push(matches[0]);
    }
    const trip_assignments=[];
    if(entity==='students'){
      const names=cells['Assigned Stops'];
      let values:string[];
      try{values=names?.startsWith('[')?JSON.parse(names):names?names.split(',').map(n=>n.trim()):[]}
      catch{return invalid('Invalid stop list')}
      if(!Array.isArray(values)||values.length!==selected.length)return invalid('Enter one stop per trip');
      for(const [index,trip] of selected.entries()){
        if(!trip.route_recorded)return invalid('Stops unavailable until recording is completed');
        const matches=studentStopChoices(source,trip.id).filter(o=>typeof values[index]==='string'&&fold(o.stop)===fold(values[index]));
        if(matches.length!==1)return invalid('Unknown or ambiguous stop for '+trip.display_code);
        trip_assignments.push({trip_template_id:trip.id,assigned_route_stop_id:matches[0].stopId});
      }
    }
    if (entity === 'students') {
      if (cells.Password && !validPassword(cells.Password)) return invalid('Enter the password as literal text. ' + passwordHint);
      const admission = cells['Admission Number'];
      if (cells.Password && !(admission && cells['Student Name'] && cells.Class && cells.Parent && phone))
        return invalid('Supply admission number, student name, class, parent and phone before setting a password.');
      if (!cells.Password && admission && cells['Student Name'] && cells.Class && cells.Parent && phone && cells['Student Name'].trim().length < 4) return invalid('Enter at least four letters in the student name to generate a password.');
      if (admission && admissions.has(fold(admission))) return invalid('Duplicate admission number');
      if (admission) admissions.add(fold(admission));
      row.incomplete = importModules.students.columns.some(column => column !== 'Password' && !column.startsWith('Assigned')&&!cells[column]);
      row.payload = {
        ...(cells.Password ? {password: cells.Password} : {}),
        admission_number: admission || null, full_name: cells['Student Name'] || null,
        class_name: cells.Class || null, section: cells.Section || null,
        trip_assignments,
        ...(cells.Parent || phone ? {guardian: {guardian_name: cells.Parent || null, phone_number: phone, relationship: 'Guardian'}} : {}),
      };
      return row;
    }

    if (entity === 'trips') {
      if (!bus) return invalid('Enter a bus number');
      const type = fold(cells.Type);
      if (type !== 'pickup' && type !== 'drop') return invalid('Choose Pickup or Drop');
      const identifier = fold(cells['Conductor ID or Name']);
      const matches = identifier ? (byId.get(identifier) ?? byName.get(identifier)) : undefined;
      if (!matches?.length) return invalid('Unknown or inactive conductor');
      if (matches.length !== 1) return invalid('Ambiguous name. Use the conductor ID.');
      const conductor = matches[0];
      const trip_name=cells['Trip Name'] || bus.school_bus_number + ' · ' + (type === 'pickup' ? 'Pickup' : 'Drop');
      const template = {bus_id: bus.id, trip_type: type, conductor_user_id: conductor.id, trip_name};
      const time=cells.Time;
      if(time){
        if(!/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(time))return invalid('Use 24-hour HH:mm for departure time');
        const keys=departureKeys(bus.id,conductor.id,time);
        if(keys.some(k=>departures.has(k)))return invalid('Bus or conductor already has a departure at this time');
        keys.forEach(k=>departures.add(k));
      }else{
        if (trips.has(tripKey(template))) return invalid('Duplicate trip template');
        trips.add(tripKey(template));
      }
      row.payload = time?{...template,scheduled_departure_time:time}:template;
      return row;
    }

    if (!userName) return invalid('Enter a full name');
    if (!validPassword(cells.Password || '')) return invalid('Enter the password as literal text. ' + passwordHint);
    if (entity === 'fleetManagers' && !phone) return invalid('Enter the registered mobile number');
    if (!phone && conductorNames.has(fold(userName))) return invalid('Duplicate conductor name. Supply a distinct phone number or review the existing account.');
    if (phone && staffPhones.has(phone)) return invalid('Duplicate phone number');
    if (entity === 'conductors') {
      if(selected.some(t=>t.conductor_user_id||reserved.has(t.id)))return invalid('Trip already has a conductor');
      selected.forEach(t=>reserved.add(t.id));
      conductorNames.add(fold(userName));
    }
    if (phone) staffPhones.add(phone);
    row.payload = {full_name: userName, password: cells.Password, phone_number: phone,
      ...(entity === 'conductors' ? {trip_template_ids:selected.map(t=>t.id)} : {}),
      role: entity === 'conductors' ? 'conductor' : 'fleet_manager'};
    return row;
  });
}
