import { FleetMap } from '../components/FleetMap';
import React, { useEffect, useMemo, useState } from 'react';
import {
  ArrowRight,
  Bus as BusIcon,
  Calendar,
  Maximize2,
  Minimize2,
  Radio,
  RefreshCw,
  School,
  X,
} from 'lucide-react';
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';
import { FeatureLockedNotice } from '../components/FeatureLockedNotice';
import { Modal } from '../components/Modal';
import {
  isAppEnabledForCategory,
  isFeaturePermissionActive,
} from '../store/featurePolicies';
import { mergeBusTelemetry, useBusTelemetry } from '../store/TelemetryContext';
import { schoolEtaLabel } from '../store/backend';
import { CURRENT_TRANSIT_DATE, useTransit } from '../store/TransitContext';
import { Bus } from '../types/transit';
import { busMarkerColor } from '../components/busMarkerColor';

interface StudentChartProps {
  selectedDate: string;
  boardingCounts: { boarded: number; yetToBoard: number; absent: number; total: number };
  studentChartData: { name: string; value: number; color: string }[];
  pct: (part: number, total: number) => string;
}

const StudentBoardingChartCard = React.memo<StudentChartProps>(
  ({ selectedDate, boardingCounts, studentChartData, pct }) => (
    <article className="bg-surface border border-outline-variant rounded-lg p-gutter-lg flex flex-col justify-between gap-4">
      <div className="flex items-center justify-between gap-2">
        <div>
          <h2 className="font-title text-title-md text-on-surface">Student Boarding Status</h2>
          <p className="font-body text-body-sm text-on-surface-variant">
            Boarded, yet to board, and absent ({selectedDate})
          </p>
        </div>
        <span className="px-2.5 py-1 rounded-full bg-surface-container-low border border-outline-variant font-label text-label-md text-on-surface tabular-nums">
          {boardingCounts.total} Total
        </span>
      </div>

      <div className="flex flex-col sm:flex-row items-center gap-6">
        <div className="relative w-40 h-40 shrink-0">
          <ResponsiveContainer width="100%" height="100%">
            <PieChart>
              <Pie
                data={studentChartData}
                dataKey="value"
                nameKey="name"
                cx="50%"
                cy="50%"
                innerRadius={44}
                outerRadius={66}
                paddingAngle={2}
                strokeWidth={0}
              >
                {studentChartData.map((entry) => (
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
              {boardingCounts.total}
            </span>
            <span className="font-label text-label-sm text-on-surface-variant mt-0.5">
              Students
            </span>
          </div>
        </div>

        <div className="flex-1 w-full flex flex-col gap-2.5 text-body-sm">
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-2 text-on-surface">
              <span className="w-2.5 h-2.5 rounded-full bg-success" />
              Boarded
            </span>
            <span className="font-title text-title-sm text-on-surface tabular-nums">
              {boardingCounts.boarded}{' '}
              <span className="text-on-surface-variant font-body">
                ({pct(boardingCounts.boarded, boardingCounts.total)})
              </span>
            </span>
          </div>
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-2 text-on-surface">
              <span className="w-2.5 h-2.5 rounded-full bg-primary" />
              Yet to Board
            </span>
            <span className="font-title text-title-sm text-on-surface tabular-nums">
              {boardingCounts.yetToBoard}{' '}
              <span className="text-on-surface-variant font-body">
                ({pct(boardingCounts.yetToBoard, boardingCounts.total)})
              </span>
            </span>
          </div>
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-2 text-on-surface">
              <span className="w-2.5 h-2.5 rounded-full bg-error" />
              Absent
            </span>
            <span className="font-title text-title-sm text-on-surface tabular-nums">
              {boardingCounts.absent}{' '}
              <span className="text-on-surface-variant font-body">
                ({pct(boardingCounts.absent, boardingCounts.total)})
              </span>
            </span>
          </div>
        </div>
      </div>
    </article>
  )
);
StudentBoardingChartCard.displayName = 'StudentBoardingChartCard';

interface LiveFleetSectionProps {
  fleetCounts: { online: number; inactive: number; offline: number; total: number };
  dateAttendance: ReturnType<typeof useTransit>['attendance'];
}

const LiveFleetSection: React.FC<LiveFleetSectionProps> = ({ fleetCounts, dateAttendance }) => {
  const {
    buses,
    students,
    trips,
    schoolProfile,raw,
    isEffectivelyOffline,
    preferences,
    featurePolicies,
    updatePreferences,
    navigate,
    setSelectedBusIdForNav,
    addToast,
  } = useTransit();
  const { telemetryMap, refreshBusPositions } = useBusTelemetry();

  const liveMapEnabled =
    isFeaturePermissionActive(
      featurePolicies,
      'schoolDashboard',
      'liveTracking',
      'schoolDashboard'
    ) &&
    isFeaturePermissionActive(
      featurePolicies,
      'liveGps',
      'schoolDashboardLiveMap',
      'schoolDashboard'
    );

  const etaEnabled =
    isFeaturePermissionActive(
      featurePolicies,
      'schoolDashboard',
      'etaDisplay',
      'schoolDashboard'
    ) &&
    isFeaturePermissionActive(
      featurePolicies,
      'eta',
      'schoolDashboardEta',
      'schoolDashboard'
    );

  const [popupBusId, setPopupBusId] = useState<string | null>(null);
  const [detailBusId, setDetailBusId] = useState<string | null>(null);
  const [isFullscreenMap, setIsFullscreenMap] = useState(false);
  const [isRefreshing, setIsRefreshing] = useState(false);

  const liveBuses = useMemo(
    () => buses.map((b) => mergeBusTelemetry(b, telemetryMap)),
    [buses, telemetryMap]
  );

  useEffect(() => {
    if (!isFullscreenMap) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsFullscreenMap(false);
    };
    document.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = prevOverflow;
      document.removeEventListener('keydown', onKey);
    };
  }, [isFullscreenMap]);

  const handleRefreshPositions = () => {
    if (isRefreshing) return;
    setIsRefreshing(true);
    refreshBusPositions();
    window.setTimeout(() => setIsRefreshing(false), 360);
  };

  const getBusTripInfo = (bus: Bus) => {
    const activeTrip = trips.find((t) => t.bus === bus.number && t.status === 'Active');
    const fallbackTrip = trips.find((t) => t.bus === bus.number);
    const trip = activeTrip || fallbackTrip;
    const assigned = students.filter((s) => s.bus === bus.number).length;
    const boarded = dateAttendance.filter(
      (a) => a.bus === bus.number && a.status === 'Present (Boarded)'
    ).length;
    return {
      tripName: trip?.name || 'Unassigned Route',
      tripType: trip?.type || 'Pickup',
      assigned,
      boarded,
      etaLabel: !etaEnabled
        ? 'Disabled'
        : schoolEtaLabel(bus,isEffectivelyOffline),
    };
  };

  const popupBus = liveBuses.find((b) => b.id === popupBusId) || null;
  const detailBus = liveBuses.find((b) => b.id === detailBusId) || null;

  return (
    <>
      {/* C. Live Bus Monitoring Map */}
      {!liveMapEnabled ? (
        <FeatureLockedNotice
          compact
          title="Live Bus Overview Map is Disabled"
          description="Live GPS fleet map display on the School Dashboard is currently disabled by administrator policy."
          policyLabel="Live GPS Location Control / School Dashboard Control"
        />
      ) : (
        <section
          className={`bg-surface border border-outline-variant rounded-lg overflow-hidden flex flex-col ${
            isFullscreenMap ? 'fixed inset-4 z-50 shadow-2xl' : ''
          }`}
        >
        <div className="px-gutter-lg py-gutter-md border-b border-outline-variant flex flex-wrap items-center justify-between gap-gutter-md">
          <div className="flex flex-wrap items-center gap-gutter-md">
            <h2 className="font-headline text-headline-md text-on-surface">Live Bus Overview</h2>
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-success-container text-on-success-container font-label text-label-md tabular-nums">
                <span className="w-1.5 h-1.5 rounded-full bg-success" aria-hidden="true" />
                <span>{fleetCounts.online} Online</span>
              </span>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-offline-container text-on-offline-container font-label text-label-md tabular-nums">
                <span className="w-1.5 h-1.5 rounded-full bg-offline" aria-hidden="true" />
                <span>{fleetCounts.inactive + fleetCounts.offline} Offline / Inactive</span>
              </span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-2 border rounded px-3 py-2 text-label-md"><Radio size={16}/> {isEffectivelyOffline ? 0 : liveBuses.filter(b=>b.status==='Online' && Number.isFinite(b.x)).length} fresh GPS positions</span>
            <button
              type="button"
              onClick={handleRefreshPositions}
              disabled={isRefreshing}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low hover:border-outline active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-70"
            >
              <RefreshCw
                className={`w-4 h-4 text-on-surface-variant ${isRefreshing ? 'animate-spin text-primary' : ''}`}
                aria-hidden="true"
              />
              <span className="font-label text-label-md">Refresh</span>
            </button>
            <button
              type="button"
              onClick={() => setIsFullscreenMap((v) => !v)}
              aria-pressed={isFullscreenMap}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low hover:border-outline active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              {isFullscreenMap ? (
                <Minimize2 className="w-4 h-4 text-on-surface-variant" aria-hidden="true" />
              ) : (
                <Maximize2 className="w-4 h-4 text-on-surface-variant" aria-hidden="true" />
              )}
              <span className="font-label text-label-md">
                {isFullscreenMap ? 'Exit Full-screen' : 'Full-screen'}
              </span>
            </button>
          </div>
        </div>

        <div
          className={`relative w-full bg-surface-container-low overflow-hidden select-none ${
            isFullscreenMap ? 'flex-1' : 'h-96'
          }`}
        >
          <FleetMap selected={popupBusId} onSelect={setPopupBusId} />

          {/* Popup Card */}
          {popupBus && (() => {
            const info = getBusTripInfo(popupBus);
            return (
              <div
                style={{left:8,bottom:36}}
                className="dropdown-enter absolute z-20 w-72 max-w-[calc(100%-1rem)] max-h-[min(16rem,calc(100%-1rem))] overflow-auto wrap-anywhere bg-surface border border-outline-variant rounded-lg shadow-xl p-gutter-md"
              >
                <div className="flex items-start justify-between gap-2 pb-2 border-b border-outline-variant">
                  <div>
                    <h3 className="font-title text-title-md text-on-surface">{popupBus.number}</h3>
                    <p className="font-mono text-mono-sm text-on-surface-variant">{popupBus.reg}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setPopupBusId(null)}
                    aria-label="Close popup"
                    className="min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 inline-flex items-center justify-center p-1 rounded text-on-surface-variant hover:bg-surface-container active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <X className="w-4 h-4" aria-hidden="true" />
                  </button>
                </div>
                <div className="pt-2.5 flex flex-col gap-1.5 text-body-sm">
                  <div className="flex justify-between gap-2">
                    <span className="text-on-surface-variant">Trip</span>
                    <span className="font-title text-title-sm text-on-surface text-right">
                      {info.tripName}
                    </span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-on-surface-variant">Type / Status</span>
                    <span
                      className={`font-label text-label-md ${
                        popupBus.status === 'Online'
                          ? 'text-on-success-container'
                          : 'text-on-offline-container'
                      }`}
                    >
                      {info.tripType} · {popupBus.status}
                    </span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-on-surface-variant">Boarded</span>
                    <span className="font-body text-body-sm text-on-surface tabular-nums">
                      {info.boarded} / {info.assigned}
                    </span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-on-surface-variant">ETA to School</span>
                    <span className="font-title text-title-sm text-primary tabular-nums">
                      {info.etaLabel}
                    </span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-on-surface-variant">Telemetry</span>
                    <span className="font-label text-label-sm text-on-surface-variant">
                      {popupBus.telemetrySource}
                    </span>
                  </div>
                </div>
              </div>
            );
          })()}
        </div>
      </section>
      )}

      {/* D. Active Fleet Overview Cards */}
      <section aria-label="Active Bus Overview" className="flex flex-col gap-gutter-md">
        <div className="flex items-center justify-between">
          <h2 className="font-headline text-headline-md text-on-surface">Active Fleet Overview</h2>
          <button
            type="button"
            onClick={() => navigate('buses')}
            className="font-label text-label-lg text-primary hover:underline inline-flex items-center gap-1 active:scale-[0.97] transition-transform rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <span>Manage All Buses</span>
            <ArrowRight className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-gutter-md items-stretch">
          {liveBuses.map((bus) => {
            const info = getBusTripInfo(bus);
            const badgeCls =
              bus.status === 'Online'
                ? 'bg-success-container text-on-success-container'
                : bus.status === 'Inactive'
                  ? 'bg-warning-container text-on-warning-container'
                  : 'bg-offline-container text-on-offline-container';
            const dotCls =
              bus.status === 'Online'
                ? 'bg-success'
                : bus.status === 'Inactive'
                  ? 'bg-warning'
                  : 'bg-offline';

            return (
              <div
                key={bus.id}
                role="button"
                tabIndex={0}
                onClick={() => setDetailBusId(bus.id)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    setDetailBusId(bus.id);
                  }
                }}
                className="card-interactive bg-surface border border-outline-variant rounded-lg p-gutter-md flex flex-col justify-between gap-gutter-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <header className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="font-title text-title-md text-on-surface">{bus.number}</h3>
                    <p className="font-mono text-mono-sm text-on-surface-variant">{bus.reg}</p>
                  </div>
                  <span
                    className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full font-label text-label-md shrink-0 ${badgeCls}`}
                  >
                    <span className={`w-1.5 h-1.5 rounded-full ${dotCls}`} />
                    <span>{bus.status}</span>
                  </span>
                </header>
                <div className="flex flex-col gap-1">
                  <p className="font-body text-body-sm text-on-surface-variant">
                    {info.tripType} Trip · {info.tripName}
                  </p>
                </div>
                <footer className="pt-2 border-t border-outline-variant flex items-center justify-between text-body-sm tabular-nums">
                  <span className="text-on-surface-variant">
                    Boarded:{' '}
                    <strong className="text-on-surface">
                      {info.boarded} / {info.assigned}
                    </strong>
                  </span>
                  <span className="font-label text-label-md text-primary">
                    ETA {info.etaLabel}
                  </span>
                </footer>
              </div>
            );
          })}
        </div>
      </section>

      {/* Bus Details Modal */}
      <Modal
        open={Boolean(detailBus)}
        onClose={() => setDetailBusId(null)}
        title={
          detailBus ? `${detailBus.number} — ${getBusTripInfo(detailBus).tripName}` : ''
        }
        subtitle={detailBus ? detailBus.reg : ''}
        maxWidthClass="max-w-md"
        footer={
          <>
            <button
              type="button"
              onClick={() => setDetailBusId(null)}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Close
            </button>
            {detailBus && (
              <button
                type="button"
                onClick={() => {
                  const targetId = detailBus.id;
                  setDetailBusId(null);
                  setSelectedBusIdForNav(targetId);
                  navigate('live-tracking');
                }}
                className="px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                Track on Live Map
              </button>
            )}
          </>
        }
      >
        {detailBus && (() => {
          const info = getBusTripInfo(detailBus);
          return (
            <div className="grid grid-cols-2 gap-3 text-body-sm">
              <div className="p-3 rounded bg-surface-container-low border border-outline-variant">
                <span className="block text-on-surface-variant font-label text-label-md">
                  Status
                </span>
                <span className="font-title text-title-sm text-on-surface">
                  {detailBus.status} ({info.tripType})
                </span>
              </div>
              <div className="p-3 rounded bg-surface-container-low border border-outline-variant">
                <span className="block text-on-surface-variant font-label text-label-md">
                  ETA to School
                </span>
                <span className="font-title text-title-sm text-primary tabular-nums">
                  {info.etaLabel}
                </span>
              </div>
              <div className="p-3 rounded bg-surface-container-low border border-outline-variant">
                <span className="block text-on-surface-variant font-label text-label-md">
                  Boarded Students
                </span>
                <span className="font-title text-title-sm text-on-surface tabular-nums">
                  {info.boarded} / {info.assigned}
                </span>
              </div>
              <div className="p-3 rounded bg-surface-container-low border border-outline-variant">
                <span className="block text-on-surface-variant font-label text-label-md">
                  Current Location
                </span>
                <span className="font-title text-title-sm text-on-surface">
                  {detailBus.location}
                </span>
              </div>
              <div className="col-span-2 p-3 rounded bg-surface-container-low border border-outline-variant flex items-center justify-between">
                <span className="text-on-surface-variant font-label text-label-md">
                  Telemetry Source
                </span>
                <span className="font-mono text-mono-sm text-on-surface">
                  {detailBus.telemetrySource} · {detailBus.lastPing}
                </span>
              </div>
            </div>
          );
        })()}
      </Modal>
    </>
  );
};

export const DashboardPage: React.FC = () => {
  const { buses, students, attendance, schoolProfile, featurePolicies } = useTransit();

  const attendanceEnabled =
    isFeaturePermissionActive(
      featurePolicies,
      'schoolDashboard',
      'attendanceMonitoring',
      'schoolDashboard'
    ) && isAppEnabledForCategory(featurePolicies, 'attendance', 'schoolDashboard');

  const [selectedDate, setSelectedDate] = useState<string>(CURRENT_TRANSIT_DATE);

  const fleetCounts = useMemo(() => {
    const online = buses.filter((b) => b.status === 'Online').length;
    const inactive = buses.filter((b) => b.status === 'Inactive').length;
    const offline = buses.filter((b) => b.status === 'Offline').length;
    return { online, inactive, offline, total: buses.length };
  }, [buses]);

  const dateAttendance = useMemo(
    () => attendance.filter((a) => a.date === selectedDate),
    [attendance, selectedDate]
  );

  const boardingCounts = useMemo(() => {
    const count=(status:string)=>dateAttendance.filter(a=>a.status===status).length;
    return {boarded:count('Present (Boarded)'),yetToBoard:count('Yet to Board'),absent:count('Absent'),total:dateAttendance.length};
  },[dateAttendance]);

  const studentChartData = useMemo(
    () => [
      { name: 'Boarded', value: boardingCounts.boarded, color: '#157F3D' },
      { name: 'Yet to Board', value: boardingCounts.yetToBoard, color: '#1E6FA8' },
      { name: 'Absent', value: boardingCounts.absent, color: '#DC2626' },
    ],
    [boardingCounts]
  );

  const pct = useMemo(
    () => (part: number, total: number) =>
      total === 0 ? '0%' : `${((part / total) * 100).toFixed(1).replace(/\.0$/, '')}%`,
    []
  );

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-7xl w-full mx-auto">
      {/* A. Welcome Section & Date Filter */}
      <section className="flex flex-col sm:flex-row sm:items-end justify-between gap-gutter-sm">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">
            Good Morning, Administrator
          </h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">
            Here is your school&apos;s transportation overview for {schoolProfile.name}.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 self-start sm:self-auto">
          <label
            htmlFor="dashboard-date"
            className="inline-flex items-center gap-2 px-3 py-1.5 rounded bg-surface border border-outline-variant text-on-surface-variant focus-within:ring-2 focus-within:ring-primary focus-within:border-primary"
          >
            <Calendar className="w-4 h-4 text-primary shrink-0" aria-hidden="true" />
            <input
              id="dashboard-date"
              type="date"
              value={selectedDate}
              onChange={(e) => setSelectedDate(e.target.value)}
              className="border-0 p-0 bg-transparent font-label text-label-md text-on-surface focus:outline-none focus:ring-0"
            />
          </label>
        </div>
      </section>

      <section aria-label="Student boarding status">
        {attendanceEnabled ? (
          <StudentBoardingChartCard
            selectedDate={selectedDate}
            boardingCounts={boardingCounts}
            studentChartData={studentChartData}
            pct={pct}
          />
        ) : (
          <div className="bg-surface border border-outline-variant rounded-lg p-gutter-lg flex flex-col justify-center">
            <FeatureLockedNotice
              compact
              title="Student Boarding Chart Restricted"
              description="Attendance monitoring on the School Dashboard is turned off in Feature Management."
              policyLabel="Attendance Management / School Dashboard Control"
            />
          </div>
        )}
      </section>

      {/* C & D. Live Map & Active Fleet Overview (isolated telemetry subscriber) */}
      <LiveFleetSection fleetCounts={fleetCounts} dateAttendance={dateAttendance} />
    </div>
  );
};
