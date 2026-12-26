import React, {useEffect, useMemo, useState} from 'react';
import {api, session} from '../store/backend';
import {useTransit} from '../store/TransitContext';
import {exportRowsToExcel} from '../utils/excel';
import {MultiSelect} from './MultiSelect';
import {Modal} from './Modal';
import {sortedChoices} from './RosterTable';
import type {ExportInitialFilters} from './ExportModal';
import {attendanceWorkbookRows, loadAttendanceExportRows, type AttendanceExportRow as Row} from '../utils/attendanceExport';

async function loadRows(timeZone:string, cancelled:()=>boolean) {
  const token=session()?.token;
  if(!token)throw Error('Sign in to export attendance.');
  return loadAttendanceExportRows(timeZone,
    offset=>api('/school/export/attendance?limit=200&offset='+offset),
    ()=>!cancelled() && session()?.token===token);
}

const keys=['Bus','Class','Section','Type','Status'] as const;
type Key=typeof keys[number];
const empty={Bus:[],Class:[],Section:[],Type:[],Status:[]};

export function AttendanceExport({initial,onClose}:{initial?:ExportInitialFilters;onClose:()=>void}){
  const {raw,addToast}=useTransit();
  const zone=raw.school.timezone;
  const [from,setFrom]=useState(initial?.dates?.[0] || '');
  const [to,setTo]=useState(initial?.dates?.at(-1) || '');
  const [filters,setFilters]=useState<Record<Key,string[]>>({
    Bus:initial?.buses || [],Class:initial?.classes || [],Section:initial?.sections || [],Type:initial?.types || [],
    Status:initial?.statuses?.map(s=>s==='Present'?'Boarded':s) || []
  });
  const [rows,setRows]=useState<Row[]>([]);
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(true);
  useEffect(()=>{
    let closed=false;
    loadRows(zone,()=>closed).then(data=>{if(!closed)setRows(data)})
      .catch(e=>{if(!closed)setError(e.message)}).finally(()=>{if(!closed)setBusy(false)});
    return ()=>{closed=true};
  },[zone,raw.school.id]);
  const options=useMemo(()=>keys.map(key=>sortedChoices([
    ...filters[key],...rows.filter(r=>key!=='Section'||!filters.Class.length||filters.Class.includes(r.Class)).map(r=>r[key])
  ])),[rows,filters]);
  const matching=useMemo(()=>rows.filter(r=>(!from||r.Date>=from)&&(!to||r.Date<=to)&&
    keys.every(k=>!filters[k].length||filters[k].includes(r[k]))),[rows,filters,from,to]);
  async function download(){
    setBusy(true);
    try {
      // Recheck permission and avoid downloading stale attendance after corrections.
      const latest=await loadRows(zone,()=>false);
      if(JSON.stringify(latest)!==JSON.stringify(rows)){
        setRows(latest);
        addToast('Attendance changed. Review the updated count and export again.');
        return;
      }
      await exportRowsToExcel('school_attendance.xlsx','Attendance',attendanceWorkbookRows(matching));
      addToast('Exported '+matching.length+' attendance records');
      onClose();
    } catch(e){setError((e as Error).message)}
    finally{setBusy(false)}
  }
  const invalid=!!from && !!to && from>to;
  return <Modal open title="Export Attendance to Excel" subtitle="Each pickup and drop is a separate record. Dates use school time."
    onClose={()=>{if(!busy)onClose()}} maxWidthClass="max-w-2xl"
    footer={<div className="flex flex-wrap items-center gap-3">
      <span className="mr-auto">{busy?'Loading…':'Matching records: '+matching.length}</span>
      <button onClick={()=>{setFrom('');setTo('');setFilters(empty)}}>Reset</button>
      <button onClick={onClose}>Cancel</button>
      <button disabled={busy||invalid||!matching.length||!!error} className="bg-primary text-on-primary px-4 py-2 rounded disabled:opacity-50" onClick={download}>Export Excel</button>
    </div>}>
    <div className="grid sm:grid-cols-2 gap-4 text-body-sm">
      <label>From date<input type="date" className="block w-full border rounded p-2 bg-surface" value={from} onChange={e=>setFrom(e.target.value)}/></label>
      <label>To date<input type="date" className="block w-full border rounded p-2 bg-surface" value={to} onChange={e=>setTo(e.target.value)}/></label>
      {keys.map((key,i)=><div key={key}>{key==='Type'?'Trip type':key}
        <MultiSelect options={options[i]} selected={filters[key]} placeholder="All"
          onChange={values=>setFilters(prev=>({...prev,[key]:values,...(key==='Class'?{Section:[]}: {})}))}/>
      </div>)}
      {(invalid||error)&&<p role="alert" className="text-error">{invalid?'End date must be on or after start date.':error}</p>}
    </div>
  </Modal>
}
