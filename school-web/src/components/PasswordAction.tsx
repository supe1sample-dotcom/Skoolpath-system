import React, { useState } from 'react';
import { KeyRound } from 'lucide-react';
import { Modal } from './Modal';
import { api, session } from '../store/backend';
import { useTransit } from '../store/TransitContext';
import { validPassword, passwordHint } from '../utils/accountValidation';

type Account = { resource: 'conductors' | 'students' | 'fleet-managers'; id: string; name: string; code?: string };

export function InitialPassword() {
  const [shown, setShown] = useState(false);
  return <div>
    <label htmlFor="initial-password">Password</label>
    <div className="flex items-center gap-2">
      <input required id="initial-password" name="password" autoComplete="new-password"
        type={shown ? 'text' : 'password'} className="min-w-0 flex-1 border rounded p-2" />
      <button type="button" className="text-primary min-h-11" aria-label={shown ? 'Hide password' : 'Show password'}
        onClick={() => setShown(!shown)}>{shown ? 'Hide' : 'Show'}</button>
    </div>
    <p className="text-body-sm">{passwordHint}</p>
  </div>;
}

export function PasswordAction(account: Account) {
  const [open, setOpen] = useState(false);
  if (session()?.role !== 'school_admin') return null;
  return <>
    <button type="button" title="Change Password" aria-label={'Change Password for ' + (account.name || account.code || account.id)}
      onClick={() => setOpen(true)}
      className="inline-flex items-center justify-center p-2 rounded min-h-11 min-w-11 sm:min-h-0 sm:min-w-0 hover:bg-surface-container hover:text-primary focus-visible:ring-2 focus-visible:ring-primary">
      <KeyRound className="w-4 h-4" aria-hidden="true" />
    </button>
    {open && <ChangePassword {...account} close={() => setOpen(false)} />}
  </>;
}

function ChangePassword({resource, id, name, code, close}: Account & {close: () => void}) {
  const {commit, addToast} = useTransit();
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [shown, setShown] = useState<Record<string, boolean>>({});

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) return;
    const data = new FormData(event.currentTarget);
    const password = String(data.get('New Password') || '');
    if (!validPassword(password)) return setError(passwordHint);
    if (password !== data.get('Confirm New Password')) return setError('Passwords do not match.');
    setSaving(true);
    setError('');
    const result = await commit(() => api('/' + resource + '/' + id + '/reset-credential', 'POST', {password}));
    if (result.ok) {
      addToast('Password changed', 'success');
      close();
      return;
    }
    setSaving(false);
    setError(result.error || 'Unable to change password.');
  }

  return <Modal open onClose={() => !saving && close()} title="Change Password"
    subtitle={[name, code || id].filter(Boolean).join(' · ')} maxWidthClass="max-w-md">
    <form onSubmit={submit} className="space-y-4 text-body-sm">
      {['New Password', 'Confirm New Password'].map(name => <div key={name}>
        <label htmlFor={name.replaceAll(' ', '-')}>{name}</label>
        <div className="flex items-center gap-2">
          <input required disabled={saving} id={name.replaceAll(' ', '-')} name={name} autoComplete="new-password"
            type={shown[name] ? 'text' : 'password'} className="min-w-0 flex-1 border rounded p-2" />
          <button type="button" disabled={saving} aria-label={(shown[name] ? 'Hide ' : 'Show ') + name}
            className="text-primary min-h-11" onClick={() => setShown({...shown, [name]: !shown[name]})}>
            {shown[name] ? 'Hide' : 'Show'}
          </button>
        </div>
      </div>)}
      <p>{passwordHint}</p>
      {error && <p role="alert" className="text-error">{error}</p>}
      <div className="flex flex-wrap justify-end gap-3">
        <button type="button" disabled={saving} onClick={close}>Cancel</button>
        <button disabled={saving} className="bg-primary text-on-primary rounded px-4 py-2">
          {saving ? 'Saving…' : 'Save Password'}
        </button>
      </div>
    </form>
  </Modal>;
}
