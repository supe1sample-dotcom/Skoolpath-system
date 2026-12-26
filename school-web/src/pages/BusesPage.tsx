import React, { useCallback, useMemo, useState } from 'react';
import {
  Loader2,
  MapPin,
  Navigation,
  Pencil,
  Plus,
  RefreshCw,
  Route,
  Trash2,
  Users,
} from 'lucide-react';
import { Modal } from '../components/Modal';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { mergeBusTelemetry, useBusTelemetry } from '../store/TelemetryContext';
import { CURRENT_TRANSIT_DATE, useTransit } from '../store/TransitContext';
import { Bus, BusStatus } from '../types/transit';
import { schoolEtaLabel } from '../store/backend';

interface BusStats {
  assigned: number;
  boarded: number;
  tripType: string;
  conductor: string;
  route: string;
}

interface BusCardProps {
  bus: Bus;
  stats: BusStats;
  etaEnabled: boolean;
  offline: boolean;
  isRefreshingEta: boolean;
  onGetEta: (id: string) => void;
  onLiveLocation: (id: string) => void;
  onStudents: () => void;
  onTrips: () => void;
  onEdit: (bus: Bus) => void;
  onAskDelete: (bus: Bus) => void;
}

// Keep each row's line height fixed while fitting the text to the actual rendered width.
function CardLabel({ children, className }: { children: string; className: string }) {
  const ref = React.useRef<HTMLSpanElement>(null);
  React.useLayoutEffect(() => {
    const label = ref.current!;
    const fit = () => {
      label.style.fontSize = '';
      if (!label.clientWidth || label.scrollWidth <= label.clientWidth) return;
      const base = parseFloat(getComputedStyle(label).fontSize);
      const min = Math.min(base, parseFloat(getComputedStyle(document.documentElement).fontSize) * .75);
      label.style.fontSize = Math.max(min, base * label.clientWidth / label.scrollWidth) + 'px';
    };
    fit();
    const observer = new ResizeObserver(fit);
    observer.observe(label);
    return () => observer.disconnect();
  }, [children]);
  return <span ref={ref} tabIndex={0} title={children} className={`block min-w-0 truncate ${className}`}>{children}</span>;
}

