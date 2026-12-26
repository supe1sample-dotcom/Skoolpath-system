import { InitialPassword, PasswordAction } from '../components/PasswordAction';
import { displayPhone, mobileHint, mobileNumber, passwordHint, validPassword } from '../utils/accountValidation';
import React, { useState } from 'react';
import { Plus } from 'lucide-react';
import { Modal } from '../components/Modal';
import { api } from '../store/backend';
import { useTransit } from '../store/TransitContext';

type Manager = {
  id: string;
  display_code: string;
  full_name: string;
  phone_number: string | null;
  role: string;
  is_active: boolean;
  fleet_phone_confirmed: boolean;
};
type Action = { kind: 'Add' } | { kind: 'Edit' | 'Delete' | 'Restore'; person: Manager };
const field = 'mt-1 block w-full rounded border border-outline-variant bg-surface px-3 py-2 text-body-sm focus-visible:ring-2 focus-visible:ring-primary';
const primary = 'inline-flex items-center justify-center gap-2 rounded-lg bg-primary px-4 py-2 font-label text-on-primary disabled:opacity-50';
const secondary = 'rounded-lg border border-outline-variant px-3 py-2 text-label-md hover:bg-surface-container-low';

export default function FleetManagersPage() {
  const { raw, commit } = useTransit();
  const [query, setQuery] = useState('');
  const [action, setAction] = useState<Action | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const managers: Manager[] = (raw?.users ?? []).filter((user: Manager) => user.role === 'fleet_manager');
  const visible = managers.filter(person =>
    [person.display_code, person.full_name, person.phone_number].join(' ').toLowerCase().includes(query.trim().toLowerCase())
  ).sort((a,b) => a.full_name.localeCompare(b.full_name));
  const current = action && action.kind !== 'Add' ? action.person : undefined;
  function open(next: Action | null) {
    if (!busy) {
      setError('');
      setAction(next);
    }
  }
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!action || busy) return;
    const data = new FormData(event.currentTarget);
    const value = (key: string) => String(data.get(key) ?? '');
    const profile = { full_name: value('name').trim(), phone_number: mobileNumber(value('phone')) };
    if ((action.kind === 'Add' || action.kind === 'Edit') && !profile.full_name) return setError('Full name is required.');
    if (action.kind === 'Add' && !validPassword(value('password'))) return setError(passwordHint);
    if ((action.kind === 'Add' || action.kind === 'Edit') && !profile.phone_number) return setError(mobileHint);
    setBusy(true);
    setError('');
    const result = await commit(async () => {
      if (action.kind === 'Add') {
        return api('/users', 'POST', { ...profile, role: 'fleet_manager', password: value('password') });
      }
      const path = '/fleet-managers/' + action.person.id;
      if (action.kind === 'Edit') {
        const changedPhone = !action.person.fleet_phone_confirmed || profile.phone_number !== action.person.phone_number;
        return api(path, 'PATCH', changedPhone ? profile : { full_name: profile.full_name });
      }
      return api(path, 'PATCH', { is_active: action.kind === 'Restore' });
    });
    setBusy(false);
    if (result.ok) setAction(null);
    else setError(result.error || 'Unable to save changes.');
  }
  return (
    <div className="space-y-5">
      <section className="flex flex-wrap items-end justify-between gap-3">
        <label className="w-full max-w-md text-label-md">Search fleet managers
          <input type="search" value={query} onChange={e => setQuery(e.target.value)} className={field} placeholder="Name, manager code, or phone" />
        </label>
        <button className={primary} onClick={() => open({ kind: 'Add' })}><Plus size={18} /> Add Fleet Manager</button>
      </section>
      <section className="divide-y divide-outline-variant rounded-xl border border-outline-variant bg-surface">
        {!visible.length && <p className="p-6 text-on-surface-variant">{query ? 'No matching fleet managers.' : 'No fleet managers yet.'}</p>}
        {visible.map(person => (
          <article key={person.id} className="flex flex-wrap items-center justify-between gap-4 p-5">
            <div className="min-w-0 space-y-1 [overflow-wrap:anywhere]">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="text-title-sm font-semibold">{person.full_name}</h2>
                <span className="rounded-full bg-primary-container px-2 py-1 font-mono text-label-md text-on-primary-container">Username {person.display_code}</span>
                <span className="text-label-md">{person.is_active ? 'Active' : 'Inactive'}</span>
              </div>
              <p className="text-body-sm text-on-surface-variant">{displayPhone(person.phone_number) || 'Phone unavailable'}</p>
              {!person.fleet_phone_confirmed && <p className="text-label-md">Edit to confirm this number.</p>}
            </div>
            <div className="flex flex-wrap gap-2">
              {person.is_active && <PasswordAction resource="fleet-managers" id={person.id} name={person.full_name} code={person.display_code} />}
              {(person.is_active ? ['Edit', 'Delete'] as const : ['Restore'] as const).map(kind =>
                <button key={kind} className={secondary} onClick={() => open({ kind, person })}>{kind}</button>
              )}
            </div>
          </article>
        ))}
      </section>
      <Modal open={!!action} onClose={() => open(null)}
        title={(action?.kind || '') + ' Fleet Manager'}
        subtitle={current?.full_name}>
        {action && <form onSubmit={submit} className="space-y-4 text-body-sm">
          {(action.kind === 'Add' || action.kind === 'Edit') && <>
            <label className="block">Full name<input required name="name" maxLength={255} defaultValue={current?.full_name} className={field} /></label>
            <label className="block">Registered mobile number
              <input required type="tel" name="phone" placeholder="9876543210" defaultValue={displayPhone(current?.phone_number)} className={field} />
            </label>
            {action.kind === 'Add' && <InitialPassword />}
            <p>Sign in with the school code, Fleet Manager ID and password.</p>
            <label className="flex gap-2"><input type="checkbox" required /> I confirmed this number with the manager.</label>
          </>}
          {action.kind === 'Delete' && <p>Remove this manager’s school access and sign them out? Historical records will remain available.</p>}
          {action.kind === 'Restore' && <p>Restore this manager’s access to your school?</p>}
          {error && <p role="alert" className="text-error">{error}</p>}
          <div className="flex justify-end gap-2">
            <button type="button" disabled={busy} onClick={() => open(null)} className={secondary}>Cancel</button>
            <button type="submit" disabled={busy} className={primary}>{busy ? 'Saving…' : action.kind === 'Edit' ? 'Save changes' : action.kind}</button>
          </div>
        </form>}
      </Modal>
    </div>
  );
}
