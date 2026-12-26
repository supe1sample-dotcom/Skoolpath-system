import { api, session } from './backend';
import type { ImportEntity, PreviewRow } from '../utils/importPreview';

// A single context commit wraps the import. Refresh the snapshot once after all writes.
export async function submitSpreadsheet(
  entity: ImportEntity,
  rows: PreviewRow[],
  onProgress: (done: number) => void,
  signal: AbortSignal
) {
  const token = session()?.token;
  function checkSession() {
    if (signal.aborted) throw Error('Import stopped.');
    if (!token || session()?.token !== token) throw Error('School session changed.');
  }
  let done = 0;
  if (entity === 'students') {
    for (let offset = 0; offset < rows.length; offset += 100) {
      checkSession();
      const batch = rows.slice(offset, offset + 100);
      const result = await api('/student-import', 'POST', {rows: batch.map(row => row.payload)});
      if (!result.valid || result.imported !== batch.length) throw Error('Could not confirm the student batch.');
      done += batch.length;
      onProgress(done);
    }
    return;
  }
  const path = entity === 'buses' ? '/buses' : entity === 'trips' ? '/trip-templates' : '/users';
  for (const row of rows) {
    checkSession();
    await api(path, 'POST', row.payload);
    onProgress(++done);
  }
}
