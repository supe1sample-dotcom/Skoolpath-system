import {ExportModal} from '../components/ExportModal';
import { RosterTable, sortedChoices, useRosterPage } from '../components/RosterTable';
import React, { memo, useDeferredValue, useMemo, useState } from 'react';
import {
  CloudOff,
  RefreshCcw,
  Wifi,
  WifiOff,
} from 'lucide-react';
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';
import { FeatureLockedNotice } from '../components/FeatureLockedNotice';
import { LongPressButton } from '../components/LongPressButton';
import { MultiSelect } from '../components/MultiSelect';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { CURRENT_TRANSIT_DATE, useTransit } from '../store/TransitContext';
import { AttendanceRecord, AttendanceStatus } from '../types/transit';

type SortAttKey = 'adm' | 'name' | 'grade' | 'bus';

interface AttendanceRowProps {
  record: AttendanceRecord;
  dateFilter: string;
  canMarkBoarded: boolean;
  canMarkAbsent: boolean;
  canMarkDrop: boolean;
  onMarkAttendance: (studentId: string, date: string, status: AttendanceStatus, leg: 'pickup' | 'drop') => void;
}

const AttendanceRow = memo<AttendanceRowProps>(
  ({ record: r, dateFilter, canMarkBoarded, canMarkAbsent, canMarkDrop, onMarkAttendance }) => {
  const isPresent = r.status === 'Present (Boarded)';
  const isAbsent = r.status === 'Absent';
  const actions = [
    { code: 'P', label: 'Present', allowed: canMarkBoarded && r.editableLeg === 'pickup', selected: r.pickup === 'boarded' },
    { code: 'A', label: 'Absent', allowed: canMarkAbsent && !!r.editableLeg, selected: isAbsent },
    { code: 'D', label: 'Deboarded', allowed: canMarkDrop && r.editableLeg === 'drop', selected: r.drop === 'deboarded' },
  ].filter(action => action.code !== 'D' || r.pickup !== 'absent');
  const badgeCls = isPresent
    ? 'bg-success-container text-on-success-container'
    : isAbsent
      ? 'bg-error-container text-on-error-container'
      : 'bg-primary-container text-on-primary-container';

  return (
    <tr className="table-row-hover hover:bg-surface-container-low transition-colors">
      <td className="px-3 py-3 font-mono text-mono-sm text-on-surface tabular-nums whitespace-nowrap">
        {r.adm}
      </td>
      <td className="px-3 py-3 font-title text-title-sm text-on-surface">{r.name}</td>
      <td className="px-3 py-3 font-body text-body-md text-on-surface">{r.grade}</td>
      <td className="px-3 py-3 font-body text-body-md text-on-surface">{r.section}</td>
      <td className="px-3 py-3 font-body text-body-md text-on-surface whitespace-nowrap">
        {r.bus}{r.dropBus && r.dropBus !== r.bus ? ' / ' + r.dropBus : ''}
      </td>
      <td className="px-3 py-3">
        <div className="flex items-center gap-2">
          <span
            className={`inline-flex items-center px-2.5 py-0.5 rounded-full font-label text-label-md whitespace-nowrap ${badgeCls}`}
          >
            {r.drop === 'deboarded' ? 'Deboarded' : r.drop === 'pending' ? 'Drop pending' : r.status}
          </span>
          {!r.synced && (
            <span className="font-label text-label-sm text-warning whitespace-nowrap">
              Queued
            </span>
          )}
        </div>
      </td>
      <td className="px-3 py-3 font-body text-body-sm text-on-surface-variant tabular-nums whitespace-nowrap">
        {r.pickup && <div>Pickup · {r.pickup === 'absent' ? 'Absent ' : ''}{r.pickupTime || (r.pickup === 'pending' ? 'Pending' : '—')}</div>}
        {r.drop && <div>Drop · {r.drop === 'absent' ? 'Absent ' : ''}{r.dropTime || (r.drop === 'pending' ? 'Pending' : '—')}</div>}
      </td>
      <td className="px-3 py-3 text-right whitespace-nowrap">
        <div className="inline-flex items-center gap-1.5">
          {actions.map(({ code, label, allowed, selected }) => (
            <LongPressButton key={code} durationMs={2500} disabled={!allowed}
              onLongPress={() => {
                if (allowed && r.editableLeg) onMarkAttendance(r.studentId, dateFilter,
                  code === 'A' ? 'Absent' : 'Present (Boarded)', r.editableLeg);
              }}
              ariaLabel={r.name + ' · ' + label + (allowed ? ' · hold 2.5 seconds to mark' : '')}
              title={allowed ? 'Hold 2.5 seconds to mark ' + label : label + ' · read only'}
              fillClassName="bg-primary/25"
              className={'min-h-10 min-w-10 rounded border font-label text-label-md ' +
                (selected ? code === 'A' ? 'bg-error-container text-on-error-container' : 'bg-success-container text-on-success-container'
                  : 'border-outline-variant bg-surface text-on-surface-variant')}>
              <span>{code}</span>
            </LongPressButton>
          ))}
        </div>
      </td>
    </tr>
  );
});
AttendanceRow.displayName = 'AttendanceRow';

