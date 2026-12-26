import { PasswordAction } from '../components/PasswordAction';
import { passwordHint, validPassword } from '../utils/accountValidation';
import { api } from '../store/backend';
import type {StudentTrip} from '../types/transit';
import { studentStopChoices } from '../store/studentStops';
import { RosterTable, sortedChoices, useRosterPage } from '../components/RosterTable';
import {StudentLinks} from '../components/TransportSettings';
import React, { useCallback, useDeferredValue, useMemo, useState, useEffect } from 'react';
import {
  ArrowUpDown,
  Check,
  Download,
  FileSpreadsheet,
  Loader2,
  Pencil,
  Plus,
  Search,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { ExportModal } from '../components/ExportModal';
import { LongPressButton } from '../components/LongPressButton';
import { Modal } from '../components/Modal';
import { MultiSelect } from '../components/MultiSelect';
import { isFeaturePermissionActive } from '../store/featurePolicies';
import { useTransit } from '../store/TransitContext';
import { Student } from '../types/transit';

type SortKey = 'adm' | 'name' | 'grade' | 'bus';

interface StudentDraft {
  adm: string;
  name: string;
  grade: string;
  section: string;
  bus: string;
  stop: string;
  assignments: StudentTrip[];
  parent: string;
  phone: string;
}

function AssignmentFields({value,onChange}:{value:StudentTrip[],onChange:(items:StudentTrip[])=>void}){
  const {trips,raw}=useTransit();
  return <fieldset className="max-h-60 overflow-auto space-y-2 col-span-full min-w-0">
    <legend>Assigned Trips</legend>
    {!trips.length && <p>No trips available</p>}
    {trips.map(t=>{
      const link=value.find(a=>a.trip_template_id===t.id);
      const choices=link?studentStopChoices(raw,t.id):[];
      return <div key={t.id}>
        <label className="flex items-center gap-2"><input type="checkbox" checked={!!link}
          onChange={()=>onChange(link?value.filter(a=>a!==link):[...value,{trip_template_id:t.id,assigned_route_stop_id:''}])}/>
          {t.displayCode} {t.name} ({t.bus})</label>
        {link && (choices.length?<select className="border rounded p-2 w-full" required aria-label={'Stop for '+t.displayCode}
          value={link.assigned_route_stop_id} onChange={e=>onChange(value.map(a=>a===link?{...a,assigned_route_stop_id:e.target.value}:a))}>
          <option value="">Choose stop</option>
          {choices.map(o=><option key={o.stopId} value={o.stopId}>{o.label}</option>)}
        </select>:<p>Stops unavailable until recording is completed.</p>)}
      </div>
    })}
  </fieldset>
}

interface StudentRowProps {
  student: Student;
  isEditing: boolean;
  draft: StudentDraft | null;
  isSavingInline: boolean;
  onAssignments:(value:StudentTrip[])=>void;
  gradeOptions: string[];
  onStartEdit: (s: Student) => void;
  onChangeDraft: (field: keyof StudentDraft, value: string) => void;
  onSaveInline: () => void;
  onCancelInline: () => void;
  onDelete: (id: string) => void;
  checked: boolean;
  onChecked: (id:string, checked:boolean)=>void;
}

const StudentRow = React.memo<StudentRowProps>(
  ({
    student: s,
    isEditing,
    draft,
    isSavingInline,
    onAssignments,
    gradeOptions,
    onStartEdit,
    onChangeDraft,
    onSaveInline,
    onCancelInline,
    onDelete, checked, onChecked,
  }) => {
    if (isEditing && draft) {
      const mergedGrades = gradeOptions.includes(draft.grade)
        ? gradeOptions
        : [draft.grade, ...gradeOptions];

      const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement | HTMLSelectElement>) => {
        if (e.key === 'Enter') {
          e.preventDefault();
          onSaveInline();
        } else if (e.key === 'Escape') {
          e.preventDefault();
          onCancelInline();
        }
      };

      const inputCls =
        'rounded border border-outline-variant bg-surface px-2 py-1 text-on-surface transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary';

      return (
        <tr className="bg-primary-container/20 transition-colors"><td className="px-3"><input type="checkbox" aria-label={`Select ${s.name}`} checked={checked} onChange={e=>onChecked(s.id,e.target.checked)}/></td>
          <td className="px-3 py-2.5 whitespace-nowrap">
            <input
              type="text"
              value={draft.adm}
              onChange={(e) => onChangeDraft('adm', e.target.value)}
              onKeyDown={handleKeyDown}
              aria-label={`Admission number for ${s.name}`}
              className={`${inputCls} w-28 font-mono text-mono-sm tabular-nums`}
            />
          </td>
          <td className="px-3 py-2.5">
            <input
              type="text"
              autoFocus
              value={draft.name}
              onChange={(e) => onChangeDraft('name', e.target.value)}
              onKeyDown={handleKeyDown}
              aria-label={`Student name for ${s.name}`}
              className={`${inputCls} w-36 font-title text-title-sm`}
            />
          </td>
          <td className="px-3 py-2.5">
            <select
              value={draft.grade}
              onChange={(e) => onChangeDraft('grade', e.target.value)}
              onKeyDown={handleKeyDown}
              aria-label={`Class for ${s.name}`}
              className={`${inputCls} w-24 font-body text-body-sm`}
            >
              {mergedGrades.map((g) => (
                <option key={g} value={g}>
                  {g.replace(/^Grade\s+/i, '')}
                </option>
              ))}
            </select>
          </td>
          <td className="px-3 py-2.5">
            <input
              type="text"
              value={draft.section}
              onChange={(e) => onChangeDraft('section', e.target.value)}
              onKeyDown={handleKeyDown}
              aria-label={`Section for ${s.name}`}
              className={`${inputCls} w-12 text-center font-body text-body-sm`}
            />
          </td>
          <td colSpan={2}><AssignmentFields value={draft.assignments} onChange={onAssignments}/></td>
          <td className="px-3 py-2.5">
            <div className="flex flex-col gap-1">
              <input
                type="text"
                value={draft.parent}
                onChange={(e) => onChangeDraft('parent', e.target.value)}
                onKeyDown={handleKeyDown}
                placeholder="Parent name"
                aria-label={`Parent name for ${s.name}`}
                className={`${inputCls} w-32 font-body text-body-sm`}
              />
              <input
                type="tel"
                value={draft.phone}
                onChange={(e) => onChangeDraft('phone', e.target.value)}
                onKeyDown={handleKeyDown}
                placeholder="9876543210"
                aria-label={`Parent phone for ${s.name}`}
                className={`${inputCls} w-32 font-body text-label-md tabular-nums`}
              />
            </div>
          </td>
          <td className="px-3 py-2.5 text-right whitespace-nowrap">
            <div className="inline-flex items-center gap-1.5">
              <button
                type="button"
                disabled={isSavingInline}
                onClick={onSaveInline}
                aria-label={`Save changes for ${s.name}`}
                className="min-h-11 sm:min-h-0 inline-flex items-center gap-1 px-2.5 py-1.5 rounded bg-primary text-on-primary hover:bg-primary-navy font-label text-label-sm active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
              >
                {isSavingInline ? (
                  <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                ) : (
                  <Check className="w-3.5 h-3.5" aria-hidden="true" />
                )}
                <span>{isSavingInline ? 'Saving...' : 'Save'}</span>
              </button>
              <button
                type="button"
                disabled={isSavingInline}
                onClick={onCancelInline}
                aria-label={`Cancel editing ${s.name}`}
                title="Cancel"
                className="min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 inline-flex items-center justify-center p-1.5 rounded border border-outline-variant bg-surface text-on-surface-variant hover:bg-surface-container hover:text-on-surface active:scale-[0.97] transition-[background-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
              >
                <X className="w-4 h-4" aria-hidden="true" />
              </button>
            </div>
          </td>
        </tr>
      );
    }

    return (
      <tr className="table-row-hover hover:bg-surface-container-low transition-colors">
        <td className="px-3"><input type="checkbox" aria-label={`Select ${s.name}`} checked={checked} onChange={e=>onChecked(s.id,e.target.checked)}/></td>
        <td className="px-3 py-3 font-mono text-mono-sm text-on-surface tabular-nums whitespace-nowrap">
          {s.adm}
        </td>
        <td className="px-3 py-3 font-title text-title-sm text-on-surface">{s.name}</td>
        <td className="px-3 py-3 font-body text-body-md text-on-surface tabular-nums">
          {s.grade.replace(/^Grade\s+/i, '')}
        </td>
        <td className="px-3 py-3 font-body text-body-md text-on-surface">{s.section}</td>
        <td className="px-3 py-3">{s.tripCodes?.join(', ')||'Unassigned'}</td>
        <td className="px-3 py-3">{s.stopNames?.map((name,i)=><div key={i}>{s.tripCodes?.[i]} - {name || <strong className="text-amber-800">Select a new stop before travel</strong>}</div>)}</td>
        <td className="px-3 py-3">
          <p className="font-body text-body-sm text-on-surface">{s.parent}</p>
          <p className="font-body text-label-md text-on-surface-variant tabular-nums">{s.phone}</p>
        </td>
        <td className="px-3 py-3 text-right whitespace-nowrap">
          <div className="inline-flex items-center gap-1.5">
            <PasswordAction resource="students" id={s.id} name={s.name} code={s.adm} />
            <button
              type="button"
              onClick={() => onStartEdit(s)}
              aria-label={`Edit ${s.name}`}
              title="Edit Student"
              className="min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 inline-flex items-center justify-center p-2 rounded text-on-surface-variant hover:bg-surface-container hover:text-primary active:scale-[0.97] transition-[background-color,color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              <Pencil className="w-4 h-4" aria-hidden="true" />
            </button>
            <LongPressButton
              durationMs={2500}
              onLongPress={() => onDelete(s.id)}
              ariaLabel={`Hold 2.5s to delete ${s.name}`}
              title="Hold for 2.5s to delete student"
              fillClassName="bg-error/25"
              className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-outline-variant bg-surface text-on-surface-variant hover:border-error/50 hover:text-error font-label text-label-sm"
            >
              <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Delete</span>
            </LongPressButton>
          </div>
        </td>
      </tr>
    );
  }
);
StudentRow.displayName = 'StudentRow';

