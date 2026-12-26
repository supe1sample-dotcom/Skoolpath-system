import React, { useEffect, useMemo, useRef, useState } from 'react';
import { ArrowLeft, Download, FileSpreadsheet, Loader2 } from 'lucide-react';
import { ExportModal } from '../components/ExportModal';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { useTransit } from '../store/TransitContext';
import { submitSpreadsheet } from '../store/spreadsheetImport';
import { parseSpreadsheetFile, exportRowsToExcel } from '../utils/excel';
import { ImportEntity, importModules, mapSpreadsheet, previewImport } from '../utils/importPreview';

const outline = 'inline-flex items-center justify-center gap-2 px-3 py-1.5 rounded bg-surface border border-outline-variant hover:bg-surface-container-low font-label text-label-md disabled:opacity-50';
const pageSize = 50;

export function TemplateButton({entity}: {entity: ImportEntity}) {
  const { addToast } = useTransit();
  const [busy, setBusy] = useState(false);
  const config = importModules[entity];
  async function download() {
    setBusy(true);
    try {
      const blank = Object.fromEntries(config.columns.map(column => [column, '']));
      await exportRowsToExcel(entity + '_import_template.xlsx', config.label, [blank]);
    } catch {
      addToast('Could not download the ' + config.label + ' template.', 'error');
    } finally {
      setBusy(false);
    }
  }
  return (
    <button type="button" disabled={busy} onClick={download} className={outline} aria-label={'Download ' + config.label + ' template'}>
      {busy ? <Loader2 size={15} className="animate-spin" /> : <Download size={15} />} Template
    </button>
  );
}

