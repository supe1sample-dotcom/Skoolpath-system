import {busWrite,crewWrite,tripWrite,studentWrite,policyPatch} from './management';
import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import {
  AccountPreferences,
  AdminProfile,
  AppRoute,
  AttendanceRecord,
  AttendanceStatus,
  AuthState,
  Bus,
  Conductor,
  FeatureCategoryId,
  FeaturePolicyCategory,
  FleetManager,
  HistoricalAlert,
  IndividualEntityType,
  IndividualFeatureOverride,
  OfflineAttendanceMutation,
  RouteInfo,
  SchoolProfile,
  Student,
  ToastItem,
  Trip,
} from '../types/transit';
import {
  DEFAULT_SCHOOL_ID,
  INITIAL_ADMIN_PROFILE,
  INITIAL_ALERTS,
  INITIAL_ATTENDANCE,
  INITIAL_AUTH,
  INITIAL_BUSES,
  INITIAL_CONDUCTORS,
  INITIAL_FLEET_MANAGERS,
  INITIAL_PREFERENCES,
  INITIAL_ROUTES,
  INITIAL_SCHOOL_PROFILE,
  INITIAL_STUDENTS,
  INITIAL_TRIPS,
} from './seedData';
import {
  applyQuickToggleCategory,
  computeCategoryState,
  ENTITY_TYPE_LABELS,
  FEATURE_STATE_LABELS,
  getIndividualEditablePermissions,
  INITIAL_FEATURE_POLICIES,
  mergePersistedFeaturePolicies,
} from './featurePolicies';
import { TelemetryProvider, useBusTelemetry } from './TelemetryContext';
import {api,loadSnapshot,restoreSession,session,setSession,subscribe} from './backend';

const STORAGE_KEY = 'skoolpath_transit_store_v1';
export let CURRENT_TRANSIT_DATE = new Date().toLocaleDateString('en-CA');

interface PersistedState {
  auth: AuthState;
  adminProfile: AdminProfile;
  schoolProfile: SchoolProfile;
  preferences: AccountPreferences;
  buses: Bus[];
  students: Student[];
  conductors: Conductor[];
  fleetManagers: FleetManager[];
  trips: Trip[];
  routes: RouteInfo[];
  attendance: AttendanceRecord[];
  offlineAttendanceQueue: OfflineAttendanceMutation[];
  alerts: HistoricalAlert[];
  featurePolicies: FeaturePolicyCategory[];
  individualFeatureOverrides: IndividualFeatureOverride[];
}

function getInitialPersistedState(): PersistedState {
  let preferences=INITIAL_PREFERENCES;
  try {
    preferences={...preferences,...(JSON.parse(localStorage.getItem('skoolpath_preferences')||'null')??
      JSON.parse(localStorage.getItem(STORAGE_KEY)||'null')?.preferences),simulateOfflineAttendance:false,telemetryStreamEnabled:false};
  } catch {}
  return {
    auth: {isAuthenticated:false,schoolCode:'',username:'',rememberMe:false},
    adminProfile: INITIAL_ADMIN_PROFILE,
    schoolProfile: INITIAL_SCHOOL_PROFILE,
    preferences,
    buses: [],
    students: [],
    conductors: [],
    fleetManagers: [],
    trips: [],
    routes: [],
    attendance: [],
    offlineAttendanceQueue: [],
    alerts: [],
    featurePolicies: INITIAL_FEATURE_POLICIES,
    individualFeatureOverrides: [],
  };
}

const VALID_ROUTES: AppRoute[] = [
  'dashboard',
  'students',
  'buses',
  'conductors',
  'fleetManagers',
  'trips',
  'live-tracking',
  'attendance',
  'routes',
  'import-export',
  'import-export-excel',
  'alerts',
  'settings',
  'feature-management',
  'login',
  'forgot-password',
  'reset-password',
];

