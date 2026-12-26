import {TripRecords} from '../components/TransportSettings';
import React, { useCallback, useMemo, useState } from 'react';
import { Info, Loader2, Pencil, Plus, Route } from 'lucide-react';
import { Modal } from '../components/Modal';
import { FleetMap } from '../components/FleetMap';
import { MultiSelect } from '../components/MultiSelect';
import { useTransit } from '../store/TransitContext';
import { Trip, TripStatus, TripType } from '../types/transit';

const BUS_CIRCLE_STYLES: Record<string, string> = {
  '':
    'bg-blue-100 text-blue-800 border border-blue-300 dark:bg-blue-950 dark:text-blue-200 dark:border-blue-700',
  'Bus 02':
    'bg-teal-100 text-teal-800 border border-teal-300 dark:bg-teal-950 dark:text-teal-200 dark:border-teal-700',
  'Bus 03':
    'bg-emerald-100 text-emerald-800 border border-emerald-300 dark:bg-emerald-950 dark:text-emerald-200 dark:border-emerald-700',
  'Bus 04':
    'bg-violet-100 text-violet-800 border border-violet-300 dark:bg-violet-950 dark:text-violet-200 dark:border-violet-700',
  'Bus 05':
    'bg-amber-100 text-amber-800 border border-amber-300 dark:bg-amber-950 dark:text-amber-200 dark:border-amber-700',
  'Bus 06':
    'bg-indigo-100 text-indigo-800 border border-indigo-300 dark:bg-indigo-950 dark:text-indigo-200 dark:border-indigo-700',
  'Bus 07':
    'bg-orange-100 text-orange-800 border border-orange-300 dark:bg-orange-950 dark:text-orange-200 dark:border-orange-700',
  'Bus 08':
    'bg-rose-100 text-rose-800 border border-rose-300 dark:bg-rose-950 dark:text-rose-200 dark:border-rose-700',
};

interface TripRowProps {
  trip: Trip;
  onEdit: (trip: Trip) => void;
  onViewMap: (id:string) => void;
}

const TripRow = React.memo<TripRowProps>(({ trip: t, onEdit, onViewMap }) => {
  const busNum = t.bus.replace(/\D+/g, '') || t.bus;
  const circleCls =
    BUS_CIRCLE_STYLES[t.bus] ||
    'bg-surface-container text-on-surface border border-outline-variant';
  const badgeCls =
    t.status === 'Active'
      ? 'bg-success-container text-on-success-container'
      : 'bg-offline-container text-on-offline-container';

  return (
    <tr className="table-row-hover hover:bg-surface-container-low transition-colors">
      <td className="px-4 py-3">
        <span
          title={t.bus}
          className={`w-8 h-8 rounded-full inline-flex items-center justify-center font-label text-label-md font-semibold tabular-nums ${circleCls}`}
        >
          {busNum}
        </span>
      </td>
      <td className="px-4 py-3 font-mono text-mono-sm tabular-nums whitespace-nowrap">{t.displayCode || '—'}</td>
      <td className="px-4 py-3 font-title text-title-sm text-on-surface">{t.name}</td>
      <td className="px-4 py-3 text-on-surface">{t.type}</td>
      <td className="px-4 py-3">{t.recordedStops ? <details>
        <summary>Recorded ({t.recordedStops.length})</summary>
        {t.recordedStops.map((s,i)=><div key={i}>{i+1}. {s}</div>)}
        <button type="button" className="min-h-11 text-primary underline" onClick={()=>onViewMap(t.id)}>View map</button>
      </details> : 'Not Recorded'}</td>
      <td className="px-4 py-3 text-on-surface">{t.conductor}</td>
      <td className="px-4 py-3">
        <span
          className={`px-2.5 py-0.5 rounded-full font-label text-label-md whitespace-nowrap ${badgeCls}`}
        >
          {t.status}
        </span>
      </td>
      <td className="px-4 py-3 text-right whitespace-nowrap">
        <div className="inline-flex items-center justify-end gap-1">
          <button
            type="button"
            onClick={() => onEdit(t)}
            title="Edit Trip"
            aria-label={`Edit ${t.name}`}
            className="min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 inline-flex items-center justify-center p-2 rounded text-on-surface-variant hover:bg-surface-container hover:text-primary active:scale-[0.97] transition-[background-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <Pencil className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>
      </td>
    </tr>
  );
});
TripRow.displayName = 'TripRow';

