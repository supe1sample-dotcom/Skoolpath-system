import React, { useState } from 'react';
import { ExportEntity, ExportModal } from '../components/ExportModal';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { useTransit } from '../store/TransitContext';
import { ImportEntity, importModules } from '../utils/importPreview';
import { ImportExportExcelPage, TemplateButton } from './ImportExportExcelPage';

const descriptions = {
  students: 'Roster, assigned trips, stops and guardian contacts',
  buses: 'Vehicle numbers, registration and capacity',
  conductors: 'Conductor profiles and optional trip assignments',
  fleetManagers: 'Manager accounts and confirmed mobile numbers',
  attendance: 'Daily pickup and drop logs',
  trips: 'Trip templates by bus, conductor and direction',
};

export const ImportExportCentrePage: React.FC = () => {
  const context = useTransit();
  const [portal, setPortal] = useState<ImportEntity | null>(null);
  const [report, setReport] = useState<ExportEntity | null>(null);
  const enabled = (permission: string) =>
    isFeaturePermissionActive(context.featurePolicies, 'schoolDashboard', permission, 'schoolDashboard');

  if (portal) return <ImportExportExcelPage entity={portal} onBack={() => setPortal(null)} />;

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-6xl w-full mx-auto">
      <div>
        <h1 className="font-headline text-headline-lg text-on-surface">Import &amp; Export Centre</h1>
        <p className="font-body text-body-md text-on-surface-variant mt-1">
          Download a template, preview your spreadsheet or export a filtered report.
        </p>
      </div>
      <section className="bg-surface border border-outline-variant rounded-lg overflow-hidden">
        <div className="overflow-auto max-h-[65vh]">
          <table className="w-full text-left border-collapse min-w-[700px]">
            <thead className="sticky top-0 z-10 bg-surface-container-low border-b border-outline-variant">
              <tr>
                {['Data Module', 'Records', 'Import (Excel / CSV)', 'Export (Excel / CSV)'].map(label =>
                  <th key={label} className="px-gutter-lg py-3.5 font-label text-label-md text-on-surface-variant">{label}</th>
                )}
              </tr>
            </thead>
            <tbody className="divide-y divide-outline-variant">
              {(Object.keys(descriptions) as ExportEntity[]).map(key => {
                const attendance = key === 'attendance';
                const label = attendance ? 'Attendance' : importModules[key].label;
                const access = enabled(attendance ? 'attendanceMonitoring' : importModules[key].permission);
                return (
                  <tr key={key} className="table-row-hover hover:bg-surface-container-low transition-colors">
                    <td className="px-gutter-lg py-4">
                      <p className="font-title text-title-sm">{label}</p>
                      <p className="text-body-sm text-on-surface-variant">{descriptions[key]}</p>
                    </td>
                    <td className="px-gutter-lg py-4 font-mono text-mono-sm tabular-nums">{access ? context[key].length : '—'}</td>
                    <td className="px-gutter-lg py-4">
                      {attendance ? <span className="text-body-sm text-on-surface-variant">Synced from Bus App</span> :
                        <div className="flex items-center gap-2">
                          <button type="button" disabled={!access} aria-label={'Import ' + label} onClick={() => setPortal(key)}
                            className="px-3 py-1.5 rounded bg-primary text-on-primary hover:bg-primary-navy font-label text-label-md disabled:opacity-50">
                            Import
                          </button>
                          <TemplateButton entity={key} />
                        </div>}
                    </td>
                    <td className="px-gutter-lg py-4">
                      <button type="button" disabled={!access || !enabled('reports')} aria-label={'Export ' + label}
                        onClick={() => setReport(key)}
                        className="px-3 py-1.5 rounded bg-secondary text-on-secondary hover:opacity-90 font-label text-label-md disabled:opacity-50">
                        Export Excel/CSV
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>
      <ExportModal open={Boolean(report)} entity={report} onClose={() => setReport(null)} />
    </div>
  );
};
