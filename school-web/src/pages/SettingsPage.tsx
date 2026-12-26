import React, { useMemo, useState } from 'react';
import { ArrowRight, ChevronDown, Loader2, LogOut, MapPin, RotateCcw, SlidersHorizontal } from 'lucide-react';
import { FeatureLockedNotice } from '../components/FeatureLockedNotice';
import { Modal } from '../components/Modal';
import {
  computeCategoryState,
  isFeaturePermissionActive,
} from '../store/featurePolicies';
import { useTransit } from '../store/TransitContext';

function SettingsGroup({title,children}: {title: string; children: React.ReactNode}) {
  return (
    <details className="group bg-surface border border-outline-variant rounded-lg">
      <summary className="flex items-center justify-between gap-3 p-gutter-lg cursor-pointer rounded-lg font-title text-title-md hover:bg-surface-container-low">
        {title}
        <ChevronDown className="w-5 h-5 shrink-0 text-primary group-open:rotate-180" aria-hidden="true" />
      </summary>
      <div className="flex flex-col gap-gutter-md px-gutter-lg pb-gutter-lg">{children}</div>
    </details>
  );
}

const choiceStyle = 'border border-outline-variant rounded-lg px-3 py-2 text-body-sm bg-surface min-w-28';

export const SettingsPage: React.FC = () => {
  const {
    adminProfile,
    schoolProfile,
    raw,
    preferences,
    featurePolicies,
    updateAdminProfile,
    updateSchoolProfile,
    updatePreferences,
    resetDemoData,
    navigate,
    logout,
    addToast,
  } = useTransit();

  const [name, setName] = useState(adminProfile.name);
  const [email, setEmail] = useState(adminProfile.email);
  const [phone, setPhone] = useState(adminProfile.phone);

  const [schoolName, setSchoolName] = useState(schoolProfile.name);
  const [address, setAddress] = useState(schoolProfile.address);
  const [position, setPosition] = useState<{latitude: number; longitude: number} | null>(null);
  const [locating, setLocating] = useState(false);
  const location = position ?? raw?.school;
  const coordinates = location?.latitude != null && location?.longitude != null
    ? `${Number(location.latitude).toFixed(6)}, ${Number(location.longitude).toFixed(6)}`
    : '—';

  const locateSchool = () => {
    if (!navigator.geolocation || !window.isSecureContext) {
      addToast('Open the dashboard on HTTPS or localhost to use location.', 'error');
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      ({ coords: { latitude, longitude } }) => {
        setPosition({ latitude, longitude });
        setLocating(false);
      },
      error => {
        setLocating(false);
        addToast(error.code === 1 ? 'Allow location access and try again.' :
          error.code === 3 ? 'Location request timed out. Please try again.' : 'Location unavailable. Please try again.', 'error');
      },
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 }
    );
  };

  const [resetConfirmOpen, setResetConfirmOpen] = useState(false);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingSchool, setSavingSchool] = useState(false);
  const [isResetting, setIsResetting] = useState(false);

  const handleSaveProfile = (e: React.FormEvent) => {
    e.preventDefault();
    if (savingProfile) return;
    if (!name.trim() || !email.trim()) {
      addToast('Administrator name and email are required', 'error');
      return;
    }
    setSavingProfile(true);
    updateAdminProfile({ name: name.trim(), email: email.trim(), phone: phone.trim() });
    window.setTimeout(() => setSavingProfile(false), 280);
  };

  const handleSaveSchool = async (e: React.FormEvent) => {
    e.preventDefault();
    if (savingSchool || locating) return;
    if (!schoolName.trim()) {
      addToast('School name is required', 'error');
      return;
    }
    setSavingSchool(true);
    try {
      const result = await updateSchoolProfile({ name: schoolName.trim(), address: address.trim(), ...position });
      if (result.ok) setPosition(null);
    } finally {
      setSavingSchool(false);
    }
  };

  const handleRefresh = () => {
    if (isResetting) return;
    setIsResetting(true);
    resetDemoData();
    setResetConfirmOpen(false);
    setIsResetting(false);
  };

  const adminSettingsEnabled = isFeaturePermissionActive(
    featurePolicies,
    'schoolDashboard',
    'administrativeSettings',
    'schoolDashboard'
  );

  const policySummary = useMemo(() => {
    const enabled = featurePolicies.filter((c) => computeCategoryState(c) === 'ENABLED').length;
    const partial = featurePolicies.filter(
      (c) => computeCategoryState(c) === 'PARTIALLY_ENABLED'
    ).length;
    const disabled = featurePolicies.filter((c) => computeCategoryState(c) === 'DISABLED').length;
    return { enabled, partial, disabled };
  }, [featurePolicies]);

  return (
    <div className="p-gutter-md lg:p-gutter-lg flex flex-col gap-section max-w-4xl w-full mx-auto">
      <div>
        <p className="font-body text-body-sm text-on-surface-variant">System Settings</p>
        <h1 className="font-headline text-headline-lg text-on-surface mt-0.5">Settings</h1>
        <p className="font-body text-body-md text-on-surface-variant mt-1">
          Manage your administrator profile, school details, appearance, and system-wide feature policies.
        </p>
      </div>

      {/* System Settings -> Feature Management Shortcut */}
      <SettingsGroup title="Feature Management">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3.5 min-w-0">
          <div className="w-10 h-10 rounded-lg bg-primary-container text-on-primary-container flex items-center justify-center shrink-0">
            <SlidersHorizontal className="w-5 h-5" aria-hidden="true" />
          </div>
          <div className="min-w-0">
            <p className="font-body text-body-sm text-on-surface-variant mt-0.5">
              Centrally enable, disable, or partially configure features across School Dashboard, Bus App, Parent App, and Fleet Manager.
            </p>
            <p className="font-mono text-mono-sm tabular-nums text-on-surface-variant mt-1.5">
              {policySummary.enabled} Enabled · {policySummary.partial} Partially Enabled ·{' '}
              {policySummary.disabled} Disabled
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => navigate('feature-management')}
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] shrink-0 self-start sm:self-center focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
        >
          <span>Manage Features</span>
          <ArrowRight className="w-4 h-4" aria-hidden="true" />
        </button>
        </div>
      </SettingsGroup>

      {!adminSettingsEnabled ? (
        <FeatureLockedNotice
          compact
          title="General Administrative Settings are Restricted"
          description="Profile, school directory details, and preference editing are currently disabled by Feature Control policy."
          policyLabel="School Dashboard Control · General Administrative Settings"
        />
      ) : (
        <>
          {/* 1. Administrator Profile */}
      <SettingsGroup title="Administrator Profile">
        <form onSubmit={handleSaveProfile} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label htmlFor="set-admin-name" className="block font-label text-label-md text-on-surface mb-1">
              Full Name
            </label>
            <input
              id="set-admin-name" readOnly
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full rounded border border-outline-variant bg-surface text-on-surface px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label htmlFor="set-admin-role" className="block font-label text-label-md text-on-surface mb-1">
              Role
            </label>
            <input
              id="set-admin-role"
              type="text"
              value={adminProfile.role}
              readOnly
              className="w-full rounded border border-outline-variant px-3 py-2 text-body-md bg-surface-container-low text-on-surface-variant focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label htmlFor="set-admin-email" className="block font-label text-label-md text-on-surface mb-1">
              Email Address
            </label>
            <input
              id="set-admin-email" readOnly
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded border border-outline-variant bg-surface text-on-surface px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label htmlFor="set-admin-phone" className="block font-label text-label-md text-on-surface mb-1">
              Phone Number
            </label>
            <input
              id="set-admin-phone" readOnly
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              className="w-full rounded border border-outline-variant bg-surface text-on-surface px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="sm:col-span-2 flex justify-end">
            <button
              type="submit"
              disabled title="Administrator accounts are managed by the server"
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-70"
            >
              {savingProfile && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
              <span>{savingProfile ? 'Saving...' : 'Save Profile'}</span>
            </button>
          </div>
        </form>
      </SettingsGroup>

      {/* 2. School Information */}
      <SettingsGroup title="School Information">
        <form onSubmit={handleSaveSchool} className="flex flex-col gap-4 sm:[&>div:has(label)]:grid sm:[&>div:has(label)]:grid-cols-[8rem_1fr] sm:[&>div:has(label)]:items-center">
          <div>
            <label htmlFor="set-school-name" className="block font-label text-label-md text-on-surface mb-1">
              School Name
            </label>
            <input
              id="set-school-name"
              type="text"
              value={schoolName}
              onChange={(e) => setSchoolName(e.target.value)}
              className="w-full rounded border border-outline-variant bg-surface text-on-surface px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div>
            <label htmlFor="set-school-id" className="block font-label text-label-md text-on-surface mb-1">
              School ID
            </label>
            <input
              id="set-school-id"
              type="text"
              value={schoolProfile.displayCode || '—'}
              readOnly
              className="w-full rounded border border-outline-variant px-3 py-2 font-mono text-mono-sm bg-surface-container-low text-on-surface-variant focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="sm:col-span-2">
            <label htmlFor="set-school-addr" className="block font-label text-label-md text-on-surface mb-1">
              Address
            </label>
            <input
              id="set-school-addr"
              type="text"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              className="w-full rounded border border-outline-variant bg-surface text-on-surface px-3 py-2 text-body-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            />
          </div>
          <div className="flex items-center gap-3 flex-wrap">
            <button type="button" onClick={locateSchool} disabled={savingSchool || locating}
              title="Use your device location while at the school, then save the school information"
              className="inline-flex items-center gap-2 rounded border border-outline-variant px-3 py-2 font-label text-label-lg text-primary hover:bg-primary-container disabled:opacity-70">
              {locating ? <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" /> : <MapPin className="w-4 h-4" aria-hidden="true" />}
              Locate School
            </button>
            <output aria-label="School coordinates" className="font-mono text-mono-sm tabular-nums">{coordinates}</output>
          </div>
          <div className="flex justify-end">
            <button
              type="submit"
              disabled={savingSchool || locating}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary font-label text-label-lg hover:bg-primary-navy active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-70"
            >
              {savingSchool && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
              <span>{savingSchool ? 'Saving...' : 'Save School Info'}</span>
            </button>
          </div>
        </form>
      </SettingsGroup>

      {/* 3. Appearance */}
      <SettingsGroup title="Appearance">
        <div className="border-b border-outline-variant pb-3">
          <p className="font-body text-body-sm text-on-surface-variant mt-0.5">
            Choose a calm light or dark workspace theme across all dashboard pages and maps.
          </p>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 py-1">
          <div>
            <p className="font-title text-title-sm text-on-surface">Dashboard Theme</p>
            <p className="font-body text-body-sm text-on-surface-variant">
              Currently using {preferences.darkMode ? 'Dark Mode' : 'Light Mode'}. Saved automatically on this browser.
            </p>
          </div>

          <select aria-label="Dashboard theme" className={choiceStyle}
            value={preferences.darkMode ? 'dark' : 'light'}
            onChange={e => {
              updatePreferences({ darkMode: e.target.value === 'dark' });
              addToast('Dashboard theme updated', 'info');
            }}>
            <option value="light">Light</option>
            <option value="dark">Dark</option>
          </select>
        </div>
      </SettingsGroup>

      {/* 4. Account Settings */}
      <SettingsGroup title="Account Settings">
        <label className="flex flex-wrap items-center justify-between py-2 cursor-pointer gap-4">
          <div>
            <p className="font-title text-title-sm text-on-surface">
              Delay &amp; Route Alert Notifications
            </p>
            <p className="font-body text-body-sm text-on-surface-variant">
              Receive instant alerts when a bus runs more than 5 minutes behind schedule.
            </p>
          </div>
          <select className={choiceStyle} value={preferences.delayAlerts ? 'on' : 'off'}
            onChange={e => {
              updatePreferences({ delayAlerts: e.target.value === 'on' });
              addToast('Notification preference updated');
            }}>
            <option value="on">On</option>
            <option value="off">Off</option>
          </select>
        </label>
        <label className="flex flex-wrap items-center justify-between py-2 border-t border-outline-variant cursor-pointer gap-4">
          <div>
            <p className="font-title text-title-sm text-on-surface">
              Daily Attendance Sync Summary
            </p>
            <p className="font-body text-body-sm text-on-surface-variant">
              Show morning and afternoon boarding summaries in the top notification panel.
            </p>
          </div>
          <select className={choiceStyle} value={preferences.dailySyncSummary ? 'on' : 'off'}
            onChange={e => {
              updatePreferences({ dailySyncSummary: e.target.value === 'on' });
              addToast('Sync summary preference updated');
            }}>
            <option value="on">On</option>
            <option value="off">Off</option>
          </select>
        </label>
        <p>GPS and ETA updates use confirmed server data.</p>
      </SettingsGroup>
        </>
      )}

      {/* 5. Refresh server data & Logout */}
      <SettingsGroup title="Session &amp; Storage">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <p className="font-body text-body-sm text-on-surface-variant">
            Refresh current school records or sign out of the administrator portal.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={() => setResetConfirmOpen(true)}
            className="inline-flex items-center gap-2 px-4 py-2 rounded bg-surface border border-outline-variant text-on-surface font-label text-label-lg hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <RotateCcw className="w-4 h-4" aria-hidden="true" />
            <span>Refresh server data</span>
          </button>
          <button
            type="button"
            onClick={logout}
            className="inline-flex items-center gap-2 px-4 py-2 rounded bg-error text-on-error font-label text-label-lg hover:opacity-95 active:scale-[0.97] transition-[opacity,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <LogOut className="w-4 h-4" aria-hidden="true" />
            <span>Logout</span>
          </button>
        </div>
        </div>
      </SettingsGroup>

      <Modal
        open={resetConfirmOpen}
        onClose={() => setResetConfirmOpen(false)}
        title="Refresh server data?"
        maxWidthClass="max-w-md"
        footer={
          <>
            <button
              type="button"
              onClick={() => setResetConfirmOpen(false)}
              className="px-4 py-2 rounded bg-surface border border-outline-variant font-label text-label-lg text-on-surface hover:bg-surface-container-low active:scale-[0.97] transition-[background-color,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={isResetting}
              onClick={handleRefresh}
              className="inline-flex items-center gap-2 px-4 py-2 rounded bg-error text-on-error font-label text-label-lg hover:opacity-95 active:scale-[0.97] transition-[opacity,transform] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60"
            >
              {isResetting && <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />}
              <span>{isResetting ? 'Refreshing...' : 'Refresh data'}</span>
            </button>
          </>
        }
      >
        <p className="font-body text-body-md text-on-surface-variant">
          Reload the latest school data and leave existing browser records untouched.
        </p>
      </Modal>
    </div>
  );
};
