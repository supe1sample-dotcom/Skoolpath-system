import { AttendanceExport } from './AttendanceExport';
import { api } from '../store/backend';
import React, { useEffect, useMemo, useState } from 'react';
import { Download, Loader2, RotateCcw } from 'lucide-react';
import { CURRENT_TRANSIT_DATE, useTransit } from '../store/TransitContext';
import { exportRowsToExcel } from '../utils/excel';
import { Modal } from './Modal';
import { MultiSelect } from './MultiSelect';

export type ExportEntity = 'students' | 'buses' | 'conductors' | 'attendance' | 'trips' | 'fleetManagers';

export interface ExportInitialFilters {
  buses?: string[];
  classes?: string[];
  sections?: string[];
  stops?: string[];
  statuses?: string[];
  dates?: string[];
  types?: string[];
  routes?: string[];
  conductors?: string[];
}

interface ExportModalProps {
  open: boolean;
  entity: ExportEntity | null;
  onClose: () => void;
  initialFilters?: ExportInitialFilters;
}

const ENTITY_TITLES: Record<ExportEntity, { title: string; subtitle: string }> = {
  students: {
    title: 'Export Students to Excel',
    subtitle: 'Select any combination of filters below before generating the spreadsheet.',
  },
  buses: {
    title: 'Export Buses to Excel',
    subtitle: 'Filter vehicles by status or capacity before downloading.',
  },
  conductors: {
    title: 'Export Conductors to Excel',
    subtitle: 'Filter conductors by assigned trip or account status.',
  },
  fleetManagers: {title:'Export Fleet Managers',subtitle:'Filter by account status.'},
  attendance: {
    title: 'Export Attendance to Excel',
    subtitle: 'Filter daily boarding logs by date, bus, class, section, status, or sync state.',
  },
  trips: {
    title: 'Export Trip Records to Excel',
    subtitle: 'Filter trips by status, type, bus, conductor, or date before exporting.',
  },
};

