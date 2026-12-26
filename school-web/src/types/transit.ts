export type AppRoute =
  | 'dashboard'
  | 'students'
  | 'buses'
  | 'conductors'
  | 'fleetManagers'
  | 'trips'
  | 'live-tracking'
  | 'attendance'
  | 'routes'
  | 'import-export'
  | 'import-export-excel'
  | 'alerts'
  | 'settings'
  | 'feature-management'
  | 'login'
  | 'forgot-password'
  | 'reset-password'
  | 'not-found';

export type BusStatus = 'Online' | 'Inactive' | 'Offline';
export type TripType = 'Pickup' | 'Drop';
export type TripStatus = 'Active' | 'Inactive';
export type AttendanceStatus = 'Present (Boarded)' | 'Yet to Board' | 'Absent';
export type AlertType =
  | 'GPS Problem'
  | 'Bus Inactive'
  | 'Bus Reconnected'
  | 'Trip Started'
  | 'Trip Ended'
  | 'Attendance Pending'
  | 'Attendance Synced';

export type StudentTrip = {trip_template_id:string; assigned_route_stop_id:string};
export interface Student {
  assignments?: StudentTrip[];
  tripCodes?: string[];
  stopNames?: string[];
  buses?: string[];
  stopId?: string;
  tripTemplateId?: string;
  id: string;
  school_id: string;
  name: string;
  adm: string;
  grade: string;
  section: string;
  bus: string;
  stop: string;
  parent: string;
  phone: string;
}

export interface Bus {
  id: string;
  school_id: string;
  number: string;
  reg: string;
  device: string;
  capacity: number;
  status: BusStatus;
  location: string;
  etaMinutes: number | null;
  etaAvailability?: string;
  x: number;
  y: number;
  telemetrySource: 'Simulated Telemetry' | 'Last Known Position';
  lastPing: string;
}

export interface Conductor {
  tripIds?: string[];
  tripCodes?: string[];
  displayCode?: string;
  id: string;
  school_id: string;
  name: string;
  phone: string;
  bus: string;
  status: 'Active' | 'Disabled';
  history: string[];
}

export interface Trip {
  conductorId?: string;
  recordedStops?: string[];
  displayCode?: string;
  id: string;
  school_id: string;
  name: string;
  type: TripType;
  route: string;
  bus: string;
  conductor: string;
  status: TripStatus;
  scheduledTime: string;
  date: string;
}

export interface RouteStop {
  id: string;
  name: string;
  timeOffset: string;
  distanceKm: number;
  x: number;
  y: number;
}

export interface RouteInfo {
  id: string;
  school_id: string;
  name: string;
  type: 'Pickup & Drop' | 'Pickup Only' | 'Drop Only';
  bus: string;
  assignedTrips: string;
  distanceKm: number;
  color: string;
  stops: RouteStop[];
}

export interface AttendanceRecord {
  pickup?: string;
  drop?: string;
  editableLeg?: 'pickup' | 'drop';
  dropBus?: string;
  pickupTime?: string;
  dropTime?: string;
  id: string;
  school_id: string;
  studentId: string;
  adm: string;
  name: string;
  grade: string;
  section: string;
  bus: string;
  date: string;
  status: AttendanceStatus;
  time: string;
  synced: boolean;
}

export interface OfflineAttendanceMutation {
  id: string;
  school_id: string;
  studentId: string;
  date: string;
  status: AttendanceStatus;
  time: string;
  queuedAt: string;
}

export interface HistoricalAlert {
  id: string;
  school_id: string;
  title: string;
  desc: string;
  bus: string;
  date: string;
  time: string;
  type: AlertType;
}

export interface AdminProfile {
  name: string;
  role: string;
  email: string;
  phone: string;
  initials: string;
}

export interface SchoolProfile {
  displayCode?: string;
  school_id: string;
  name: string;
  address: string;
}

export interface AccountPreferences {
  delayAlerts: boolean;
  dailySyncSummary: boolean;
  telemetryStreamEnabled: boolean;
  simulateOfflineAttendance: boolean;
  darkMode: boolean;
}

export interface AuthState {
  isAuthenticated: boolean;
  schoolCode: string;
  username: string;
  rememberMe: boolean;
}

export interface ToastItem {
  id: string;
  message: string;
  variant: 'success' | 'warning' | 'error' | 'info';
  durationMs?: number;
}

export type TargetAppId = 'schoolDashboard' | 'busApp' | 'parentApp' | 'fleetManager';

export type FeatureOperationalState = 'ENABLED' | 'PARTIALLY_ENABLED' | 'DISABLED';

export type FeatureCategoryId =
  | 'attendance'
  | 'liveGps'
  | 'eta'
  | 'conductor'
  | 'conductorCalling'
  | 'parentApp'
  | 'fleetManager'
  | 'schoolDashboard';

export interface FeaturePermissionItem {
  effective?: boolean;
  key: string;
  label: string;
  description: string;
  group: string;
  enabled: boolean;
  locked?: boolean;
  lockReason?: string;
}

export interface FeaturePolicyCategory {
  id: FeatureCategoryId;
  name: string;
  description: string;
  affectedApps: TargetAppId[];
  appPermissions: Partial<Record<TargetAppId, boolean>>;
  permissions: FeaturePermissionItem[];
  lastUpdated: string;
  updatedBy: string;
  sharedNote?: string;
}

export interface FleetManager {
  displayCode?: string;
  id: string;
  school_id: string;
  name: string;
  phone: string;
  zone: string;
  status: 'Active' | 'Disabled';
}

export type IndividualEntityType = 'student' | 'conductor' | 'fleetManager';

export type FeatureEntityFilter = 'general' | IndividualEntityType;

export interface IndividualFeatureOverride {
  id: string;
  school_id: string;
  entityType: IndividualEntityType;
  entityId: string;
  permissionKey: string;
  enabled: boolean;
}

export interface IndividualSettingChangeRow {
  overrideId: string;
  school_id: string;
  entityType: IndividualEntityType;
  entityTypeLabel: 'Student' | 'Conductor' | 'Fleet Manager';
  entityId: string;
  entityName: string;
  entitySecondaryId: string;
  categoryId: FeatureCategoryId;
  permissionKey: string;
  settingLabel: string;
  globalDefault: boolean;
  individualSetting: boolean;
}