export const StudentsPage: React.FC = () => {
  const {
    students,
    buses,
    raw,
    featurePolicies,
    saveStudent,
    deleteStudent,
    commit,
    navigate,
    addToast,
  } = useTransit();

  const excelEnabled = isFeaturePermissionActive(
    featurePolicies,
    'schoolDashboard',
    'excelImportExport',
    'schoolDashboard'
  );
  const reportsEnabled = isFeaturePermissionActive(
    featurePolicies,
    'schoolDashboard',
    'reports',
    'schoolDashboard'
  );

  const [searchQuery, setSearchQuery] = useState('');
  const deferredSearchQuery = useDeferredValue(searchQuery);
  const [busFilters, setBusFilters] = useState<string[]>([]);
  const [classFilters, setClassFilters] = useState<string[]>([]);
  const [sectionFilters, setSectionFilters] = useState<string[]>([]);
  const [statusFilters, setStatusFilters] = useState<string[]>([]);
  const [admFilter, setAdmFilter] = useState('');
  const deferredAdmFilter = useDeferredValue(admFilter);
  const [sortKey, setSortKey] = useState<SortKey>('adm');
  const [sortAsc, setSortAsc] = useState(true);
  const [exportOpen, setExportOpen] = useState(false);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [bulkField, setBulkField] = useState<'class_name'|'section'|'password'|'delete'>('class_name');
  const [bulkValue, setBulkValue] = useState('');
  const [bulkBusy, setBulkBusy] = useState(false);
  const [bulkPasswordVisible, setBulkPasswordVisible] = useState(false);

  // Add Student Modal
  const [formOpen, setFormOpen] = useState(false);
  const [formState, setFormState] = useState({
    name: '',
    adm: '',
    grade: 'Grade 6',
    section: 'A',
    bus: 'Bus 01',
    stop:'', assignments:[] as StudentTrip[],
    parent: '',
    phone: '',
    password: '', auto_generate_password: false,
  });
  const [formError, setFormError] = useState('');
  const [isSaving, setIsSaving] = useState(false);

  // Inline Table Row Edit State
  const [inlineEditingId, setInlineEditingId] = useState<string | null>(null);
  const [inlineDraft, setInlineDraft] = useState<StudentDraft | null>(null);
  const [inlineError, setInlineError] = useState('');
  const [isSavingInline, setIsSavingInline] = useState(false);


  const gradeOptions = useMemo(() => sortedChoices(students.map(s => s.grade)), [students]);
  const sections = useMemo(() => sortedChoices(students
    .filter(s => !classFilters.length || classFilters.includes(s.grade))
    .map(s => s.section)), [students, classFilters]);
  const filterBuses = useMemo(() => sortedChoices(students.flatMap(s => s.buses?.length?s.buses:['Unassigned'])), [students]);

  const filteredStudents = useMemo(() => {
    const q = deferredSearchQuery.trim().toLowerCase();
    const admQ = deferredAdmFilter.trim().toLowerCase();
    const list = students.filter((s) => {
      const matchQ = !q || [s.name, s.adm, s.grade, s.section, s.tripCodes, s.bus, s.stop, s.parent, s.phone].join(' ').toLowerCase().includes(q);
      const matchBus = !busFilters.length || (s.buses?.length?s.buses:['Unassigned']).some(b=>busFilters.includes(b));
      const status = s.assignments?.length ? 'Assigned' : 'Unassigned';
      if (statusFilters.length && !statusFilters.includes(status)) return false;
      const matchCls = classFilters.length === 0 || classFilters.includes(s.grade);
      const matchSec =
        sectionFilters.length === 0 ||
        sectionFilters.some((sec) => sec.toUpperCase() === s.section.toUpperCase());
      const matchAdm = !admQ || s.adm.toLowerCase().includes(admQ);
      return matchQ && matchBus && matchCls && matchSec && matchAdm;
    });
    return list.sort((a, b) => {
      const valA = a[sortKey].toLowerCase();
      const valB = b[sortKey].toLowerCase();
      return sortAsc ? valA.localeCompare(valB) : valB.localeCompare(valA);
    });
  }, [
    students,
    deferredSearchQuery,
    busFilters,
    classFilters,
    sectionFilters,
    statusFilters,
    deferredAdmFilter,
    sortKey,
    sortAsc,
  ]);

  const { setPage: setCurrentPage, pageRows, footer } = useRosterPage(filteredStudents);
  const validSelected = selectedIds.filter(id=>filteredStudents.some(s=>s.id===id));
  useEffect(() => { setSelectedIds(previous=>previous.filter(id=>filteredStudents.some(s=>s.id===id))); }, [filteredStudents]);
  const toggleSelected = (id:string, checked:boolean) => setSelectedIds(previous=>checked?[...new Set([...previous,id])]:previous.filter(item=>item!==id));
  const resetExistingPasswords = async () => {
    try {
      const preview=await api('/students/password-formula-reset','POST',{preview:true});
      const skipped=preview.skipped?.length||0;
      if (skipped) window.alert(`Students requiring review:\n${preview.skipped.map((item:{id:string;reason:string})=>`${item.id}: ${item.reason}`).join('\n')}`);
      if (!preview.affected) { addToast(`No eligible students. ${skipped} need review.`, 'info'); return; }
      if (!window.confirm(`Replace passwords for ${preview.affected} existing students? ${skipped} students with missing details will be skipped.`)) return;
      const result=await api('/students/password-formula-reset','POST',{confirm:true,expected_count:preview.affected,preview_digest:preview.preview_digest});
      addToast(`${result.updated} student passwords replaced. ${result.skipped?.length||0} skipped.`, 'success');
    } catch(error) { addToast(error instanceof Error?error.message:'Password reset failed.','error'); }
  };
  const runBulk = async () => {
    if (!validSelected.length || bulkBusy) return;
    if (bulkField==='password' && !validPassword(bulkValue)) { addToast(passwordHint,'error'); return; }
    if (bulkField!=='delete' && !bulkValue.trim()) { addToast('Enter a value.','error'); return; }
    if ((bulkField==='password'||bulkField==='delete') && !window.confirm(`${bulkField==='delete'?'Delete':'Change passwords for'} ${validSelected.length} selected students?`)) return;
    setBulkBusy(true);
    try {
      let result:{updated:number;failed?:{id:string}[]}={updated:0};
      const outcome=await commit(async()=>{result=await api('/students/bulk','POST',bulkField==='delete'?{ids:validSelected,delete:true}:{ids:validSelected,changes:{[bulkField]:bulkValue}});});
      if (!outcome.ok) throw Error(outcome.error);
      addToast(`${result.updated} students updated${result.failed?.length?`; ${result.failed.length} failed`:''}.`,result.failed?.length?'error':'success');
      setSelectedIds(result.failed?.map(item=>item.id)||[]);
    } catch(error) { addToast(error instanceof Error?error.message:'Bulk action failed.','error'); }
    finally { setBulkBusy(false); }
  };

  const handleSort = (key: SortKey) => {
    if (sortKey === key) setSortAsc((v) => !v);
    else {
      setSortKey(key);
      setSortAsc(true);
    }
  };

  const handleClearFilters = () => {
    setSearchQuery('');
    setBusFilters([]);
    setClassFilters([]);
    setSectionFilters([]);
    setStatusFilters([]);
    setAdmFilter('');
    setCurrentPage(1);
    addToast('Filters cleared', 'info');
  };

  const openAddModal = () => {
    setFormError('');
    setIsSaving(false);
    setFormState({
      name: '',
      adm: '',
      grade: gradeOptions[0] || '',
      section: 'A',
      bus:'',stop:'',assignments:[],
      parent: '',
      phone: '', password:'', auto_generate_password:false,
    });
    setFormOpen(true);
  };

  const handleStartInlineEdit = useCallback((s: Student) => {
    setInlineEditingId(s.id);
    setInlineError('');
    setIsSavingInline(false);
    setInlineDraft({
      adm: s.adm,
      name: s.name,
      grade: s.grade,
      section: s.section,
      bus: s.bus || 'Unassigned',
      assignments:s.assignments||[],
      stop: s.stop === '—' ? '' : s.stop,
      parent: s.parent,
      phone: s.phone,
    });
  }, []);

  const handleChangeInlineDraft = useCallback((field: keyof StudentDraft, value: string) => {
    setInlineError('');
    setInlineDraft(prev => {
      if (!prev) return prev;
      return { ...prev, [field]: value };
    });
  }, []);

  const handleCancelInlineEdit = useCallback(() => {
    setInlineEditingId(null);
    setInlineDraft(null);
    setInlineError('');
    setIsSavingInline(false);
  }, []);

  const handleSaveInlineEdit = useCallback(async () => {
    if (!inlineEditingId || !inlineDraft || isSavingInline) return;
    setIsSavingInline(true);
    const res = await saveStudent({
      id: inlineEditingId,
      ...inlineDraft,
    });
    if (!res.ok) {
      setIsSavingInline(false);
      const errMsg = res.error || 'Unable to save student.';
      setInlineError(errMsg);
      addToast(errMsg, 'error');
      return;
    }
    setIsSavingInline(false);
    setInlineEditingId(null);
    setInlineDraft(null);
    setInlineError('');
  }, [inlineEditingId, inlineDraft, isSavingInline, saveStudent, addToast]);

  const handleFormSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSaving) return;
    if (!formState.auto_generate_password && !validPassword(formState.password)) { setFormError(passwordHint); return; }
    if (formState.auto_generate_password && ((formState.name.match(/\p{L}/gu)?.length||0)<4 || !formState.adm)) { setFormError('Enter at least four name letters and an admission number.'); return; }
    setIsSaving(true);
    const res = await saveStudent({
      ...formState,
    });
    if (!res.ok) {
      setIsSaving(false);
      setFormError(res.error || 'Unable to save student.');
      return;
    }
    setIsSaving(false);
    setFormOpen(false);
  };

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-7xl w-full mx-auto">
      <StudentLinks/>
      {/* A. Page Header */}
      <section className="flex flex-col md:flex-row md:items-center justify-between gap-gutter-md">
        <div>
          <h1 className="font-headline text-headline-lg text-on-surface">Student Management</h1>
          <p className="font-body text-body-md text-on-surface-variant mt-1">
            Manage your school&apos;s registered students ({students.length} total).
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            disabled={!excelEnabled}
            title={
              excelEnabled
                ? 'Import student roster from Excel or CSV'
                : 'Excel Import & Export is disabled in Feature Management'
            }
            onClick={() => {
              navigate('import-export-excel');
            }}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
          >
            <Upload className="w-4 h-4 text-on-surface-variant" aria-hidden="true" />
            <span className="font-label text-label-lg">Import Excel</span>
          </button>
          <button
            type="button"
            disabled={!excelEnabled && !reportsEnabled}
            title={
              excelEnabled || reportsEnabled
                ? 'Export student roster to Excel or CSV'
                : 'Exports and reports are disabled in Feature Management'
            }
            onClick={() => setExportOpen(true)}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded bg-surface border border-outline-variant text-on-surface hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50"
          >
            <Download className="w-4 h-4 text-on-surface-variant" aria-hidden="true" />
            <span className="font-label text-label-lg">Export Excel</span>
          </button>
          <button type="button" onClick={resetExistingPasswords} className="px-3.5 py-2 rounded border border-outline-variant">Reset existing student passwords</button>
          <button
            type="button"
            onClick={openAddModal}
            className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <Plus className="w-4 h-4" aria-hidden="true" />
            <span className="font-label text-label-lg">Add Student</span>
          </button>
        </div>
      </section>

      <RosterTable title="Students">
      <section className="bg-surface border border-outline-variant rounded-lg p-gutter-md">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-7 gap-3 items-end">
          <div className="lg:col-span-2">
            <label
              htmlFor="search-input"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Search students
            </label>
            <div className="relative">
              <Search
                className="w-4 h-4 text-on-surface-variant absolute left-3 top-1/2 -translate-y-1/2"
                aria-hidden="true"
              />
              <input
                id="search-input"
                type="text"
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value);
                  setCurrentPage(1);
                }}
                placeholder="Name, ID, bus, stop, parent…"
                className="w-full pl-9 pr-3 py-2 rounded border border-outline-variant text-body-md text-on-surface transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              />
            </div>
          </div>
          <div>
            <label
              htmlFor="filter-bus"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Bus Number
            </label>
            <MultiSelect
              id="filter-bus"
              options={filterBuses}
              selected={busFilters}
              onChange={(next) => {
                setBusFilters(next);
                setCurrentPage(1);
              }}
              placeholder="All Buses"
            />
          </div>
          <div>
            <label
              htmlFor="filter-class"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Class
            </label>
            <MultiSelect
              id="filter-class"
              options={gradeOptions}
              selected={classFilters}
              onChange={(next) => {
                setClassFilters(next);
                setSectionFilters([]);
                setCurrentPage(1);
              }}
              placeholder="All Classes"
            />
          </div>
          <div>
            <label
              htmlFor="filter-section"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Section
            </label>
            <MultiSelect
              id="filter-section"
              options={sections}
              selected={sectionFilters}
              onChange={(next) => {
                setSectionFilters(next);
                setCurrentPage(1);
              }}
              placeholder="All Sections"
            />
          </div>
          <div>
            <label htmlFor="filter-status" className="block font-label text-label-md text-on-surface-variant mb-1">
              Assignment status
            </label>
            <MultiSelect
              id="filter-status"
              options={['Assigned', 'Unassigned']}
              selected={statusFilters}
              onChange={next => { setStatusFilters(next); setCurrentPage(1); }}
              placeholder="All Statuses"
            />
          </div>
          <div>
            <label
              htmlFor="filter-adm"
              className="block font-label text-label-md text-on-surface-variant mb-1"
            >
              Admission No.
            </label>
            <input
              id="filter-adm"
              type="text"
              value={admFilter}
              onChange={(e) => {
                setAdmFilter(e.target.value);
                setCurrentPage(1);
              }}
              placeholder="ADM-..."
              className="w-full py-2 px-3 rounded border border-outline-variant text-body-md text-on-surface transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
        </div>
        <div className="mt-3 pt-3 border-t border-outline-variant flex items-center justify-end gap-2">
          <button
            type="button"
            onClick={handleClearFilters}
            className="px-3.5 py-2 rounded bg-surface border border-outline-variant font-label text-label-md text-on-surface hover:bg-surface-container-low hover:border-outline active:scale-[0.97] transition-[background-color,border-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            Clear Filters
          </button>
        </div>
      </section>

      <section aria-label="Bulk student actions" className="flex flex-wrap items-center gap-2">
        <span aria-live="polite" className="font-label text-label-md">{validSelected.length} selected</span>
        <label htmlFor="bulk-action" className="font-label text-label-md">Action</label>
        <select id="bulk-action" className="rounded border border-outline-variant bg-surface px-3 py-2" value={bulkField} onChange={e=>setBulkField(e.target.value as typeof bulkField)}><option value="class_name">Change Class</option><option value="section">Change Section</option><option value="password">Change Password</option><option value="delete">Delete Students</option></select>
        {bulkField!=='delete' && <><label htmlFor="bulk-value" className="font-label text-label-md">New {bulkField==='class_name'?'class':bulkField}</label><input id="bulk-value" type={bulkField==='password'&&!bulkPasswordVisible?'password':'text'} className="rounded border border-outline-variant bg-surface px-3 py-2" value={bulkValue} onChange={e=>setBulkValue(e.target.value)}/>{bulkField==='password' && <label className="flex items-center gap-1"><input type="checkbox" checked={bulkPasswordVisible} onChange={e=>setBulkPasswordVisible(e.target.checked)}/>Show password</label>}</>}
        <button type="button" className="rounded bg-primary px-4 py-2 text-on-primary disabled:opacity-50" disabled={!validSelected.length||bulkBusy} onClick={runBulk}>Apply to {validSelected.length}</button>
      </section>
      {/* D. Student Table */}
      <section className="bg-surface border border-outline-variant rounded-lg overflow-hidden flex flex-col">
        {inlineError && (
          <div
            role="alert"
            className="px-4 py-2.5 border-b border-error/25 bg-error-container text-on-error-container font-body text-body-sm flex items-center justify-between gap-3"
          >
            <span>{inlineError}</span>
            <button
              type="button"
              onClick={() => setInlineError('')}
              aria-label="Dismiss error"
              className="p-1 rounded hover:bg-error/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              <X className="w-4 h-4" aria-hidden="true" />
            </button>
          </div>
        )}
        <div className="overflow-auto max-h-[65vh]">
          <table className="w-full text-left border-collapse min-w-[780px]">
            <thead className="sticky top-0 z-10 bg-surface-container-low border-b border-outline-variant shadow-[inset_0_-1px_0_var(--color-outline-variant)]">
              <tr>
                <th scope="col" className="px-3"><input type="checkbox" aria-label="Select all matching students" checked={filteredStudents.length>0 && validSelected.length===filteredStudents.length} onChange={e=>setSelectedIds(e.target.checked?filteredStudents.map(s=>s.id):[])}/></th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap">
                  <button
                    type="button"
                    onClick={() => handleSort('adm')}
                    className="inline-flex items-center gap-1 hover:text-on-surface active:scale-[0.97] transition-transform rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <span>Admission No.</span>
                    <ArrowUpDown className="w-3.5 h-3.5" aria-hidden="true" />
                  </button>
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap">
                  <button
                    type="button"
                    onClick={() => handleSort('name')}
                    className="inline-flex items-center gap-1 hover:text-on-surface active:scale-[0.97] transition-transform rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <span>Student Name</span>
                    <ArrowUpDown className="w-3.5 h-3.5" aria-hidden="true" />
                  </button>
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap">
                  <button
                    type="button"
                    onClick={() => handleSort('grade')}
                    className="inline-flex items-center gap-1 hover:text-on-surface active:scale-[0.97] transition-transform rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <span>Class</span>
                    <ArrowUpDown className="w-3.5 h-3.5" aria-hidden="true" />
                  </button>
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant">
                  Sec
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap">
                  <button
                    type="button"
                    onClick={() => handleSort('bus')}
                    className="inline-flex items-center gap-1 hover:text-on-surface active:scale-[0.97] transition-transform rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <span>Trips</span>
                    <ArrowUpDown className="w-3.5 h-3.5" aria-hidden="true" />
                  </button>
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant whitespace-nowrap">
                  Stop
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant">
                  Parent
                </th>
                <th scope="col" className="px-3 py-3 font-label text-label-md text-on-surface-variant text-right">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-outline-variant">
              {pageRows.length === 0 ? (
                <tr>
                  <td colSpan={9} className="px-4 py-10 text-center text-body-md text-on-surface-variant">
                    No students match the current filters.
                  </td>
                </tr>
              ) : (
                pageRows.map((s) => {
                  const rowIsEditing = inlineEditingId === s.id;
                  return (
                    <StudentRow
                      key={s.id}
                      student={s}
                      isEditing={rowIsEditing}
                      draft={rowIsEditing ? inlineDraft : null}
                      isSavingInline={isSavingInline}
                      onAssignments={assignments=>setInlineDraft(p=>p&&({...p,assignments}))}
                      gradeOptions={gradeOptions}
                      onStartEdit={handleStartInlineEdit}
                      onChangeDraft={handleChangeInlineDraft}
                      onSaveInline={handleSaveInlineEdit}
                      onCancelInline={handleCancelInlineEdit}
                      onDelete={deleteStudent}
                      checked={validSelected.includes(s.id)}
                      onChecked={toggleSelected}
                    />
                  );
                })
              )}
            </tbody>
          </table>
        </div>
        {footer}
      </section>
      </RosterTable>

      {/* Add Student Modal */}
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title="Add Student"
        subtitle="Enter student details and trip assignments."
        maxWidthClass="max-w-xl"
      >
        <form onSubmit={handleFormSubmit} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div className="sm:col-span-2">
            <label className="block font-label text-label-md text-on-surface mb-1">
              Student Name *
            </label>
            <input
              type="text"
              value={formState.name}
              onChange={(e) => setFormState((p) => ({ ...p, name: e.target.value }))}
              placeholder="e.g. Aarav Sharma"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block font-label text-label-md text-on-surface mb-1">
              Admission Number *
            </label>
            <input
              type="text"
              value={formState.adm}
              onChange={(e) => setFormState((p) => ({ ...p, adm: e.target.value }))}
              placeholder="ADM-2026-113"
              className="w-full rounded border border-outline-variant px-3 py-2 font-mono text-mono-sm transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label className="block font-label text-label-md text-on-surface mb-1">Class *</label>
            <input
              aria-label="Class" list="student-grades" required
              value={formState.grade}
              onChange={e => setFormState(p => ({ ...p, grade: e.target.value }))}
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md bg-surface"
            />
            <datalist id="student-grades">
              {gradeOptions.map(g => <option key={g} value={g} />)}
            </datalist>
          </div>
          <div>
            <label className="block font-label text-label-md text-on-surface mb-1">
              Section *
            </label>
            <input
              type="text"
              value={formState.section}
              onChange={(e) => setFormState((p) => ({ ...p, section: e.target.value }))}
              placeholder="A"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="sm:col-span-2"><label className="flex items-center gap-2"><input type="checkbox" checked={formState.auto_generate_password} onChange={e=>setFormState(p=>({...p,auto_generate_password:e.target.checked}))}/>Auto-generate password</label><p className="text-sm">{formState.auto_generate_password?'Uses first four name letters and admission number.':'Enter an initial password.'}</p></div>
          {!formState.auto_generate_password && <div className="sm:col-span-2"><label htmlFor="student-password">Password *</label><input id="student-password" type="password" required value={formState.password} onChange={e=>setFormState(p=>({...p,password:e.target.value}))} className="w-full rounded border border-outline-variant px-3 py-2"/></div>}
          <AssignmentFields value={formState.assignments} onChange={assignments=>setFormState(p=>({...p,assignments}))}/>
          <div>
            <label className="block font-label text-label-md text-on-surface mb-1">
              Parent Name *
            </label>
            <input
              type="text"
              value={formState.parent}
              onChange={(e) => setFormState((p) => ({ ...p, parent: e.target.value }))}
              placeholder="Rajesh Sharma"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label className="block font-label text-label-md text-on-surface mb-1">
              Parent Phone Number *
            </label>
            <input
              type="tel"
              value={formState.phone}
              onChange={(e) => setFormState((p) => ({ ...p, phone: e.target.value }))}
              placeholder="9876543210"
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md transition-colors focus:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          {formError && (
            <p className="sm:col-span-2 p-2.5 rounded bg-error-container text-on-error-container font-body text-body-sm">
              {formError}
            </p>
          )}
          <div className="sm:col-span-2 flex items-center justify-end gap-2 pt-3 border-t border-outline-variant">
            <button
              type="button"
              onClick={() => setFormOpen(false)}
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
              <span>{isSaving ? 'Saving...' : 'Save Student'}</span>
            </button>
          </div>
        </form>
      </Modal>

      <ExportModal
        open={exportOpen}
        entity="students"
        onClose={() => setExportOpen(false)}
        initialFilters={{
          buses: busFilters,
          classes: classFilters,
          sections: sectionFilters,
        }}
      />
    </div>
  );
};