type Props = { entity?: ImportEntity; onBack?: () => void };
export const ImportExportExcelPage: React.FC<Props> = ({entity = 'students', onBack}) => {
  const context = useTransit();
  const { featurePolicies, raw, commit, navigate, addToast } = context;
  const config = importModules[entity];
  const enabled = (permission: string) =>
    isFeaturePermissionActive(featurePolicies, 'schoolDashboard', permission, 'schoolDashboard');
  const back = onBack ?? (() => navigate('students'));
  const [fileName, setFileName] = useState('');
  const [rows, setRows] = useState<ReturnType<typeof mapSpreadsheet>>([]);
  const [page, setPage] = useState(0);
  const [confirmed, setConfirmed] = useState(false);
  const [exportOpen, setExportOpen] = useState(false);
  const [parsing, setParsing] = useState(false);
  const [progress, setProgress] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const active = useRef<AbortController | null>(null);
  useEffect(() => () => active.current?.abort(), []);
  const busy = parsing || progress !== null;
  const preview = useMemo(() => rows.length && raw ? previewImport(entity, rows, raw) : [],
    [entity, rows, raw]);
  const ready = preview.filter(row => !row.problem);
  const invalidCount = preview.length - ready.length;
  const needsConfirmation = entity === 'fleetManagers' && !confirmed;
  const canImport = !!ready.length && !busy && !needsConfirmation && enabled(config.permission);

  async function read(file?: File) {
    if (!file || busy) return;
    setRows([]);
    setPage(0);
    setConfirmed(false);
    setError('');
    setNotice('');
    setFileName(file.name);
    setParsing(true);
    try {
      const source = await parseSpreadsheetFile(file).catch(() => { throw Error('Could not read the spreadsheet. Check the file format.'); });
      setRows(mapSpreadsheet(entity, source));
    } catch (err) {
      setError((err as Error).message || 'Could not read the spreadsheet. Check the file and headers.');
    } finally {
      setParsing(false);
    }
  }

  async function confirm() {
    if (!canImport || active.current) return;
    const controller = new AbortController();
    active.current = controller;
    let done = 0;
    setProgress(0);
    setError('');
    const result = await commit(async current => {
      if (current !== raw) throw Error('School records changed. Review the updated preview.');
      await submitSpreadsheet(entity, ready, count => {
        done = count;
        setProgress(count);
      }, controller.signal);
    });
    active.current = null;
    if (controller.signal.aborted) return;
    setProgress(null);
    setPage(0);
    setConfirmed(false);
    const completed = new Set(ready.slice(0, done).map(row => row.number));
    setRows(previous => previous.filter(row => !completed.has(row.number)));
    const summary = done + ' of ' + ready.length + ' records imported.';
    if (!result.ok) {
      const next = ready[done]?.number;
      const location = entity === 'students' ? 'the batch starting at row ' : 'row ';
      setError(summary + (next ? ' Check ' + location + next + '. ' : ' ') +
        (result.error || 'Check saved records before retrying.'));
      return;
    }
    setNotice(summary + (invalidCount ? ' Review the remaining rows and upload a corrected file.' : ''));
    addToast(summary);
    if (!invalidCount) back();
  }

  if (!enabled(config.permission)) return (
    <div className="p-gutter-lg space-y-4">
      <p>{config.label} management is disabled for this school.</p>
      <button className={outline} onClick={back}>Go back</button>
    </div>
  );

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-6xl w-full mx-auto">
      <div className="flex items-center gap-3">
        <button type="button" className={outline} disabled={busy} onClick={back} aria-label="Go back"><ArrowLeft size={18}/></button>
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">{config.label} Import &amp; Export</h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">{config.instructions}</p>
          {config.columns.some(column => column === 'Password') && <p className="text-body-sm">Use literal text (4–12 characters, no surrounding spaces). Keep the original workbook secure because it contains passwords.</p>}
        </div>
      </div>
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-gutter-md items-start">
        <section className="lg:col-span-2 min-w-0 bg-surface border border-outline-variant rounded-lg p-gutter-lg flex flex-col gap-gutter-md">
          <div className="flex flex-wrap justify-between gap-2">
            <h2 className="font-headline text-headline-md">Import {config.label}</h2>
            <TemplateButton entity={entity} />
          </div>
          <label className="border-2 border-dashed border-outline rounded-lg p-6 text-center cursor-pointer hover:border-primary bg-surface-container-low focus-within:ring-2 focus-within:ring-primary"
            onDragOver={e => e.preventDefault()} onDrop={e => {e.preventDefault(); void read(e.dataTransfer.files[0]);}}>
            {parsing ? <Loader2 className="w-10 h-10 text-primary mx-auto mb-3 animate-spin" /> :
              <FileSpreadsheet className="w-10 h-10 text-primary mx-auto mb-3" />}
            <span className="block font-title text-title-sm">{parsing ? 'Reading spreadsheet…' : 'Select or drop an Excel or CSV file'}</span>
            <span className="block text-body-sm text-on-surface-variant mt-1 break-all">{fileName || '.xlsx, .xls or .csv'}</span>
            <input type="file" accept=".xlsx,.xls,.csv" disabled={busy} className="sr-only"
              onChange={e => {void read(e.target.files?.[0]); e.target.value = '';}} />
          </label>
          {notice && <p role="status" className="text-body-sm">{notice}</p>}
          {error && <p role="alert" className="text-body-sm text-error">{error}</p>}
          <div className="border border-outline-variant rounded-lg overflow-hidden">
            <div className="px-4 py-3 bg-surface-container-low border-b border-outline-variant flex flex-wrap items-center justify-between gap-2">
              <span className="font-title text-title-sm">Import Preview</span>
              <span aria-live="polite" className="font-label text-label-md">
                {preview.length} rows · {ready.filter(row => !row.incomplete).length} ready · {ready.filter(row => row.incomplete).length} incomplete · {invalidCount} invalid
              </span>
            </div>
            <div className="overflow-auto max-h-80">
              <table className="w-full text-left border-collapse text-body-sm whitespace-nowrap">
                <thead className="sticky top-0 bg-surface-container-low border-b border-outline-variant">
                  <tr>
                    {['Row', 'Validation', ...config.columns].map(label =>
                      <th className="px-3 py-2.5 font-label text-label-md text-on-surface-variant" key={label}>{label}</th>)}
                  </tr>
                </thead>
                <tbody className="divide-y divide-outline-variant">
                  {preview.slice(page * pageSize, (page + 1) * pageSize).map(row =>
                    <tr key={row.number} className={row.problem ? 'bg-error-container/30' : 'hover:bg-surface-container-low'}>
                      <td className="px-3 py-2.5">{row.number}</td>
                      <td className="px-3 py-2.5">
                        <span className={'px-2 py-0.5 rounded-full text-label-md ' + (row.problem
                          ? 'bg-error-container text-on-error-container' : 'bg-success-container text-on-success-container')}>
                          {row.problem || (entity === 'students' && !row.cells.Password ? 'Password setup required · importable' : row.incomplete ? 'Incomplete · importable' : 'Ready')}
                        </span>
                      </td>
                      {config.columns.map(key => <td key={key} className="px-3 py-2.5">
                        {key === 'Password' && row.cells[key] ? '••••••••' : row.cells[key] || '—'}
                      </td>)}
                    </tr>)}
                </tbody>
              </table>
            </div>
            {preview.length > pageSize &&
              <div className="flex items-center gap-3 justify-end p-2 text-label-md border-t border-outline-variant">
                <button className={outline} disabled={!page} onClick={() => setPage(page-1)}>Previous</button>
                {page+1} / {Math.ceil(preview.length/pageSize)}
                <button className={outline} disabled={(page+1)*pageSize >= preview.length} onClick={() => setPage(page+1)}>Next</button>
              </div>}
          </div>
          {entity === 'fleetManagers' &&
            <label className="flex gap-2 items-center text-body-sm">
              <input type="checkbox" disabled={busy} checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />
              I confirmed the registered mobile numbers with the managers.
            </label>}
          <div className="flex flex-wrap justify-end gap-2">
            <button className={outline} disabled={busy} onClick={back}>Cancel</button>
            <button onClick={confirm} disabled={!canImport}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy disabled:opacity-50">
              {progress !== null && <Loader2 className="w-4 h-4 animate-spin" />}
              {progress !== null ? 'Importing ' + progress + ' / ' + ready.length : invalidCount ? 'Import ' + ready.length + ' ready rows' : 'Confirm Import'}
            </button>
          </div>
        </section>

        <section className="bg-surface border border-outline-variant rounded-lg p-gutter-lg flex flex-col gap-gutter-md">
          <h2 className="font-headline text-headline-md">Export {config.label}</h2>
          <p className="text-body-sm text-on-surface-variant">Choose filters and download the matching records.</p>
          <div className="p-3 rounded bg-surface-container-low border border-outline-variant text-body-sm flex justify-between">
            <span>Current records</span><strong>{context[entity].length}</strong>
          </div>
          <button disabled={!enabled('reports') || busy} onClick={() => setExportOpen(true)}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded bg-secondary text-on-secondary font-label text-label-lg disabled:opacity-50">
            <Download size={16} /> Export Excel/CSV
          </button>
        </section>
      </div>
      <ExportModal open={exportOpen} entity={entity} onClose={() => setExportOpen(false)} />
    </div>
  );
};
