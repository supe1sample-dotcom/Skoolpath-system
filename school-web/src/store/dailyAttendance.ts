import type { AttendanceRecord } from '../types/transit';

type Leg = 'pickup' | 'drop';
type Entry = {
  id: string; student_id: string; trip_session_id: string; status: string;
  boarded_time?: string; deboarded_time?: string; absent_time?: string;
};
type Session = {
  id: string; started_at: string; trip_type_snapshot: Leg; bus_id: string; status: string;
};
type Pair = { entry: Entry; trip: Session };
type Day = { studentId: string; date: string; pickup?: Pair; drop?: Pair; active: number };

// Preserve original trip records in the API snapshot. Group only the display.
export function dailyAttendance(entries: Entry[], sessions: Session[], timeZone: string) {
  const byId = new Map(sessions.map(t => [t.id, t]));
  const days = new Map<string, Day>();
  const calendar = new Intl.DateTimeFormat('en-CA', { timeZone });
  const clock = new Intl.DateTimeFormat('en-US', { timeZone, hour: 'numeric', minute: '2-digit', hour12: true });
  function time(a?: Entry) {
    const value = a?.boarded_time || a?.deboarded_time || a?.absent_time;
    return value ? clock.format(new Date(value)) : '';
  }
  for (const entry of entries) {
    const trip = byId.get(entry.trip_session_id);
    if (!trip || !['ongoing', 'completed'].includes(trip.status)) continue;
    const date = calendar.format(new Date(trip.started_at));
    const key = entry.student_id + ':' + date;
    const day: Day = days.get(key) ?? { studentId: entry.student_id, date, active: 0 };
    const leg = trip.trip_type_snapshot;
    const previous = day[leg];
    if (trip.status === 'ongoing') day.active++;
    if (!previous || (trip.status === 'ongoing' && previous.trip.status !== 'ongoing') ||
        (trip.status === previous.trip.status && trip.started_at > previous.trip.started_at)) {
      day[leg] = { entry, trip };
    }
    days.set(key, day);
  }
  return Array.from(days.values(), day => {
    const p = day.pickup?.entry;
    const d = day.drop?.entry;
    const pickup = p?.status;
    const drop = pickup === 'absent' ? undefined : d?.status;
    const active = [day.pickup, day.drop].find(pair => pair?.trip.status === 'ongoing');
    const editableLeg = day.active === 1 && active?.entry.status === 'pending'
      ? active.trip.trip_type_snapshot : undefined;
    const latest = drop ?? pickup;
    const status: AttendanceRecord['status'] = latest === 'absent' ? 'Absent'
      : latest === 'pending' ? 'Yet to Board' : 'Present (Boarded)';
    const pickupTime = time(p);
    const dropTime = drop ? time(d) : '';
    return { id: (p ?? d)!.id, studentId: day.studentId, date: day.date,
      pickup, drop, editableLeg, status, pickupTime, dropTime, time: dropTime || pickupTime,
      busId: day.pickup?.trip.bus_id ?? day.drop!.trip.bus_id, dropBusId: day.drop?.trip.bus_id };
  });
}