export const TripsPage: React.FC = () => {
  const {
    raw,
    trips,
    buses,
    conductors,
    saveTrip,
    navigate,
    addToast,
  } = useTransit();

  const [tabFilters, setTabFilters] = useState<TripStatus[]>([]);
  const [previewId,setPreviewId]=useState<string|null>(null);
  const preview=previewId && raw?.trip_templates?.find((t:any)=>t.id===previewId && t.is_active && t.route_recorded);
  const [busFilters, setBusFilters] = useState<string[]>([]);
  const [typeFilters, setTypeFilters] = useState<string[]>([]);
  const [conductorFilters, setConductorFilters] = useState<string[]>([]);

  // Add / Edit Modal
  const [modalOpen, setModalOpen] = useState(false);
  const [editingTrip, setEditingTrip] = useState<Trip | null>(null);
  const [formState, setFormState] = useState({
    name: '',
    type: 'Pickup' as TripType,
    status: 'Inactive' as TripStatus,
    bus: buses[0]?.number || '',
    conductor:'', conductorId:'',
    route: '',
    scheduledTime: '',
    date: '',
  });
  const [formError, setFormError] = useState('');
  const [isSaving, setIsSaving] = useState(false);

  const filteredTrips = useMemo(() => {
    return trips.filter(
      (t) =>
        (tabFilters.length === 0 || tabFilters.includes(t.status)) &&
        (busFilters.length === 0 || busFilters.includes(t.bus)) &&
        (typeFilters.length === 0 || typeFilters.includes(t.type)) &&
        (conductorFilters.length === 0 || conductorFilters.includes(t.conductor))
    );
  }, [trips, tabFilters, busFilters, typeFilters, conductorFilters]);

  const toggleTab = (status: TripStatus) => {
    setTabFilters((prev) =>
      prev.includes(status) ? prev.filter((s) => s !== status) : [...prev, status]
    );
  };

  const resetFilters = () => {
    setBusFilters([]);
    setTypeFilters([]);
    setConductorFilters([]);
    setTabFilters([]);
    addToast('Trip filters reset', 'info');
  };

  const openAddModal = () => {
    setEditingTrip(null);
    setFormError('');
    setIsSaving(false);
    setFormState({
      name: '',
      type: 'Pickup',
      status: 'Inactive',
      bus: buses[0]?.number || '',
      conductor:'', conductorId:'',
      route: '',
      scheduledTime: '',
      date: '',
    });
    setModalOpen(true);
  };

  const openEditModal = useCallback((t: Trip) => {
    setEditingTrip(t);
    setFormError('');
    setIsSaving(false);
    setFormState({
      name: t.name,
      type: t.type,
      status: t.status,
      bus: t.bus,
      conductor:t.conductor, conductorId:t.conductorId||'',
      route: t.route,
      scheduledTime: t.scheduledTime,
      date: t.date,
    });
    setModalOpen(true);
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSaving) return;
    if (!formState.name.trim()) return setFormError('Trip name is required.');
    if (!formState.bus) return setFormError('Select a bus before saving a trip.');
    setIsSaving(true);
    const res = await saveTrip({
      id: editingTrip?.id,
      ...formState,
    });
    if (!res.ok) {
      setIsSaving(false);
      setFormError(res.error || 'Unable to save trip.');
      return;
    }
    setIsSaving(false);
    setModalOpen(false);
  };


  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-7xl w-full mx-auto">
      {/* Header */}
      <TripRecords/>
      <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">Trip Management</h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">
            Schedule and monitor pickup/drop trips, routes, bus &amp; conductor assignments.
          </p>
        </div>
        <button
          type="button"
          onClick={openAddModal}
          className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary self-start sm:self-auto"
        >
          <Plus className="w-4 h-4" aria-hidden="true" />
          <span>Add Trip</span>
        </button>
      </section>

      {/* Bus App Execution Policy Note */}
      <div className="px-4 py-3 rounded-lg bg-primary-container/60 border border-primary/20 flex items-center gap-3 text-body-sm text-on-primary-container">
        <Info className="w-4 h-4 text-primary shrink-0" aria-hidden="true" />
        <span>
          Trip start and end execution are controlled exclusively by the Conductor Bus App. Only one
          Active trip per bus is permitted at any time.
        </span>
      </div>

      {/* Status Tabs (Active / Inactive multi-selectable) */}
      <div className="flex flex-wrap items-center gap-2 border-b border-outline-variant pb-3">
        <button
          type="button"
          onClick={() => setTabFilters([])}
          aria-pressed={tabFilters.length === 0}
          className={`px-3.5 py-2 rounded font-label text-label-md active:scale-[0.97] transition-[background-color,border-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
            tabFilters.length === 0
              ? 'bg-primary text-on-primary'
              : 'bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low hover:border-outline'
          }`}
        >
          All Trips
        </button>
        {(['Active', 'Inactive'] as const).map((status) => {
          const active = tabFilters.includes(status);
          return (
            <button
              key={status}
              type="button"
              onClick={() => toggleTab(status)}
              aria-pressed={active}
              className={`px-3.5 py-2 rounded font-label text-label-md active:scale-[0.97] transition-[background-color,border-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                active
                  ? 'bg-primary text-on-primary'
                  : 'bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low hover:border-outline'
              }`}
            >
              {status}
            </button>
          );
        })}
      </div>

      {/* Filters (No Trip Status dropdown; multi-select Bus, Type, Conductor) */}
      <section className="bg-surface border border-outline-variant rounded-lg p-gutter-md grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
        <div>
          <label
            htmlFor="trip-filter-bus"
            className="block font-label text-label-md text-on-surface-variant mb-1"
          >
            Bus
          </label>
          <MultiSelect
            id="trip-filter-bus"
            options={buses.map((b) => b.number)}
            selected={busFilters}
            onChange={setBusFilters}
            placeholder="All Buses"
          />
        </div>
        <div>
          <label
            htmlFor="trip-filter-type"
            className="block font-label text-label-md text-on-surface-variant mb-1"
          >
            Type
          </label>
          <MultiSelect
            id="trip-filter-type"
            options={['Pickup', 'Drop']}
            selected={typeFilters}
            onChange={setTypeFilters}
            placeholder="All Types"
          />
        </div>
        <div>
          <label
            htmlFor="trip-filter-conductor"
            className="block font-label text-label-md text-on-surface-variant mb-1"
          >
            Conductor
          </label>
          <MultiSelect
            id="trip-filter-conductor"
            options={conductors.map((c) => c.name)}
            selected={conductorFilters}
            onChange={setConductorFilters}
            placeholder="All Conductors"
          />
        </div>
        <button
          type="button"
          onClick={resetFilters}
          className="px-3.5 py-2 rounded border border-outline-variant bg-surface hover:bg-surface-container-low hover:border-outline font-label text-label-md text-on-surface active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
        >
          Reset Filters
        </button>
      </section>

      {/* Trips Table */}
      <section className="bg-surface border border-outline-variant rounded-lg overflow-hidden">
        <div className="overflow-auto max-h-[65vh]">
          <table className="w-full text-left border-collapse min-w-[860px]">
            <thead className="sticky top-0 z-10 bg-surface-container-low border-b border-outline-variant shadow-[inset_0_-1px_0_var(--color-outline-variant)]">
              <tr>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">Bus</th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">
                  Trip ID
                </th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">
                  Trip Name
                </th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">Type</th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">
                  Route
                </th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">
                  Conductor
                </th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant">
                  Status
                </th>
                <th className="px-4 py-3 font-label text-label-md text-on-surface-variant text-right">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-outline-variant text-body-sm">
              {filteredTrips.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-on-surface-variant">
                    No trips match the selected filters.
                  </td>
                </tr>
              ) : (
                filteredTrips.map((t) => (
                  <TripRow
                    key={t.id}
                    trip={t}
                      onViewMap={setPreviewId}
                    onEdit={openEditModal}
                  />
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>

      {preview?.route_id && <Modal open title={preview.trip_name} onClose={()=>setPreviewId(null)}>
        <div className="relative h-[min(60vh,32rem)] min-h-60 overflow-hidden rounded-lg">
          <FleetMap routeId={preview.route_id}/>
        </div>
      </Modal>}
      {/* Add / Edit Trip Modal */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingTrip ? `Edit ${editingTrip.displayCode || editingTrip.name}` : 'Add New Trip'}
        subtitle="Configure trip assignment. Live start/end is executed on the Bus App."
        maxWidthClass="max-w-lg"
      >
        <form onSubmit={handleSave} className="flex flex-col gap-4">
          <div>
            <label className="block font-label text-label-md text-on-surface mb-1">
              Trip Name *
            </label>
            <input
              type="text"
              required
              value={formState.name}
              onChange={(e) => setFormState((p) => ({ ...p, name: e.target.value }))}
              placeholder="Afternoon Drop #1"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                Trip Type *
              </label>
              <select
                value={formState.type}
                onChange={(e) =>
                  setFormState((p) => ({ ...p, type: e.target.value as TripType }))
                }
                className="w-full rounded border border-outline-variant px-3 py-2 bg-surface text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <option value="Pickup">Pickup</option>
                <option value="Drop">Drop</option>
              </select>
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                Status
              </label>
              <select
                disabled title="Determined by an active session" value={formState.status}
                onChange={(e) =>
                  setFormState((p) => ({ ...p, status: e.target.value as TripStatus }))
                }
                className="w-full rounded border border-outline-variant px-3 py-2 bg-surface text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <option value="Active">Active</option>
                <option value="Inactive">Inactive</option>
              </select>
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                Assign Bus *
              </label>
              <select
                value={formState.bus}
                onChange={(e) => setFormState((p) => ({ ...p, bus: e.target.value }))}
                className="w-full rounded border border-outline-variant px-3 py-2 bg-surface text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                {buses.map((b) => (
                  <option key={b.id} value={b.number}>
                    {b.number}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                Assign Conductor
              </label>
              <select
                value={formState.conductorId}
                onChange={(e) => setFormState((p) => ({ ...p, conductorId: e.target.value }))}
                className="w-full rounded border border-outline-variant px-3 py-2 bg-surface text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <option value="">Unassigned</option>
                {conductors.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.displayCode} {c.name}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {editingTrip && <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                Scheduled Time
              </label>
              <input
                type="time" required={!!editingTrip.scheduledTime}
                value={formState.scheduledTime}
                onChange={(e) =>
                  setFormState((p) => ({ ...p, scheduledTime: e.target.value }))
                }
                placeholder="15:30"
                className="w-full rounded border border-outline-variant px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
            <div>
              <label className="block font-label text-label-md text-on-surface mb-1">
                School date · recurring template
              </label>
              <input
                type="date" readOnly
                value={formState.date}
                onChange={(e) => setFormState((p) => ({ ...p, date: e.target.value }))}
                className="w-full rounded border border-outline-variant px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
          </div>}
          {formError && (
            <p role="alert" className="p-2.5 rounded bg-error-container text-on-error-container text-body-sm">
              {formError}
            </p>
          )}
          <div className="flex items-center justify-end gap-2 pt-3 border-t border-outline-variant">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg text-on-surface hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
            >
              {isSaving && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
              <span>{isSaving ? 'Saving...' : editingTrip ? 'Save Trip' : 'Create Trip'}</span>
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