export const AttendancePage: React.FC = () => {
  const {
    attendance,
    featurePolicies,
    isEffectivelyOffline,
    offlineAttendanceQueue,
    markAttendance,
    syncOfflineAttendance,
    addToast,
  } = useTransit();

  const canMarkBoarded =
    isFeaturePermissionActive(
      featurePolicies,
      'attendance',
      'markBoarded',
      'schoolDashboard'
    ) &&
    isFeaturePermissionActive(
      featurePolicies,
      'attendance',
      'editAttendance',
      'schoolDashboard'
    );
  const canMarkDrop =
    isFeaturePermissionActive(featurePolicies, 'attendance', 'markDeboarded', 'schoolDashboard') &&
    isFeaturePermissionActive(featurePolicies, 'attendance', 'editAttendance', 'schoolDashboard');
  const canMarkAbsent =
    isFeaturePermissionActive(
      featurePolicies,
      'attendance',
      'markAbsent',
      'schoolDashboard'
    ) &&
    isFeaturePermissionActive(
      featurePolicies,
      'attendance',
      'editAttendance',
      'schoolDashboard'
    );
  const canViewHistory = isFeaturePermissionActive(
    featurePolicies,
    'attendance',
    'attendanceHistory',
    'schoolDashboard'
  );

  const [exportOpen, setExportOpen] = useState(false);
  const canExport = canViewHistory && ['reports','excelImportExport'].every(key =>
    isFeaturePermissionActive(featurePolicies,'schoolDashboard',key,'schoolDashboard'));
  const [search, setSearch] = useState('');
  const deferredSearch = useDeferredValue(search);
  const [dateFilter, setDateFilter] = useState(CURRENT_TRANSIT_DATE);
  const effectiveDate = canViewHistory ? dateFilter : CURRENT_TRANSIT_DATE;
  const [busFilters, setBusFilters] = useState<string[]>([]);
  const [classFilters, setClassFilters] = useState<string[]>([]);
  const [sectionFilters, setSectionFilters] = useState<string[]>([]);
  const [statusFilters, setStatusFilters] = useState<string[]>([]);
  const [sortKey, setSortKey] = useState<SortAttKey>('adm');
  const [sortAsc, setSortAsc] = useState(true);

  const dateRecords=useMemo(()=>attendance.filter(a=>a.date===effectiveDate),[attendance,effectiveDate]);

  const busOptions = useMemo(() => sortedChoices(dateRecords.flatMap(r => [r.bus, r.dropBus || ''])), [dateRecords]);
  const gradeOptions = useMemo(() => sortedChoices(dateRecords.map(r => r.grade)), [dateRecords]);
  const sectionOptions = useMemo(() => sortedChoices(dateRecords
    .filter(r => !classFilters.length || classFilters.includes(r.grade))
    .map(r => r.section)), [dateRecords, classFilters]);

  const filtered = useMemo(() => {
    const q = deferredSearch.trim().toLowerCase();
    const list = dateRecords.filter((r) => {
      const matchQ = !q || [r.name, r.adm, r.bus, r.dropBus, r.grade, r.section, r.status, r.pickup, r.drop].join(' ').toLowerCase().includes(q);
      const matchBus = busFilters.length === 0 || busFilters.includes(r.bus) || busFilters.includes(r.dropBus ?? '');
      const matchCls = classFilters.length === 0 || classFilters.includes(r.grade);
      const matchSt = statusFilters.length === 0 ||
        (statusFilters.includes('Present') && r.pickup === 'boarded') ||
        (statusFilters.includes('Deboarded') && r.drop === 'deboarded') ||
        (statusFilters.includes('Pending') && r.status === 'Yet to Board') ||
        (statusFilters.includes('Absent') && r.status === 'Absent');
      return matchQ && matchBus && matchCls && matchSt && (!sectionFilters.length || sectionFilters.includes(r.section));
    });
    return list.sort((a, b) =>
      sortAsc ? a[sortKey].localeCompare(b[sortKey]) : b[sortKey].localeCompare(a[sortKey])
    );
  }, [dateRecords, deferredSearch, busFilters, classFilters, sectionFilters, statusFilters, sortKey, sortAsc]);

  const presentCount = useMemo(
    () => filtered.filter((r) => r.status === 'Present (Boarded)').length,
    [filtered]
  );
  const absentCount = useMemo(
    () => filtered.filter((r) => r.status === 'Absent').length,
    [filtered]
  );
  const yetToBoardCount = useMemo(
    () => filtered.filter((r) => r.status === 'Yet to Board').length,
    [filtered]
  );

  const attendanceChartData = useMemo(
    () => [
      { name: 'Present', value: presentCount, color: '#157F3D' },
      { name: 'Pending', value: yetToBoardCount, color: '#1E6FA8' },
      { name: 'Absent', value: absentCount, color: '#DC2626' },
    ],
    [presentCount, yetToBoardCount, absentCount]
  );

  const pct = (part: number, total: number) =>
    total === 0 ? '0%' : `${((part / total) * 100).toFixed(1).replace(/\.0$/, '')}%`;

  const { setPage, pageRows, footer } = useRosterPage(filtered);

  const handleSort = (key: SortAttKey) => {
    if (sortKey === key) setSortAsc((v) => !v);
    else {
      setSortKey(key);
      setSortAsc(true);
    }
  };

  const handleReset = () => {
    setSearch('');
    setBusFilters([]);
    setClassFilters([]);
    setStatusFilters([]);
    setSectionFilters([]);
    setDateFilter(CURRENT_TRANSIT_DATE);
    setPage(1);
    addToast('Attendance filters reset', 'info');
  };

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-7xl w-full mx-auto">
      {/* A. Header */}
      <section className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">
            Attendance Monitoring
          </h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">
            Monitor student pickup &amp; boarding attendance across active routes.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {canExport && <button className="rounded bg-primary px-3 py-2 text-on-primary" onClick={()=>setExportOpen(true)}>Export Excel</button>}
          {canExport && exportOpen && <ExportModal open entity="attendance" onClose={()=>setExportOpen(false)}
            initialFilters={{dates:[effectiveDate],buses:busFilters,classes:classFilters,sections:sectionFilters,statuses:statusFilters}}/>}
          <button
            type="button"
            onClick={syncOfflineAttendance}
            aria-pressed={isEffectivelyOffline}
            className={`inline-flex items-center gap-2 px-3 py-1.5 rounded border font-label text-label-md active:scale-[0.97] transition-[background-color,border-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
              isEffectivelyOffline
                ? 'bg-warning-container border-warning/30 text-on-warning-container hover:bg-warning-container/80'
                : 'bg-surface border-outline-variant text-on-surface hover:bg-surface-container-low hover:border-outline'
            }`}
          >
            {isEffectivelyOffline ? (
              <WifiOff className="w-3.5 h-3.5" aria-hidden="true" />
            ) : (
              <Wifi className="w-3.5 h-3.5 text-success" aria-hidden="true" />
            )}
            <span>{isEffectivelyOffline ? 'Disconnected · refresh' : 'Online · refresh'}</span>
          </button>

          {offlineAttendanceQueue.length > 0 && !isEffectivelyOffline ? (
            <button
              type="button"
              onClick={syncOfflineAttendance}
              className="inline-flex items-center gap-2 px-3 py-1.5 rounded bg-primary text-on-primary font-label text-label-md hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              <RefreshCcw className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Sync Queued ({offlineAttendanceQueue.length})</span>
            </button>
          ) : (
            <span className="inline-flex items-center gap-2 px-3 py-1.5 rounded bg-secondary-container text-on-secondary-container font-label text-label-md">
              {offlineAttendanceQueue.length > 0 ? (
                <>
                  <CloudOff className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>{offlineAttendanceQueue.length} Queued Offline</span>
                </>
              ) : (
                <>
                  <RefreshCcw className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Synced from Bus App</span>
                </>
              )}
            </span>
          )}
        </div>
      </section>

      {(!canViewHistory || !canMarkBoarded || !canMarkAbsent) && (
        <FeatureLockedNotice
          compact
          title="Partial Attendance Policy Active"
          description={
            !canViewHistory
              ? 'Historical attendance browsing is restricted to the active transit date; restricted status actions are disabled.'
              : 'Some attendance marking or editing permissions are currently disabled.'
          }
          policyLabel="Attendance Management"
        />
      )}

      {/* B. Attendance Summary Pie Chart */}
      <section aria-label="Attendance Breakdown Chart">
        <article className="bg-surface border border-outline-variant rounded-lg p-gutter-lg flex flex-col sm:flex-row items-center gap-6">
          <div className="relative w-40 h-40 shrink-0">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={attendanceChartData}
                  dataKey="value"
                  nameKey="name"
                  cx="50%"
                  cy="50%"
                  innerRadius={44}
                  outerRadius={66}
                  paddingAngle={2}
                  strokeWidth={0}
                >
                  {attendanceChartData.map((entry) => (
                    <Cell key={entry.name} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip
                  formatter={(value, name) => [`${value ?? 0} students`, String(name ?? '')]}
                  contentStyle={{
                    backgroundColor: 'var(--color-surface)',
                    borderRadius: '8px',
                    border: '1px solid var(--color-outline-variant)',
                    color: 'var(--color-on-surface)',
                    fontSize: '12px',
                  }}
                  itemStyle={{ color: 'var(--color-on-surface)' }}
                />
              </PieChart>
            </ResponsiveContainer>
            <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none">
              <span className="font-headline text-headline-md text-on-surface tabular-nums leading-none">
                {filtered.length}
              </span>
              <span className="font-label text-label-sm text-on-surface-variant mt-0.5">
                Students
              </span>
            </div>
          </div>

          <div className="flex-1 w-full flex flex-col gap-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="font-title text-title-md text-on-surface">
                  Daily Boarding Breakdown
                </h2>
                <p className="font-body text-body-sm text-on-surface-variant">
                  Attendance overview for {effectiveDate} ({filtered.length} filtered students)
                </p>
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-body-sm pt-1">
              <div className="flex items-center justify-between px-3 py-2 rounded-md bg-surface-container-low border border-outline-variant">
                <span className="inline-flex items-center gap-2 text-on-surface">
                  <span className="w-2.5 h-2.5 rounded-full bg-success" />
                  Present
                </span>
                <span className="font-title text-title-sm text-on-surface tabular-nums">
                  {presentCount}{' '}
                  <span className="text-on-surface-variant font-body">
                    ({pct(presentCount, filtered.length)})
                  </span>
                </span>
              </div>
              <div className="flex items-center justify-between px-3 py-2 rounded-md bg-surface-container-low border border-outline-variant">
                <span className="inline-flex items-center gap-2 text-on-surface">
                  <span className="w-2.5 h-2.5 rounded-full bg-primary" />
                  Pending
                </span>
                <span className="font-title text-title-sm text-on-surface tabular-nums">
                  {yetToBoardCount}{' '}
                  <span className="text-on-surface-variant font-body">
                    ({pct(yetToBoardCount, filtered.length)})
                  </span>
                </span>
              </div>
              <div className="flex items-center justify-between px-3 py-2 rounded-md bg-surface-container-low border border-outline-variant">
                <span className="inline-flex items-center gap-2 text-on-surface">
                  <span className="w-2.5 h-2.5 rounded-full bg-error" />
                  Absent
                </span>
                <span className="font-title text-title-sm text-on-surface tabular-nums">
                  {absentCount}{' '}
                  <span className="text-on-surface-variant font-body">
                    ({pct(absentCount, filtered.length)})
                  </span>
                </span>
              </div>
            </div>
          </div>
        </article>
      </section>

      <RosterTable title="Attendance">
      <section className="bg-surface border border-outline-variant rounded-lg p-gutter-md">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-7 gap-3 items-end">
          <div>
            <label
              htmlFor="att-search"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Search Student
            </label>
            <input
              id="att-search"
              type="text"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
              placeholder="Name, ID, bus, class…"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label
              htmlFor="att-date"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Date
            </label>
            <input
              id="att-date"
              type="date"
              disabled={!canViewHistory}
              title={
                canViewHistory
                  ? 'Filter attendance by date'
                  : 'Attendance History Access is disabled in Feature Management'
              }
              value={effectiveDate}
              onChange={(e) => {
                setDateFilter(e.target.value);
                setBusFilters([]);
                setClassFilters([]);
                setSectionFilters([]);
                setPage(1);
              }}
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60 disabled:bg-surface-container-low"
            />
          </div>
          <div>
            <label
              htmlFor="att-bus"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Bus Number
            </label>
            <MultiSelect
              id="att-bus"
              options={busOptions}
              selected={busFilters}
              onChange={(next) => {
                setBusFilters(next);
                setPage(1);
              }}
              placeholder="All Buses"
            />
          </div>
          <div>
            <label
              htmlFor="att-class"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Class
            </label>
            <MultiSelect
              id="att-class"
              options={gradeOptions}
              selected={classFilters}
              onChange={(next) => {
                setClassFilters(next);
                setSectionFilters([]);
                setPage(1);
              }}
              placeholder="All Classes"
            />
          </div>
          <div>
            <label htmlFor="att-section" className="block font-label text-label-md text-on-surface-variant mb-1">
              Section
            </label>
            <MultiSelect
              id="att-section"
              options={sectionOptions}
              selected={sectionFilters}
              onChange={next => { setSectionFilters(next); setPage(1); }}
              placeholder="All Sections"
            />
          </div>
          <div>
            <label
              htmlFor="att-status"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Status
            </label>
            <MultiSelect
              id="att-status"
              options={['Present', 'Pending', 'Absent', 'Deboarded']}
              selected={statusFilters}
              onChange={(next) => {
                setStatusFilters(next);
                setPage(1);
              }}
              placeholder="All Statuses"
            />
          </div>
          <div>
            <button
              type="button"
              onClick={handleReset}
              className="w-full px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-md text-on-surface hover:bg-surface-container-low hover:border-outline active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Reset Filters
            </button>
          </div>
        </div>
      </section>

      {/* D. Attendance Table */}
      <section className="bg-surface border border-outline-variant rounded-lg overflow-hidden flex flex-col">
        <div className="overflow-auto max-h-[65vh]">
          <table className="w-full text-left border-collapse min-w-[780px]">
            <thead className="sticky top-0 z-10 bg-surface-container-low border-b border-outline-variant shadow-[inset_0_-1px_0_var(--color-outline-variant)]">
              <tr>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  <button
                    type="button"
                    onClick={() => handleSort('adm')}
                    className="inline-flex items-center gap-1 hover:text-on-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary rounded px-1 -mx-1 cursor-pointer"
                  >
                    Admission No.
                  </button>
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  <button
                    type="button"
                    onClick={() => handleSort('name')}
                    className="inline-flex items-center gap-1 hover:text-on-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary rounded px-1 -mx-1 cursor-pointer"
                  >
                    Student Name
                  </button>
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  <button
                    type="button"
                    onClick={() => handleSort('grade')}
                    className="inline-flex items-center gap-1 hover:text-on-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary rounded px-1 -mx-1 cursor-pointer"
                  >
                    Class
                  </button>
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  Sec
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  <button
                    type="button"
                    onClick={() => handleSort('bus')}
                    className="inline-flex items-center gap-1 hover:text-on-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary rounded px-1 -mx-1 cursor-pointer"
                  >
                    Bus Number
                  </button>
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  Attendance Status
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap"
                >
                  Attendance times
                </th>
                <th
                  scope="col"
                  className="px-3 py-3 font-label text-label-md text-on-surface-variant text-right whitespace-nowrap"
                >
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-outline-variant select-none">
              {pageRows.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-3 py-8 text-center text-body-md text-on-surface-variant">
                    No attendance records match your filters.
                  </td>
                </tr>
              ) : (
                pageRows.map((r) => (
                  <AttendanceRow
                    key={r.id}
                    record={r}
                    dateFilter={effectiveDate}
                    canMarkBoarded={canMarkBoarded}
                    canMarkAbsent={canMarkAbsent}
                    canMarkDrop={canMarkDrop}
                    onMarkAttendance={markAttendance}
                  />
                ))
              )}
            </tbody>
          </table>
        </div>
        {footer}
      </section>
      </RosterTable>
    </div>
  );
};
