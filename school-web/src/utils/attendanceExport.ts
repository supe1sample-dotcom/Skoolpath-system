export type AttendanceExportRow = {
  id: string; Date: string; Bus: string; Class: string; Section: string;
  Status: string; Type: string; Name: string; 'Admission No.': string; Time: string;
};

export function schoolDate(value: string, timeZone: string) {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone, year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date(value));
  const get = (type: Intl.DateTimeFormatPartTypes) => parts.find(p => p.type === type)?.value;
  return `${get('year')}-${get('month')}-${get('day')}`;
}

export function attendanceExportRow(item: any, timeZone: string): AttendanceExportRow {
  const stamp = item.recorded_at || item.boarded_time || item.deboarded_time || item.absent_time;
  const statuses: Record<string, string> = {boarded:'Boarded', deboarded:'Deboarded', absent:'Absent', pending:'Pending'};
  return {
    id:item.id, Date:schoolDate(item.started_at, timeZone), Bus:item.school_bus_number || '',
    Class:item.class_name || '', Section:item.section || '', Name:item.full_name || '',
    'Admission No.':item.admission_number || '', Type:item.trip_type_snapshot === 'pickup' ? 'Pickup' : 'Drop',
    Status:statuses[item.status] || item.status,
    Time:stamp ? new Intl.DateTimeFormat('en-GB', {timeZone, timeStyle:'medium'}).format(new Date(stamp)) : '',
  };
}

export function attendanceWorkbookRows(rows: AttendanceExportRow[]) {
  return rows.map(r => ({
    Date:r.Date, 'Admission Number':r['Admission No.'], 'Student Name':r.Name, Class:r.Class,
    Section:r.Section, 'Bus Number':r.Bus, 'Trip Type':r.Type, 'Attendance Status':r.Status,
    'Recorded Time':r.Time,
  }));
}

export async function loadAttendanceExportRows(timeZone: string,
  fetchPage: (offset: number) => Promise<any[]>, isCurrent: () => boolean) {
  const rows = new Map<string, AttendanceExportRow>();
  for (let offset = 0; ; offset += 200) {
    if (!isCurrent()) throw Error('School session changed or export cancelled.');
    const page = await fetchPage(offset);
    if (!isCurrent()) throw Error('School session changed or export cancelled.');
    for (const item of page) rows.set(item.id, attendanceExportRow(item, timeZone));
    if (page.length < 200) break;
  }
  return [...rows.values()];
}
