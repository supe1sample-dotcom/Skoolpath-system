import { FleetMap } from '../components/FleetMap';
import React, { useEffect, useMemo, useState } from 'react';
import {
  Bus as BusIcon,
  Maximize2,
  Minimize2,
  Radio,
  RefreshCw,
} from 'lucide-react';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { mergeBusTelemetry, useBusTelemetry } from '../store/TelemetryContext';
import { schoolEtaLabel } from '../store/backend';
import { busMarkerColor } from '../components/busMarkerColor';
import { CURRENT_TRANSIT_DATE, useTransit } from '../store/TransitContext';

export const LiveTrackingPage: React.FC = () => {
  const {
    buses,
    trips,
    students,
    attendance,
    raw,
    isEffectivelyOffline,
    featurePolicies,
    selectedBusIdForNav,
    setSelectedBusIdForNav,
    navigate,
  } = useTransit();
  const { telemetryMap, refreshBusPositions } = useBusTelemetry();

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

  const [selectedBusId, setSelectedBusId] = useState<string>(() => {
    return selectedBusIdForNav || buses[0]?.id || '';
  });
  const [focusRequest,requestFocus]=useState(0);
  const selectBus=React.useCallback((id:string)=>{
    setSelectedBusId(id);
    requestFocus(n=>n+1);
  },[]);

  const [isFullscreen, setIsFullscreen] = useState<boolean>(false);
  const [isRefreshing, setIsRefreshing] = useState<boolean>(false);

  useEffect(() => {
    if (!isFullscreen) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsFullscreen(false);
    };
    document.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = prevOverflow;
      document.removeEventListener('keydown', onKey);
    };
  }, [isFullscreen]);

  const handleRefreshLocation = () => {
    if (isRefreshing) return;
    setIsRefreshing(true);
    refreshBusPositions();
    window.setTimeout(() => setIsRefreshing(false), 360);
  };

  useEffect(() => {
    if (selectedBusIdForNav) {
      selectBus(selectedBusIdForNav);

      setSelectedBusIdForNav(null);
    }
  }, [selectedBusIdForNav, selectBus, setSelectedBusIdForNav]);

  const selectedBus = liveBuses.find((b) => b.id === selectedBusId) || liveBuses[0];


  const getBusDetails = (busId: string) => {
    const b = liveBuses.find((x) => x.id === busId);
    if (!b) return null;
    const activeTrip = trips.find((t) => t.bus === b.number && t.status === 'Active');
    const fallbackTrip = trips.find((t) => t.bus === b.number);
    const trip = activeTrip || fallbackTrip;
    const assigned = students.filter((s) => s.bus === b.number).length;
    const boarded = attendance.filter(
      (a) =>
        a.date === CURRENT_TRANSIT_DATE &&
        a.bus === b.number &&
        a.status === 'Present (Boarded)'
    ).length;
    return {
      bus: b,
      tripName: trip?.name || 'Unassigned Route',
      tripType: trip?.type || 'Pickup',
      assigned,
      boarded,
      eta: !etaEnabled
        ? 'Disabled by Policy'
        : schoolEtaLabel(b,isEffectivelyOffline),
    };
  };

  const selectedInfo = selectedBus ? getBusDetails(selectedBus.id) : null;
  const fix = raw?.liveFleet?.find((row:any)=>row.id===selectedBus?.id);
  const liveFix=!isEffectivelyOffline && fix?.tracking_available && fix.connection_status==='online';

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-gutter-md max-w-7xl w-full mx-auto">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">Live Fleet Tracking</h1>
          <p className="font-body text-body-md text-on-surface-variant">
            Monitor active bus positions, route paths, and school ETAs.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-2 border rounded px-3 py-2 text-label-md"><Radio size={16}/> {isEffectivelyOffline ? 0 : liveBuses.filter(b=>b.status==='Online' && Number.isFinite(b.x)).length} fresh GPS positions</span>
          <button
            type="button"
            onClick={handleRefreshLocation}
            disabled={isRefreshing}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg text-on-surface hover:bg-surface-container-low hover:border-outline active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-70"
          >
            <RefreshCw
              className={`w-4 h-4 text-primary ${isRefreshing ? 'animate-spin' : ''}`}
              aria-hidden="true"
            />
            <span>Refresh Location</span>
          </button>
        </div>
      </div>

      {/* 70% Map + 30% Info Panel & Bus List */}
      <div className="grid grid-cols-1 lg:grid-cols-10 gap-gutter-md items-stretch">
        {/* Map Section (~70%) */}
        <section
          className={`lg:col-span-7 bg-surface border border-outline-variant rounded-lg overflow-hidden flex flex-col min-h-[540px] ${
            isFullscreen ? 'fixed inset-4 z-50 shadow-2xl' : ''
          }`}
        >
          <div className="relative flex-1 bg-surface-container-low overflow-hidden select-none">
            <FleetMap selected={selectedBus?.id} onSelect={selectBus} focusRequest={focusRequest} />
            <div className="absolute bottom-9 right-2 bg-surface rounded">
              <button
                type="button"
                onClick={() => setIsFullscreen((v) => !v)}
                aria-label={isFullscreen ? 'Exit full-screen mode' : 'Full-screen mode'}
                aria-pressed={isFullscreen}
                title={isFullscreen ? 'Exit full-screen' : 'Full-screen'}
                className="min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 inline-flex items-center justify-center p-2 rounded hover:bg-surface-container text-on-surface active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                {isFullscreen ? (
                  <Minimize2 className="w-4 h-4" aria-hidden="true" />
                ) : (
                  <Maximize2 className="w-4 h-4" aria-hidden="true" />
                )}
              </button>
            </div>


          </div>
        </section>

        {/* Bus Information Panel & Bus List (~30%) */}
        <aside className="lg:col-span-3 flex flex-col gap-gutter-md">
          {/* Selected Bus Info Panel */}
          {selectedInfo && (
            <section className="bg-surface border border-outline-variant rounded-lg p-gutter-md flex flex-col gap-3">
              <div className="flex items-start justify-between border-b border-outline-variant pb-2">
                <div>
                  <h2 className="font-title text-title-md text-on-surface">
                    {selectedInfo.bus.number}
                  </h2>
                  <p className="font-mono text-mono-sm text-on-surface-variant">
                    {selectedInfo.bus.reg}
                  </p>
                </div>
                <span
                  className={`inline-flex items-center px-2.5 py-0.5 rounded-full font-label text-label-md ${
                    selectedInfo.bus.status === 'Online'
                      ? 'bg-success-container text-on-success-container'
                      : selectedInfo.bus.status === 'Inactive'
                        ? 'bg-warning-container text-on-warning-container'
                        : 'bg-offline-container text-on-offline-container'
                  }`}
                >
                  {isEffectivelyOffline ? 'Last known' : selectedInfo.bus.status}
                </span>
              </div>

              <div className="grid grid-cols-2 gap-2.5 text-body-sm">
                <div>
                  <span className="text-on-surface-variant block">Current Trip</span>
                  <strong className="text-on-surface">{selectedInfo.tripName}</strong>
                </div>
                <div>
                  <span className="text-on-surface-variant block">Trip Type</span>
                  <strong className="text-on-surface">{selectedInfo.tripType}</strong>
                </div>
                <div>
                  <span className="text-on-surface-variant block">ETA to School</span>
                  <strong className="text-primary tabular-nums">{selectedInfo.eta}</strong>
                </div>
                <div>
                  <span className="text-on-surface-variant block">Boarded</span>
                  <strong className="text-on-surface tabular-nums">
                    {selectedInfo.boarded} / {selectedInfo.assigned}
                  </strong>
                </div>
                <div className="col-span-2">
                  <span className="text-on-surface-variant block">{liveFix ? 'Current location' : 'Last known location'}</span>
                  <strong className="text-on-surface">{selectedInfo.bus.location}</strong>
                </div>
                <div className="col-span-2">
                  <span className="text-on-surface-variant block">Last GPS update</span>
                  <strong className="text-on-surface tabular-nums">
                    {selectedInfo.bus.lastPing}
                  </strong>
                </div>
                {liveFix && <>
                  {Number.isFinite(fix.speed_kmh) && <div>Speed <strong>{Math.round(fix.speed_kmh)} km/h</strong></div>}
                  {Number.isFinite(fix.heading) && <div>Heading <strong>{Math.round(fix.heading)}°</strong></div>}
                  {Number.isFinite(fix.accuracy_meters) && <div>Accuracy <strong>±{Math.round(fix.accuracy_meters)} m</strong></div>}
                </>}
              </div>

              <div className="pt-2 border-t border-outline-variant flex items-center justify-between gap-2">
                <button
                  type="button"
                  onClick={() => navigate('attendance')}
                  className="font-label text-label-md text-primary hover:underline"
                >
                  View Boarding Log
                </button>
              </div>
            </section>
          )}

          {/* Bus List Panel */}
          <section className="bg-surface border border-outline-variant rounded-lg overflow-hidden flex-1 flex flex-col">
            <div className="px-gutter-md py-3 border-b border-outline-variant bg-surface-container-low flex items-center justify-between">
              <h2 className="font-title text-title-sm text-on-surface">Fleet List</h2>
              <span className="font-label text-label-sm text-on-surface-variant">Select a bus</span>
            </div>
            <div className="p-gutter-md grid grid-cols-5 gap-2.5 place-items-center flex-1 content-start">
              {liveBuses.map((b) => {
                const num = b.number.replace(/^Bus\s+/i, '');
                const isSelected = b.id === selectedBus?.id;
                const isOnline = b.status === 'Online';
                const isInactive = b.status === 'Inactive';
                const dot = isOnline ? 'bg-success' : isInactive ? 'bg-warning' : 'bg-offline';
                const circleCls = isSelected ? 'ring-4 ring-primary/30 ring-offset-2 ring-offset-surface shadow-sm' : 'hover:brightness-110';

                return (
                  <button
                    key={b.id}
                    type="button"
                    onClick={() => selectBus(b.id)}
                    title={`${b.number} (${b.status})`}
                    aria-label={`${b.number} (${b.status})`}
                    aria-pressed={isSelected}
                    style={{ backgroundColor: busMarkerColor(b.number) }}
                    className={`relative w-11 h-11 rounded-full text-white flex items-center justify-center font-title text-title-sm tabular-nums active:scale-[0.97] transition-[background-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${circleCls}`}
                  >
                    <span className="truncate px-1">{num}</span>
                    <span
                      className={`absolute top-0 right-0 w-3 h-3 rounded-full border-2 border-surface ${dot}`}
                    />
                  </button>
                );
              })}
            </div>
          </section>
        </aside>
      </div>
    </div>
  );
};