function parseRouteFromHash(): AppRoute {
  const raw = window.location.hash.replace(/^#\/?/, '').trim();
  if (!raw) {
    return 'dashboard';
  }
  if (VALID_ROUTES.includes(raw as AppRoute)) {
    return raw as AppRoute;
  }
  return 'not-found';
}

function scrollToTopInstant() {
  window.scrollTo({ top: 0, left: 0, behavior: 'instant' });
}

interface ToastStateContextValue {
  toasts: ToastItem[];
  dismissToast: (id: string) => void;
}

const ToastStateContext = createContext<ToastStateContextValue | null>(null);

export function useToastState(): ToastStateContextValue {
  const ctx = useContext(ToastStateContext);
  if (!ctx) {
    throw new Error('useToastState must be used within TransitProvider');
  }
  return ctx;
}

interface TransitContextValue {
  route: AppRoute;
  navigate: (to: AppRoute) => void;
  selectedBusIdForNav: string | null;
  setSelectedBusIdForNav: (id: string | null) => void;
  selectedRouteIdForNav: string | null;
  setSelectedRouteIdForNav: (id: string | null) => void;
  routeFilterForNav: { bus?: string; search?: string } | null;
  setRouteFilterForNav: (filter: { bus?: string; search?: string } | null) => void;
  auth: AuthState;
  adminProfile: AdminProfile;
  schoolProfile: SchoolProfile;
  preferences: AccountPreferences;
  activeSchoolId: string;
  isBrowserOnline: boolean;
  isEffectivelyOffline: boolean;
  buses: Bus[];
  students: Student[];
  conductors: Conductor[];
  fleetManagers: FleetManager[];
  trips: Trip[];
  routes: RouteInfo[];
  attendance: AttendanceRecord[];
  offlineAttendanceQueue: OfflineAttendanceMutation[];
  alerts: HistoricalAlert[];
  addToast: (message: string, variant?: ToastItem['variant']) => void;
  dismissToast: (id: string) => void;
  raw:any;
  commit:(work:(raw:any)=>Promise<unknown>)=>Promise<{ok:boolean;error?:string}>;
  // Auth
  login: (
    schoolCode: string,
    username: string,
    password: string,
    rememberMe: boolean
  ) => Promise<{ ok: boolean; error?: string }>;
  logout: () => void;
  // Students
  saveStudent: (
    student: Omit<Student, 'id' | 'school_id'> & { id?: string; password?:string; auto_generate_password?:boolean }
  ) => Promise<{ ok: boolean; error?: string }>;
  deleteStudent: (id: string) => void;
  // Buses
  saveBus: (
    bus: Omit<
      Bus,
      'id' | 'school_id' | 'x' | 'y' | 'telemetrySource' | 'lastPing' | 'location' | 'etaMinutes' | 'device'
    > & { id?: string; status?: Bus['status']; device?: string }
  ) => Promise<{ ok: boolean; error?: string }>;
  deleteBus: (id: string) => Promise<{ ok: boolean; error?: string }>;
  // Conductors
  saveConductor: (
    conductor: Omit<Conductor, 'id' | 'school_id' | 'history' | 'status'> & { id?: string; password?:string }
  ) => Promise<{ ok: boolean; error?: string }>;
  toggleConductorStatus: (id: string) => void;
  // Trips
  saveTrip: (trip: Omit<Trip, 'id' | 'school_id'> & { id?: string }) => Promise<{ok:boolean;error?:string}>;
  // Attendance
  markAttendance: (studentId: string, date: string, status: AttendanceStatus, leg: 'pickup' | 'drop') => void;
  syncOfflineAttendance: () => void;
  // Feature Management
  featurePolicies: FeaturePolicyCategory[];
  individualFeatureOverrides: IndividualFeatureOverride[];
  updateFeatureCategory: (updated: FeaturePolicyCategory) => Promise<{ok: boolean}>;
  toggleFeatureCategoryState: (categoryId: FeatureCategoryId, enableAll: boolean) => Promise<{ok: boolean}>;
  resetFeaturePolicies: () => Promise<{ok: boolean}>;
  saveIndividualFeatureOverrides: (
    entityType: IndividualEntityType,
    entityId: string,
    permissionStates: Record<string, boolean>
  ) => Promise<{ok: boolean}>;
  resetIndividualPermission: (
    entityType: IndividualEntityType,
    entityId: string,
    permissionKey: string
  ) => Promise<{ok: boolean}>;
  resetAllIndividualOverrides: (entityType: IndividualEntityType, entityId: string) => Promise<{ok: boolean}>;
  // Settings
  updateAdminProfile: (profile: Partial<AdminProfile>) => void;
  updateSchoolProfile: (school: Partial<SchoolProfile> & {latitude?: number; longitude?: number}) => Promise<{ok: boolean}>;
  updatePreferences: (prefs: Partial<AccountPreferences>) => void;
  resetDemoData: () => void;
}

const TransitContext = createContext<TransitContextValue | null>(null);

const TelemetryBridge: React.FC<{ resetSignal: number }> = ({ resetSignal }) => {
  const { resetTelemetry } = useBusTelemetry();
  const isFirstRender = useRef(true);
  useEffect(() => {
    if (isFirstRender.current) {
      isFirstRender.current = false;
      return;
    }
    resetTelemetry();
  }, [resetSignal, resetTelemetry]);
  return null;
};

export const TransitProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [state, setState] = useState<PersistedState>(() => getInitialPersistedState());
  const backendSnapshot = useRef<any>(null);
  const [connection,setConnection]=useState("Connecting");
  const revision=useRef(0);
  const [restoreToken,setRestoreToken]=useState(()=>session()?.token);
  const refreshBackend = useCallback(async (signal?:AbortSignal) => {
    const current=++revision.current, token=session()?.token;
    const {raw,...snapshot}=await loadSnapshot(signal);
    if(signal?.aborted||current!==revision.current||!token||session()?.token!==token)return;
    CURRENT_TRANSIT_DATE=new Date().toLocaleDateString('en-CA',{timeZone:raw.school.timezone});
    backendSnapshot.current=raw;
    setState(prev=>({...prev,...snapshot,offlineAttendanceQueue:[],preferences:{...prev.preferences,telemetryStreamEnabled:false,simulateOfflineAttendance:false}}));
  },[]);
  const [route, setRoute] = useState<AppRoute>(() => {
    const initial = getInitialPersistedState();
    const parsed = parseRouteFromHash();
    if (!initial.auth.isAuthenticated && parsed !== 'forgot-password' && parsed !== 'reset-password') {
      return 'login';
    }
    return parsed;
  });
  const [selectedBusIdForNav, setSelectedBusIdForNav] = useState<string | null>(null);
  const [selectedRouteIdForNav, setSelectedRouteIdForNav] = useState<string | null>(null);
  const [routeFilterForNav, setRouteFilterForNav] = useState<{ bus?: string; search?: string } | null>(
    null
  );
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const [telemetryResetSignal, setTelemetryResetSignal] = useState(0);
  const [isBrowserOnline, setIsBrowserOnline] = useState<boolean>(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  const activeSchoolId = state.schoolProfile.school_id || DEFAULT_SCHOOL_ID;
  const isEffectivelyOffline = !isBrowserOnline || connection!=='Connected';

  const addToast = useCallback((message: string, variant: ToastItem['variant'] = 'success') => {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    const durationMs = variant === 'error' ? 6000 : 3000;
    setToasts((prev) => [...prev, { id, message, variant, durationMs }]);
  }, []);

  const dismissToast = useCallback((id: string) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);
  useEffect(()=>{
    const expire=()=>{setRestoreToken(undefined);revision.current++;backendSnapshot.current=null;setState(getInitialPersistedState());setRoute('login');window.location.hash='#/login';addToast('Please sign in again','error')};
    window.addEventListener('session-expired',expire);
    return ()=>window.removeEventListener('session-expired',expire);
  },[addToast]);
  useEffect(()=>{
    if(!restoreToken||session()?.token!==restoreToken)return;
    setConnection('Restoring session');
    return restoreSession(refreshBackend,()=>{
      if(!backendSnapshot.current)return;
      setRestoreToken(undefined);
      setState(prev=>({...prev,auth:{isAuthenticated:true,schoolCode:backendSnapshot.current.school.school_code,username:prev.adminProfile.email,rememberMe:true}}));
      const target=parseRouteFromHash();setRoute(['login','reset-password','forgot-password'].includes(target)?'dashboard':target);
    },setConnection);
  },[refreshBackend,restoreToken]);
  useEffect(()=>{
    if(state.auth.isAuthenticated){setConnection('Connecting');return subscribe(refreshBackend,setConnection)}
  },[state.auth.isAuthenticated,refreshBackend]);
  useEffect(()=>{try{localStorage.setItem('skoolpath_preferences',JSON.stringify(state.preferences))}catch{}},[state.preferences]);

  // Sync dark mode class on root html element
  useEffect(() => {
    document.documentElement.classList.toggle('dark', Boolean(state.preferences.darkMode));
  }, [state.preferences.darkMode]);

  // Browser hash navigation sync (Back/Forward + refresh)
  const navigate = useCallback(
    (to: AppRoute) => {
      if (
        !state.auth.isAuthenticated &&
        to !== 'login' &&
        to !== 'forgot-password' &&
        to !== 'reset-password'
      ) {
        window.location.hash = '#/login';
        setRoute('login');
        scrollToTopInstant();
        return;
      }
      if (window.location.hash !== `#/${to}`) {
        window.location.hash = `#/${to}`;
      }
      setRoute(to);
      scrollToTopInstant();
    },
    [state.auth.isAuthenticated]
  );

  useEffect(() => {
    const handleHashChange = () => {
      const next = parseRouteFromHash();
      if (
        !state.auth.isAuthenticated &&
        next !== 'forgot-password' &&
        next !== 'reset-password'
      ) {
        setRoute('login');
      } else {
        setRoute(next);
      }
      scrollToTopInstant();
    };
    window.addEventListener('hashchange', handleHashChange);
    return () => window.removeEventListener('hashchange', handleHashChange);
  }, [state.auth.isAuthenticated]);

  // Browser online/offline tracking
  useEffect(() => {
    const onOnline = () => setIsBrowserOnline(true);
    const onOffline = () => setIsBrowserOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  // Automatic offline attendance sync when connectivity returns
  const syncOfflineAttendance = useCallback(()=>{void refreshBackend().catch(e=>addToast(e.message,'error'))},[refreshBackend,addToast]);

  const scopedBuses = useMemo(
    () => state.buses.filter((b) => b.school_id === activeSchoolId),
    [state.buses, activeSchoolId]
  );
  const scopedStudents = useMemo(
    () => state.students.filter((s) => s.school_id === activeSchoolId),
    [state.students, activeSchoolId]
  );
  const scopedConductors = useMemo(
    () => state.conductors.filter((c) => c.school_id === activeSchoolId),
    [state.conductors, activeSchoolId]
  );
  const scopedFleetManagers = useMemo(
    () => state.fleetManagers.filter((fm) => fm.school_id === activeSchoolId),
    [state.fleetManagers, activeSchoolId]
  );
  const scopedIndividualOverrides = useMemo(
    () => state.individualFeatureOverrides.filter((ov) => ov.school_id === activeSchoolId),
    [state.individualFeatureOverrides, activeSchoolId]
  );
  const scopedTrips = useMemo(
    () => state.trips.filter((t) => t.school_id === activeSchoolId),
    [state.trips, activeSchoolId]
  );
  const scopedRoutes = useMemo(
    () => state.routes.filter((r) => r.school_id === activeSchoolId),
    [state.routes, activeSchoolId]
  );
  const scopedAttendance = useMemo(
    () => state.attendance.filter((a) => a.school_id === activeSchoolId),
    [state.attendance, activeSchoolId]
  );
  const scopedAlerts = useMemo(
    () => state.alerts.filter((a) => a.school_id === activeSchoolId),
    [state.alerts, activeSchoolId]
  );
  const scopedOfflineQueue = useMemo(
    () => state.offlineAttendanceQueue.filter((q) => q.school_id === activeSchoolId),
    [state.offlineAttendanceQueue, activeSchoolId]
  );

  // Auth handlers
  const login = useCallback(
    async (schoolCode: string, username: string, password: string, rememberMe: boolean) => {
      const code = schoolCode.trim().toUpperCase();
      const user = username.trim();
      {
        try{
          const result=await api('/auth/login','POST',{school_code:code,email:user,password,device_id:'school-web'});
          if(result.role!=='school_admin'){setSession(result);try{await api('/auth/logout','POST',{})}finally{setSession(null)};return {ok:false,error:'School administrator account required.'};}
          setRestoreToken(undefined);
          setSession(result);
          try{await refreshBackend()}
          catch(error){
            if(session()?.token===result.token)setRestoreToken(result.token);
            throw error;
          }
          if(session()?.token!==result.token)return {ok:false,error:'Session changed'};
          setState(prev=>({...prev,auth:{isAuthenticated:true,schoolCode:code,username:user,rememberMe}}));
          // Avoid a hashchange handled by the pre-login route guard before React commits auth.
          window.history.replaceState(window.history.state, '', '#/dashboard');
          setRoute('dashboard');
          return {ok:true};
        }catch(error){return {ok:false,error:(error as Error).message};}
      }
    },
    [addToast,refreshBackend]
  );

  const logout = useCallback(() => {
    if(session())void api('/auth/logout','POST',{}).catch(()=>addToast('Remote logout could not be confirmed','error'));
    setSession(null);revision.current++;backendSnapshot.current=null;
    setState(getInitialPersistedState());
    window.location.hash = '#/login';
    setRoute('login');
    scrollToTopInstant();
    addToast('Signed out', 'info');
  }, [addToast]);

  const commit=useCallback(async(work:(raw:any)=>Promise<unknown>)=>{
    const token=session()?.token;
    if(!token||!backendSnapshot.current)return {ok:false,error:'Sign in again'};
    try {
      await work(backendSnapshot.current);
      if(token!==session()?.token)throw Error('Session changed');
      await refreshBackend();
      addToast('Server changes confirmed');
      return {ok:true};
    }catch(e){
      const error=(e as Error).message;
      addToast(error+' · Check current records before retrying','error');
      if(token===session()?.token)await refreshBackend().catch(()=>setConnection('Refresh failed · showing last confirmed data'));
      return {ok:false,error};
    }
  },[addToast,refreshBackend]);
  const saveStudent:TransitContextValue['saveStudent']=s=>commit(raw=>studentWrite(raw,s,state.students.find(old=>old.id===s.id)));
  const deleteStudent=(id:string)=>commit(()=>api('/students/'+id,'PATCH',{is_active:false}));
  const saveBus:TransitContextValue['saveBus']=b=>commit(()=>busWrite(b));
  const deleteBus=(id:string)=>commit(()=>api('/buses/'+id,'PATCH',{is_active:false}));
  const saveConductor:TransitContextValue['saveConductor']=c=>commit(raw=>crewWrite(raw,c));
  const toggleConductorStatus=(id:string)=>commit(raw=>api('/conductors/'+id,'PATCH',{is_active:!raw.users.find((u:any)=>u.id===id).is_active}));
  const saveTrip:TransitContextValue['saveTrip']=t=>commit(raw=>tripWrite(raw,t));
  const markAttendance:TransitContextValue['markAttendance']=(studentId,date,status,leg)=>commit(raw=>{
    const matches=raw.attendance.filter((a:any)=>a.student_id===studentId&&raw.trip_sessions.some((t:any)=>t.id===a.trip_session_id&&t.status==='ongoing'&&new Date(t.started_at).toLocaleDateString('en-CA',{timeZone:raw.school.timezone})===date));
    if(matches.length!==1)throw Error('One active trip required');
    const a=matches[0];
    if(a.trip_type_snapshot !== leg || a.status !== 'pending') throw Error('Attendance changed. Refresh and try again.');
    return api('/trips/'+a.trip_session_id+'/attendance-events','POST',{student_id:studentId,client_event_id:crypto.randomUUID(),
      device_recorded_at:new Date().toISOString(),expected_version:a.version,action:status==='Absent'?'mark_absent':a.trip_type_snapshot==='drop'?'mark_deboarded':'mark_boarded'});
  });
  const updateAdminProfile=()=>addToast('Account profile is managed by the server','info');
  const updateSchoolProfile: TransitContextValue['updateSchoolProfile'] = school => commit(() => api('/school/settings','PATCH',{
    school_name:school.name, address:school.address, latitude:school.latitude, longitude:school.longitude
  }));

  const updatePreferences = useCallback((prefs: Partial<AccountPreferences>) => {
    setState((prev) => ({
      ...prev,
      preferences: { ...prev.preferences, ...prefs },
    }));
  }, []);

  const setPolicy=(values:Record<string,boolean>)=>commit(raw=>api('/school/features','PATCH',Object.fromEntries(Object.entries(values).filter(([key])=>Object.hasOwn(raw.policy,key)))));
  const updateFeatureCategory=(category:FeaturePolicyCategory)=>setPolicy(policyPatch(category));
  const toggleFeatureCategoryState=(id:FeatureCategoryId,enabled:boolean)=>setPolicy(Object.fromEntries(Object.keys(policyPatch(state.featurePolicies.find(c=>c.id===id)!)).map(k=>[k,enabled])));
  const resetFeaturePolicies=()=>setPolicy(Object.assign({},...INITIAL_FEATURE_POLICIES.map(policyPatch)));
  const saveIndividualFeatureOverrides:TransitContextValue['saveIndividualFeatureOverrides']=(type,id,values)=>commit(()=>api('/school/features/'+type+'/'+id,'PUT',values));
  const resetAllIndividualOverrides=(type:IndividualEntityType,id:string)=>saveIndividualFeatureOverrides(type,id,{});
  const resetIndividualPermission=(type:IndividualEntityType,id:string,key:string)=>{
    const values={...backendSnapshot.current.config.overrides[type]?.[id]};
    delete values[key];
    return saveIndividualFeatureOverrides(type,id,values);
  };
  const resetDemoData = useCallback(()=>{void refreshBackend().catch(e=>addToast(e.message,'error'))},[refreshBackend,addToast]);

  const toastStateValue = useMemo<ToastStateContextValue>(
    () => ({
      toasts,
      dismissToast,
    }),
    [toasts, dismissToast]
  );

  const value = useMemo<TransitContextValue>(
    () => ({
      route,
      navigate,
      selectedBusIdForNav,
      setSelectedBusIdForNav,
      selectedRouteIdForNav,
      setSelectedRouteIdForNav,
      routeFilterForNav,
      setRouteFilterForNav,
      raw:backendSnapshot.current,commit,
      auth: state.auth,
      adminProfile: state.adminProfile,
      schoolProfile: state.schoolProfile,
      preferences: state.preferences,
      activeSchoolId,
      isBrowserOnline,
      isEffectivelyOffline,
      buses: scopedBuses,
      students: scopedStudents,
      conductors: scopedConductors,
      fleetManagers: scopedFleetManagers,
      trips: scopedTrips,
      routes: scopedRoutes,
      attendance: scopedAttendance,
      offlineAttendanceQueue: scopedOfflineQueue,
      alerts: scopedAlerts,
      featurePolicies: state.featurePolicies,
      individualFeatureOverrides: scopedIndividualOverrides,
      addToast,
      dismissToast,
      login,
      logout,
      saveStudent,
      deleteStudent,
      saveBus,
      deleteBus,
      saveConductor,
      toggleConductorStatus,
      saveTrip,
      markAttendance,
      syncOfflineAttendance,
      updateFeatureCategory,
      toggleFeatureCategoryState,
      resetFeaturePolicies,
      saveIndividualFeatureOverrides,
      resetIndividualPermission,
      resetAllIndividualOverrides,
      updateAdminProfile,
      updateSchoolProfile,
      updatePreferences,
      resetDemoData,
    }),
    [
      route,
      navigate,
      selectedBusIdForNav,
      selectedRouteIdForNav,
      routeFilterForNav,
      state.auth,
      state.adminProfile,
      state.schoolProfile,
      state.preferences,
      state.featurePolicies,
      activeSchoolId,
      isBrowserOnline,
      isEffectivelyOffline,
      scopedBuses,
      scopedStudents,
      scopedConductors,
      scopedFleetManagers,
      scopedTrips,
      scopedRoutes,
      scopedAttendance,
      scopedOfflineQueue,
      scopedAlerts,
      scopedIndividualOverrides,
      addToast,
      dismissToast,
      login,
      logout,
      saveStudent,
      deleteStudent,
      saveBus,
      deleteBus,
      saveConductor,
      toggleConductorStatus,
      saveTrip,
      markAttendance,
      syncOfflineAttendance,
      updateFeatureCategory,
      toggleFeatureCategoryState,
      resetFeaturePolicies,
      saveIndividualFeatureOverrides,
      resetIndividualPermission,
      resetAllIndividualOverrides,
      updateAdminProfile,
      updateSchoolProfile,
      updatePreferences,
      resetDemoData,
    ]
  );

  return (
    <TransitContext.Provider value={value}>
      <TelemetryProvider
        refresh={refreshBackend}
        buses={state.buses}
        activeSchoolId={activeSchoolId}
        telemetryStreamEnabled={state.preferences.telemetryStreamEnabled}
        addToast={addToast}
      >
        <TelemetryBridge resetSignal={telemetryResetSignal} />
        <ToastStateContext.Provider value={toastStateValue}>{(state.auth.isAuthenticated || restoreToken) && connection!=='Connected' && <div role="status" className="fixed top-1 left-1/2 -translate-x-1/2 z-[100] bg-amber-100 text-amber-900 px-3 rounded">{connection}</div>}{children}</ToastStateContext.Provider>
      </TelemetryProvider>
    </TransitContext.Provider>
  );
};

export function useTransit(): TransitContextValue {
  const ctx = useContext(TransitContext);
  if (!ctx) {
    throw new Error('useTransit must be used within TransitProvider');
  }
  return ctx;
}