export const ExportModal: React.FC<ExportModalProps> = ({
  open,
  entity,
  onClose,
  initialFilters,
}) => {
  const { students, buses, conductors, fleetManagers, trips:templates, routes, addToast,raw } = useTransit();
  const trips=useMemo(()=>[...templates,...raw.trip_sessions.map((t:any)=>({
    id:t.id,displayCode:t.display_code,name:t.trip_name_snapshot,type:t.trip_type_snapshot==='pickup'?'Pickup':'Drop',
    route:t.resource_snapshot?.route_name??'',bus:t.resource_snapshot?.school_bus_number??'',
    conductor:t.resource_snapshot?.conductor_name??'',status:t.status==='completed'?'Completed':'Ongoing',
    scheduledTime:t.started_at,date:new Date(t.started_at).toLocaleDateString('en-CA',{timeZone:raw.school.timezone})
  }))],[templates,raw]);


  const [busFilters, setBusFilters] = useState<string[]>([]);
  const [classFilters, setClassFilters] = useState<string[]>([]);
  const [sectionFilters, setSectionFilters] = useState<string[]>([]);
  const [stopFilters, setStopFilters] = useState<string[]>([]);
  const [statusFilters, setStatusFilters] = useState<string[]>([]);
  const [dateFilters, setDateFilters] = useState<string[]>([]);
  const [typeFilters, setTypeFilters] = useState<string[]>([]);
  const [routeFilters, setRouteFilters] = useState<string[]>([]);
  const [conductorFilters, setConductorFilters] = useState<string[]>([]);
  const [minCapacity, setMinCapacity] = useState('');
  const [isExporting, setIsExporting] = useState(false);

  useEffect(() => {
    if (!open || !entity) return;
    setBusFilters(initialFilters?.buses ?? []);
    setClassFilters(initialFilters?.classes ?? []);
    setSectionFilters(initialFilters?.sections ?? []);
    setStopFilters(initialFilters?.stops ?? []);
    setStatusFilters(initialFilters?.statuses ?? []);
    setDateFilters(initialFilters?.dates ?? []);
    setTypeFilters(initialFilters?.types ?? []);
    setRouteFilters(initialFilters?.routes ?? []);
    setConductorFilters(initialFilters?.conductors ?? []);
    setMinCapacity('');
  }, [open, entity]);

  const resetAll = () => {
    setBusFilters([]);
    setClassFilters([]);
    setSectionFilters([]);
    setStopFilters([]);
    setStatusFilters([]);
    setDateFilters([]);
    setTypeFilters([]);
    setRouteFilters([]);
    setConductorFilters([]);
    setMinCapacity('');
  };

  // Option lists derived from live state
  const studentBusOptions = useMemo(
    () => Array.from(new Set([...buses.map((b) => b.number), 'Unassigned'])),
    [buses]
  );
  const classOptions = useMemo(
    () =>
      Array.from(
        new Set(students.map(s=>s.grade).filter(Boolean))
      ),
    [students]
  );
  const sectionOptions = useMemo(
    () => Array.from(new Set(students.filter(s=>!classFilters.length || classFilters.includes(s.grade)).map(s=>s.section).filter(Boolean))).sort(),
    [students,classFilters]
  );
  const stopOptions = useMemo(
    () => [...new Set(students.flatMap(s=>s.stopNames||[]))].sort(),
    [students]
  );
  const tripDateOptions = useMemo(
    () => Array.from(new Set([CURRENT_TRANSIT_DATE, ...trips.map((t) => t.date)])).sort(),
    [trips]
  );
  const conductorNameOptions = useMemo(
    () => Array.from(new Set([...conductors.map((c) => c.name), ...trips.map((t) => t.conductor)])),
    [conductors, trips]
  );

  // Filtered datasets per entity
  const filteredStudents = useMemo(() => {
    return students.filter((s) => {
      const matchBus = !busFilters.length || (s.buses?.length?s.buses:['Unassigned']).some(b=>busFilters.includes(b));
      const matchClass = classFilters.length === 0 || classFilters.includes(s.grade);
      const matchSec =
        sectionFilters.length === 0 ||
        sectionFilters.some((sec) => sec.toUpperCase() === s.section.toUpperCase());
      const matchStop = !stopFilters.length || s.stopNames?.some(name=>stopFilters.includes(name));
      return matchBus && matchClass && matchSec && matchStop;
    });
  }, [students, busFilters, classFilters, sectionFilters, stopFilters]);

  const filteredBuses = useMemo(() => {
    const minCap = minCapacity ? Number(minCapacity) : 0;
    return buses.filter((b) => {
      const matchStatus = statusFilters.length === 0 || statusFilters.includes(b.status);
      const matchCap = !minCap || b.capacity >= minCap;
      return matchStatus && matchCap;
    });
  }, [buses, statusFilters, minCapacity]);

  const filteredConductors = useMemo(() => {
    return conductors.filter((c) => {
      const matchBus = !busFilters.length || (c.tripCodes?.length?c.tripCodes:['Unassigned']).some(code=>busFilters.includes(code));
      const matchStatus = statusFilters.length === 0 || statusFilters.includes(c.status);
      return matchBus && matchStatus;
    });
  }, [conductors, busFilters, statusFilters]);

  const filteredManagers = fleetManagers.filter(m => !statusFilters.length || statusFilters.includes(m.status));

  const filteredTrips = useMemo(() => {
    return trips.filter((t) => {
      const matchStatus = statusFilters.length === 0 || statusFilters.includes(t.status);
      const matchType = typeFilters.length === 0 || typeFilters.includes(t.type);
      const matchBus = busFilters.length === 0 || busFilters.includes(t.bus);
      const matchConductor =
        conductorFilters.length === 0 || conductorFilters.includes(t.conductor);
      const matchDate = dateFilters.length === 0 || dateFilters.includes(t.date);
      return (
        matchStatus &&
        matchType &&
        matchBus &&
        matchConductor &&
        matchDate
      );
    });
  }, [trips, statusFilters, typeFilters, busFilters, routeFilters, conductorFilters, dateFilters]);

  const matchingCount = useMemo(() => {
    if (entity === 'students') return filteredStudents.length;
    if (entity === 'buses') return filteredBuses.length;
    if (entity === 'conductors') return filteredConductors.length;
    if (entity === 'fleetManagers') return filteredManagers.length;
    if (entity === 'trips') return filteredTrips.length;
    return 0;
  }, [
    entity,
    filteredStudents.length,
    filteredBuses.length,
    filteredConductors.length,
    filteredManagers.length,
    filteredTrips.length,
  ]);

  const handleExport = async () => {
    if (!entity || entity==='attendance' || matchingCount === 0 || isExporting) return;
    setIsExporting(true);

    try {
      // Recheck export authorization and constrain the current filter to confirmed IDs.
      const allowed=new Set<string>();
      for(let offset=0;;offset+=200){
        const rows=await api('/school/export/'+entity+'?limit=200&offset='+offset);
        for(const row of rows)allowed.add(row.id);
        if(rows.length<200)break;
      }
      if(entity!=='trips'&&({students:filteredStudents,buses:filteredBuses,conductors:filteredConductors,fleetManagers:filteredManagers})[entity].some(item=>!allowed.has(item.id)))throw Error('Refresh required');
      if (entity === 'students') {
        await exportRowsToExcel(
          'school_students.xlsx',
          'Students',
          filteredStudents.map((s) => ({
            'Admission Number': s.adm,
            'Student Name': s.name,
            Class: s.grade.replace(/^Grade\s+/i, ''),
            Section: s.section,
            'Assigned Trips':s.tripCodes?.join(', ')||'',
            'Assigned Stops':s.stopNames?.length?JSON.stringify(s.stopNames):'',
            Parent: s.parent,
            Phone: s.phone,
          }))
        );
        addToast(`Exported ${filteredStudents.length} Student record(s)`);
      } else if (entity === 'buses') {
        await exportRowsToExcel(
          'school_buses.xlsx',
          'Buses',
          filteredBuses.map((b) => ({
            'Bus ID': b.id,
            'Bus Number': b.number,
            Registration: b.reg,
            Capacity: b.capacity,
            Status: b.status,
            ETA: b.etaMinutes !== null ? `${b.etaMinutes} min` : '—',
          }))
        );
        addToast(`Exported ${filteredBuses.length} Bus record(s)`);
      } else if (entity === 'conductors') {
        await exportRowsToExcel(
          'school_conductors.xlsx',
          'Conductors',
          filteredConductors.map((c) => ({
            'Conductor ID': c.displayCode || '',
            Name: c.name,
            Phone: c.phone,
            'Assigned Trips':c.tripCodes?.join(', ')||'',
            Status: c.status,
          }))
        );
        addToast(`Exported ${filteredConductors.length} Conductor record(s)`);
      } else if (entity === 'fleetManagers') {
        await exportRowsToExcel('school_fleet_managers.xlsx','Fleet managers',filteredManagers.map(m=>({
          'FM ID':m.displayCode || '',Name:m.name,Phone:m.phone,Status:m.status
        })));
        addToast('Fleet managers exported');
      } else if (entity === 'trips') {
        await exportRowsToExcel(
          'school_trips.xlsx',
          'Trips',
          filteredTrips.map((t) => ({
            'Trip ID': t.displayCode || '',
            'Trip Name': t.name,
            Type: t.type,
            Bus: t.bus,
            Conductor: ('conductorId' in t && conductors.find(c=>c.id===t.conductorId)?.displayCode) || t.conductor,
            Status: t.status,
            Time: t.scheduledTime,
            Date: t.date,
          }))
        );
        addToast(`Exported ${filteredTrips.length} Trip record(s)`);
      }
      onClose();
    } catch {
      addToast('Failed to export Excel spreadsheet.', 'error');
    } finally {
      setIsExporting(false);
    }
  };

  if (!entity || !open) return null;
  if (entity==='attendance') return <AttendanceExport initial={initialFilters} onClose={onClose} />;
  const meta = ENTITY_TITLES[entity];

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={meta.title}
      subtitle={meta.subtitle}
      maxWidthClass="max-w-2xl"
      footer={
        <div className="w-full flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <span className="text-body-sm text-on-surface-variant tabular-nums">
              Matching records: <strong className="text-on-surface">{matchingCount}</strong>
            </span>
            <button
              type="button"
              onClick={resetAll}
              className="inline-flex items-center gap-1 text-label-md text-primary hover:underline"
            >
              <RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Reset Export Filters</span>
            </button>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg text-on-surface hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={matchingCount === 0 || isExporting}
              onClick={handleExport}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50 disabled:pointer-events-none"
            >
              {isExporting ? (
                <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
              ) : (
                <Download className="w-4 h-4" aria-hidden="true" />
              )}
              <span>{isExporting ? 'Exporting...' : `Export Excel (${matchingCount})`}</span>
            </button>
          </div>
        </div>
      }
    >
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {entity === 'students' && (
          <>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Bus Number
              </label>
              <MultiSelect
                options={studentBusOptions}
                selected={busFilters}
                onChange={setBusFilters}
                placeholder="All Buses"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Class
              </label>
              <MultiSelect
                options={classOptions.map((c) => ({
                  value: c,
                  label: c.replace(/^Grade\s+/i, 'Class '),
                }))}
                selected={classFilters}
                onChange={next=>{setClassFilters(next);setSectionFilters([])}}
                placeholder="All Classes"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Section
              </label>
              <MultiSelect
                options={sectionOptions.map((s) => ({ value: s, label: `Section ${s}` }))}
                selected={sectionFilters}
                onChange={setSectionFilters}
                placeholder="All Sections"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Assigned Stop
              </label>
              <MultiSelect
                options={stopOptions}
                selected={stopFilters}
                onChange={setStopFilters}
                placeholder="All Stops"
              />
            </div>
          </>
        )}

        {entity === 'buses' && (
          <>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Bus status
              </label>
              <MultiSelect
                options={['Online', 'Inactive', 'Offline']}
                selected={statusFilters}
                onChange={setStatusFilters}
                placeholder="All Statuses"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Minimum Seat Capacity
              </label>
              <input
                type="number"
                min={0}
                max={100}
                value={minCapacity}
                onChange={(e) => setMinCapacity(e.target.value)}
                placeholder="Any capacity"
                className="w-full rounded border border-outline-variant px-3 py-2 text-body-sm transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
          </>
        )}

        {entity === 'conductors' && (
          <>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Assigned Trips
              </label>
              <MultiSelect
                options={[...templates.map(t=>t.displayCode!).filter(Boolean),'Unassigned']}
                selected={busFilters}
                onChange={setBusFilters}
                placeholder="All Trips"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Account Status
              </label>
              <MultiSelect
                options={['Active', 'Disabled']}
                selected={statusFilters}
                onChange={setStatusFilters}
                placeholder="All Statuses"
              />
            </div>
          </>
        )}

        {entity === 'fleetManagers' && <label>Account Status
          <MultiSelect options={['Active','Disabled']} selected={statusFilters} onChange={setStatusFilters} placeholder="All statuses" />
        </label>}

        {entity === 'trips' && (
          <>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Trip Status
              </label>
              <MultiSelect
                options={['Active', 'Inactive', 'Ongoing','Completed']}
                selected={statusFilters}
                onChange={setStatusFilters}
                placeholder="All Statuses"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Trip Type
              </label>
              <MultiSelect
                options={['Pickup', 'Drop']}
                selected={typeFilters}
                onChange={setTypeFilters}
                placeholder="All Types"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Bus Number
              </label>
              <MultiSelect
                options={buses.map((b) => b.number)}
                selected={busFilters}
                onChange={setBusFilters}
                placeholder="All Buses"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Conductor
              </label>
              <MultiSelect
                options={conductorNameOptions}
                selected={conductorFilters}
                onChange={setConductorFilters}
                placeholder="All Conductors"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface-variant mb-1">
                Trip Date(s)
              </label>
              <MultiSelect
                options={tripDateOptions}
                selected={dateFilters}
                onChange={setDateFilters}
                placeholder="All Dates"
              />
            </div>
          </>
        )}
      </div>
    </Modal>
  );
};