const BusCard = React.memo<BusCardProps>(
  ({
    bus,
    stats,
    etaEnabled,
    offline,
    isRefreshingEta,
    onGetEta,
    onLiveLocation,
    onStudents,
    onTrips,
    onEdit,
    onAskDelete,
  }) => {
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

    const actions = [
      { title: 'Live Location', icon: MapPin, click: () => onLiveLocation(bus.id) },
      { title: 'Students', icon: Users, click: onStudents },
      { title: 'Trips', icon: Navigation, click: onTrips },
      { title: etaEnabled ? 'Refresh ETA' : 'ETA display is disabled in Feature Management',
        icon: RefreshCw, click: () => onGetEta(bus.id), disabled: !etaEnabled || isRefreshingEta },
      { title: 'Edit Bus', icon: Pencil, click: () => onEdit(bus) },
      { title: 'Delete Bus', icon: Trash2, click: () => onAskDelete(bus) },
    ];
    return (
      <article className="bg-surface border border-outline-variant hover:border-outline transition-colors duration-150 rounded-lg p-3 flex flex-col gap-2 min-w-0">
        <header className="flex flex-nowrap! items-start justify-between gap-2">
          <div className="flex-1 min-w-0">
            <h3><CardLabel className="font-title text-title-md text-on-surface h-6 leading-6">{bus.number}</CardLabel></h3>
            <CardLabel className="font-mono text-mono-sm text-on-surface-variant h-5 leading-5">{bus.reg}</CardLabel>
          </div>
          <span className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full font-label text-label-md shrink-0 ${badgeCls}`}>
            <span className={`w-1.5 h-1.5 rounded-full ${dotCls}`} />
            {bus.status}
          </span>
        </header>
        <div className="flex gap-2 items-center text-body-sm h-5">
          <span className="shrink-0 text-on-surface-variant">Conductor</span>
          <CardLabel className="flex-1 text-right h-5 leading-5 font-medium">{stats.conductor}</CardLabel>
        </div>
        <div className="flex gap-2 items-center text-body-sm h-5">
          <span className="shrink-0 text-on-surface-variant">Route</span>
          <CardLabel className="flex-1 text-right h-5 leading-5 font-medium">{stats.route}</CardLabel>
        </div>
        <div className="flex gap-2 items-center justify-between text-body-sm h-5">
          <span className="truncate">{stats.tripType} Trip</span>
          <span className="truncate tabular-nums text-on-surface-variant">
            ETA <strong className="text-primary">{!etaEnabled ? 'Disabled' : schoolEtaLabel(bus,offline)}</strong>
          </span>
        </div>
        <div className="flex gap-2 justify-between text-body-sm text-on-surface-variant h-5">
          <span className="truncate">Boarded / Assigned</span>
          <strong className="truncate text-on-surface tabular-nums">{stats.boarded} / {stats.assigned}</strong>
        </div>
        <footer className="pt-1 border-t border-outline-variant grid grid-cols-7 items-center">
          {actions.map(({ title, icon: Icon, click, disabled }) => (
            <button key={title} type="button" title={title} aria-label={`${title} for ${bus.number}`}
              disabled={disabled} onClick={click}
              className={`inline-flex h-10 min-w-0 items-center justify-center rounded text-on-surface-variant transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50 ${Icon === Trash2 ? 'hover:bg-error-container hover:text-error' : 'hover:bg-primary-container hover:text-primary'}`}>
              <Icon className={`w-4 h-4 ${Icon === RefreshCw && isRefreshingEta ? 'animate-spin' : ''}`} aria-hidden="true" />
            </button>
          ))}
        </footer>
      </article>
    );
  }
);
BusCard.displayName = 'BusCard';

export const BusesPage: React.FC = () => {
  const {
    buses,
    conductors,
    students,
    trips,
    attendance,
    schoolProfile,
    featurePolicies,
    saveBus,
    deleteBus,
    navigate,
    setSelectedBusIdForNav,
    isEffectivelyOffline,
  } = useTransit();
  const { telemetryMap, refreshBusEta } = useBusTelemetry();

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

  const liveBuses = useMemo(
    () => buses.map((b) => mergeBusTelemetry(b, telemetryMap)),
    [buses, telemetryMap]
  );

  const [statusFilters, setStatusFilters] = useState<BusStatus[]>([]);

  // Add/Edit Modal
  const [formOpen, setFormOpen] = useState(false);
  const [editingBus, setEditingBus] = useState<Bus | null>(null);
  const [formState, setFormState] = useState({
    number: '',
    reg: '',
    capacity: 36,
    status: 'Offline' as BusStatus,
  });
  const [formError, setFormError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [refreshingEtaId, setRefreshingEtaId] = useState<string | null>(null);

  // Delete Modal
  const [deleteTarget, setDeleteTarget] = useState<Bus | null>(null);
  const [deleteBlockedReason, setDeleteBlockedReason] = useState<string | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleGetEta = useCallback(
    (busId: string) => {
      setRefreshingEtaId((curr) => {
        if (curr === busId) return curr;
        refreshBusEta(busId);
        window.setTimeout(() => {
          setRefreshingEtaId((prev) => (prev === busId ? null : prev));
        }, 340);
        return busId;
      });
    },
    [refreshBusEta]
  );

  const handleLiveLocation = useCallback(
    (id: string) => {
      setSelectedBusIdForNav(id);
      navigate('live-tracking');
    },
    [setSelectedBusIdForNav, navigate]
  );

  const handleGoStudents = useCallback(() => {
    navigate('students');
  }, [navigate]);


  const handleGoTrips = useCallback(() => {
    navigate('trips');
  }, [navigate]);

  const counts = useMemo(
    () => ({
      All: liveBuses.length,
      Online: liveBuses.filter((b) => b.status === 'Online').length,
      Inactive: liveBuses.filter((b) => b.status === 'Inactive').length,
      Offline: liveBuses.filter((b) => b.status === 'Offline').length,
    }),
    [liveBuses]
  );

  const busStatsMap = useMemo(() => {
    const map: Record<string, BusStats> = {};
    const assigned = new Map<string, number>();
    const boarded = new Map<string, number>();
    for (const student of students) for(const bus of student.buses||[]) assigned.set(bus,(assigned.get(bus)??0)+1);
    for (const row of attendance) {
      if (row.date === CURRENT_TRANSIT_DATE && row.status === 'Present (Boarded)') {
        boarded.set(row.bus, (boarded.get(row.bus) ?? 0) + 1);
      }
    }
    const byBus = new Map<string, typeof trips[number]>();
    for (const trip of trips) {
      if (!byBus.has(trip.bus) || trip.status === 'Active') byBus.set(trip.bus, trip);
    }
    for (const bus of buses) {
      const trip = byBus.get(bus.number);
      map[bus.id] = { assigned: assigned.get(bus.number) ?? 0, boarded: boarded.get(bus.number) ?? 0,
        tripType: trip?.type || 'No', conductor: trip?.conductor || 'Unassigned',
        route: trip?.recordedStops ? 'Recorded' : 'Not Recorded' };
    }
    return map;
  }, [buses, students, attendance, trips, conductors]);

  const visibleBuses = useMemo(
    () =>
      statusFilters.length === 0
        ? liveBuses
        : liveBuses.filter((b) => statusFilters.includes(b.status)),
    [liveBuses, statusFilters]
  );

  const toggleStatusFilter = (status: BusStatus) => {
    setStatusFilters((prev) =>
      prev.includes(status) ? prev.filter((s) => s !== status) : [...prev, status]
    );
  };

  const openAddModal = () => {
    setEditingBus(null);
    setFormError('');
    setIsSaving(false);
    setFormState({
      number: '',
      reg: '',
      capacity: 36,
      status: 'Offline',
    });
    setFormOpen(true);
  };

  const openEditModal = useCallback((b: Bus) => {
    setEditingBus(b);
    setFormError('');
    setIsSaving(false);
    setFormState({
      number: b.number,
      reg: b.reg,
      capacity: b.capacity,
      status: b.status,
    });
    setFormOpen(true);
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSaving) return;
    if (!formState.number.trim()) return setFormError('Bus number is required.');
    if (!formState.reg.trim()) return setFormError('Registration number is required.');
    setIsSaving(true);
    const res = await saveBus({
      id: editingBus?.id,
      ...formState,
    });
    if (!res.ok) {
      setIsSaving(false);
      setFormError(res.error || 'Unable to save bus.');
      return;
    }
    setIsSaving(false);
    setFormOpen(false);
  };

  const handleAskDelete = useCallback(
    (b: Bus) => {
      const activeTrip = trips.find((t) => t.bus === b.number && t.status === 'Active');
      setDeleteTarget(b);
      setIsDeleting(false);
      if (activeTrip) {
        setDeleteBlockedReason(
          `${b.number} currently has an active trip (${activeTrip.name}). End the active trip in the Bus App before deleting.`
        );
      } else {
        setDeleteBlockedReason(null);
      }
    },
    [trips]
  );

  const handleConfirmDelete = async () => {
    if (!deleteTarget || isDeleting) return;
    setIsDeleting(true);
    const res = await deleteBus(deleteTarget.id);
    if (!res.ok) {
      setIsDeleting(false);
      setDeleteBlockedReason(res.error || 'Cannot delete bus.');
      return;
    }
    setIsDeleting(false);
    setDeleteTarget(null);
  };

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-7xl w-full mx-auto">
      {/* A. Header */}
      <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">Bus Management</h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">
            Manage your school&apos;s transportation fleet.
          </p>
        </div>
        <button
          type="button"
          onClick={openAddModal}
          className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary self-start sm:self-auto"
        >
          <Plus className="w-4 h-4" aria-hidden="true" />
          <span className="font-label text-label-lg">Add New Bus</span>
        </button>
      </section>

      {/* B. Status Filter Buttons (Multi-Selectable) */}
      <section aria-label="Filter buses by status" className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          aria-pressed={statusFilters.length === 0}
          onClick={() => setStatusFilters([])}
          className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-lg border font-label text-label-md active:scale-[0.97] transition-[background-color,border-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
            statusFilters.length === 0
              ? 'border-primary bg-primary text-on-primary'
              : 'border-outline-variant bg-surface text-on-surface hover:bg-surface-container-low'
          }`}
        >
          <span>All</span>
          <span
            className={`px-1.5 py-0.5 rounded-full text-label-sm tabular-nums ${
              statusFilters.length === 0
                ? 'bg-surface text-primary'
                : 'bg-surface-container text-primary'
            }`}
          >
            {counts.All}
          </span>
        </button>
        {(
          [
            {
              key: 'Online',
              dot: 'bg-success',
              badgeCls: 'bg-success-container text-on-success-container',
            },
            {
              key: 'Inactive',
              dot: 'bg-warning',
              badgeCls: 'bg-warning-container text-on-warning-container',
            },
            {
              key: 'Offline',
              dot: 'bg-offline',
              badgeCls: 'bg-offline-container text-on-offline-container',
            },
          ] as const
        ).map((item) => {
          const isActive = statusFilters.includes(item.key);
          return (
            <button
              key={item.key}
              type="button"
              aria-pressed={isActive}
              onClick={() => toggleStatusFilter(item.key)}
              className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-lg border font-label text-label-md active:scale-[0.97] transition-[background-color,border-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                isActive
                  ? 'border-primary bg-primary text-on-primary'
                  : 'border-outline-variant bg-surface text-on-surface hover:bg-surface-container-low'
              }`}
            >
              <span className={`w-2 h-2 rounded-full ${item.dot}`} />
              <span>{item.key}</span>
              <span
                className={`px-1.5 py-0.5 rounded-full text-label-sm tabular-nums ${
                  isActive ? 'bg-surface text-primary' : item.badgeCls
                }`}
              >
                {counts[item.key]}
              </span>
            </button>
          );
        })}
      </section>

      {/* C. Bus Listing Grid */}
      <section className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,18rem),1fr))] gap-3 items-stretch">
        {visibleBuses.length === 0 ? (
          <div className="col-span-full bg-surface border border-outline-variant rounded-lg p-8 text-center font-body text-body-md text-on-surface-variant">
            No buses match the selected statuses.
          </div>
        ) : (
          visibleBuses.map((b) => (
            <BusCard
              key={b.id}
              bus={b}
              stats={busStatsMap[b.id]}
              etaEnabled={etaEnabled}
              offline={isEffectivelyOffline}
              isRefreshingEta={refreshingEtaId === b.id}
              onGetEta={handleGetEta}
              onLiveLocation={handleLiveLocation}
              onStudents={handleGoStudents}
              onTrips={handleGoTrips}
              onEdit={openEditModal}
              onAskDelete={handleAskDelete}
            />
          ))
        )}
      </section>

      {/* Add / Edit Bus Modal */}
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editingBus ? `Edit ${editingBus.number}` : 'Add New Bus'}
        subtitle="Configure vehicle registration, and seat capacity."
      >
        <form onSubmit={handleSave} className="flex flex-col gap-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="bus-num" className="block font-label text-label-md text-on-surface mb-1">
                Bus Number *
              </label>
              <input
                id="bus-num"
                type="text"
                required
                value={formState.number}
                onChange={(e) => {
                  setFormError('');
                  setFormState((p) => ({ ...p, number: e.target.value }));
                }}
                placeholder="Bus 09"
                className="w-full rounded border border-outline-variant px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
            <div>
              <label htmlFor="bus-reg" className="block font-label text-label-md text-on-surface mb-1">
                Registration Number *
              </label>
              <input
                id="bus-reg"
                type="text"
                required
                value={formState.reg}
                onChange={(e) => {
                  setFormError('');
                  setFormState((p) => ({ ...p, reg: e.target.value }));
                }}
                placeholder="KA-01-SB-9012"
                className="w-full rounded border border-outline-variant px-3 py-2 font-mono text-mono-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
          </div>
          <div>
            <label htmlFor="bus-school" className="block font-label text-label-md text-on-surface mb-1">
              Assigned School
            </label>
            <input
              id="bus-school"
              type="text"
              readOnly
              value={`${schoolProfile.name} (${schoolProfile.displayCode || '—'})`}
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md bg-surface-container-low text-on-surface-variant focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="grid gap-4">
            <div>
              <label htmlFor="bus-cap" className="block font-label text-label-md text-on-surface mb-1">
                Seat Capacity *
              </label>
              <input
                id="bus-cap"
                type="number"
                min={1}
                max={80}
                required
                value={formState.capacity}
                onChange={(e) =>
                  setFormState((p) => ({ ...p, capacity: Number(e.target.value) || 36 }))
                }
                className="w-full rounded border border-outline-variant px-3 py-2 text-body-md tabular-nums focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
          </div>
          {formError && (
            <p role="alert" className="p-2.5 rounded bg-error-container text-on-error-container text-body-sm">
              {formError}
            </p>
          )}
          <div className="flex items-center justify-end gap-2 pt-3 border-t border-outline-variant">
            <button
              type="button"
              onClick={() => setFormOpen(false)}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
            >
              {isSaving && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
              <span>{isSaving ? 'Saving...' : 'Save Bus'}</span>
            </button>
          </div>
        </form>
      </Modal>

      {/* Delete Bus Confirmation */}
      <Modal
        open={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        title={
          deleteBlockedReason
            ? `Cannot Delete ${deleteTarget?.number}`
            : `Delete ${deleteTarget?.number}?`
        }
        maxWidthClass="max-w-md"
        footer={
          <>
            <button
              type="button"
              onClick={() => setDeleteTarget(null)}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              {deleteBlockedReason ? 'Close' : 'Cancel'}
            </button>
            {!deleteBlockedReason && (
              <button
                type="button"
                disabled={isDeleting}
                onClick={handleConfirmDelete}
                className="inline-flex items-center gap-2 px-4 py-2 rounded bg-error text-on-error font-label text-label-lg active:scale-[0.97] transition-[opacity,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
              >
                {isDeleting && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
                <span>{isDeleting ? 'Deleting...' : 'Delete Bus'}</span>
              </button>
            )}
          </>
        }
      >
        {deleteTarget && (
          <p className="font-body text-body-md text-on-surface-variant">
            {deleteBlockedReason
              ? deleteBlockedReason
              : `Are you sure you want to remove ${deleteTarget.number} (${deleteTarget.reg}) from the fleet? Any assigned students will become Unassigned.`}
          </p>
        )}
      </Modal>
    </div>
  );
};
