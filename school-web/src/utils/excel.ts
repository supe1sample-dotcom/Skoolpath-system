export async function exportRowsToExcel(
  filename: string,
  sheetName: string,
  rows: Record<string, string | number>[]
): Promise<void> {
  const XLSX = await import('xlsx');
  const worksheet = XLSX.utils.json_to_sheet(rows);
  const passwordColumn = Object.keys(rows[0] || {}).indexOf('Password');
  if (passwordColumn >= 0 && rows.length === 1 && rows[0].Password === '') {
    const admission = Object.keys(rows[0]).indexOf('Admission Number');
    for (let r = 1; r <= 1000; r++) {
      if (admission >= 0) worksheet[XLSX.utils.encode_cell({r, c: admission})] = {t: 's', v: '', z: '@'};
      worksheet[XLSX.utils.encode_cell({r, c: passwordColumn})] = {t: 's', v: '', z: '@'};
    }
    const range = XLSX.utils.decode_range(worksheet['!ref']!);
    range.e.r = 1000;
    worksheet['!ref'] = XLSX.utils.encode_range(range);
  }
  const workbook = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(workbook, worksheet, sheetName);
  XLSX.writeFile(workbook, filename);
}

export async function exportRowsToCsv(
  filename: string,
  rows: Record<string, string | number>[]
): Promise<void> {
  const XLSX = await import('xlsx');
  const worksheet = XLSX.utils.json_to_sheet(rows);
  const csv = XLSX.utils.sheet_to_csv(worksheet);
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

export async function parseSpreadsheetFile(
  file: File
): Promise<Record<string, string>[]> {
  const XLSX = await import('xlsx');
  const buffer = await file.arrayBuffer();
  // Treat CSV cells as text so leading zeroes and international phone prefixes survive.
  const workbook = XLSX.read(buffer, { type: 'array', raw: true });
  const firstSheetName = workbook.SheetNames[0];
  if (!firstSheetName) {
    return [];
  }
  const sheet = workbook.Sheets[firstSheetName];
  if (!sheet['!ref']) return [];
  const {s: start, e: end} = XLSX.utils.decode_range(sheet['!ref']);
  const passwordColumns = new Map<string, number>();
  for (let c = start.c; c <= end.c; c++) {
    const key = String(sheet[XLSX.utils.encode_cell({r: start.r, c})]?.v ?? '');
    if (/^(initial)?password$/i.test(key.replace(/[^a-z0-9]/gi, ''))) {
      if (passwordColumns.size) throw Error('Duplicate password columns.');
      passwordColumns.set(key, c);
    }
  }
  const rawRows = XLSX.utils.sheet_to_json<Record<string, unknown>>(sheet, {
    defval: '',
    raw: false,
  });
  return rawRows.map((row) => {
    const normalized: Record<string, string> = Object.create(null);
    for (const [k, v] of Object.entries(row)) {
      const c = passwordColumns.get(k);
      if (c === undefined) {
        normalized[k.trim()] = String(v ?? '').trim();
      } else {
        // Use the literal source value. Formatted dates, numbers and formula results can look like passwords.
        const cell = sheet[XLSX.utils.encode_cell({r: Number(row.__rowNum__), c})];
        // Distinguish invalid cells from optional blank student credentials.
        normalized[k.trim()] = !cell ? '' : cell.t === 's' && !cell.f && !cell.F ? cell.v : '\u0000';
      }
    }
    return normalized;
  });
}
