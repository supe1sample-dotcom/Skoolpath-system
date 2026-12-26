import React, { useEffect, useRef, useState } from 'react';
import { Maximize2, Minimize2 } from 'lucide-react';

export function sortedChoices(values: string[]) {
  return [...new Set(values.filter(Boolean))].sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));
}

export function useRosterPage<T>(rows: T[]) {
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(30);
  const count = rows.length;
  const limit = size || Math.max(1, count);
  const last = Math.max(1, Math.ceil(count / limit));
  const current = Math.min(page, last);
  const start = (current - 1) * limit;
  const control = 'rounded border border-outline-variant bg-surface text-on-surface px-3 py-1.5 hover:bg-surface-container disabled:opacity-50';
  const footer = (
    <div className="px-4 py-3 border-t border-outline-variant bg-surface-container-low flex flex-wrap items-center justify-between gap-3 text-body-sm">
      <label>Rows per page{' '}
        <select className={control} value={size} onChange={e => {setSize(Number(e.target.value)); setPage(1);}}>
          {[5, 8, 15, 30, 50, 100].map(n => <option key={n} value={n}>{n}</option>)}
          <option value={0}>Show All</option>
        </select>
      </label>
      <span aria-live="polite" className="tabular-nums text-on-surface-variant">
        {count ? `Showing ${start + 1}–${Math.min(start + limit, count)} of ${count}` : '0 records'}
      </span>
      <div className="flex gap-1">
        <button type="button" className={control} disabled={current <= 1} onClick={() => setPage(current - 1)}>Previous</button>
        <button type="button" className={control} disabled={current >= last} onClick={() => setPage(current + 1)}>Next</button>
      </div>
    </div>
  );
  return { setPage, pageRows: size ? rows.slice(start, start + limit) : rows, footer };
}

export function RosterTable({ title, children }: { title: string; children: React.ReactNode }) {
  const [expanded, setExpanded] = useState(false);
  const dialog = useRef<HTMLDialogElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (!expanded) return;
    const modal = dialog.current!;
    modal.showModal();
    const prior = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      modal.close();
      document.body.style.overflow = prior;
      button.current?.focus();
    };
  }, [expanded]);
  const content = (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between gap-3">
        <h2 className="font-title text-title-md text-on-surface">{title}</h2>
        <button type="button" ref={button} aria-pressed={expanded} onClick={() => setExpanded(!expanded)}
          className="inline-flex items-center gap-2 rounded border border-outline-variant bg-surface px-3 py-2 text-label-md text-primary hover:bg-surface-container">
          {expanded ? <Minimize2 size={16}/> : <Maximize2 size={16}/>}
          {expanded ? 'Exit fullscreen' : 'Fullscreen'}
        </button>
      </div>
      {children}
    </div>
  );
  return expanded ? (
    <dialog ref={dialog} aria-label={title} onCancel={e => { e.preventDefault(); setExpanded(false); }}
      className="m-0 h-dvh w-screen max-h-none max-w-none overflow-auto bg-surface p-gutter-md text-on-surface sm:p-gutter-lg">
      {content}
    </dialog>
  ) : content;
}
