const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const fail = (status, code, message) => Object.assign(new Error(message), { status, code });
const required = (value, name) => { if (typeof value !== 'string' || !value.trim()) throw fail(400, 'INVALID_INPUT', `${name} is required`); return value.trim(); };
const id = (value, name) => { if (typeof value !== 'string' || !uuid.test(value ?? '')) throw fail(400, 'INVALID_INPUT', `${name} must be a UUID`); return value; };
const must = (condition, status = 403, message = 'Forbidden') => { if (!condition) throw fail(status, status === 403 ? 'FORBIDDEN' : 'CONFLICT', message); };
function page(query) {
  const {limit='200',offset='0'} = query;
  if (![limit,offset].every(n=>typeof n==='string' && /^\d+$/.test(n)) ||
      +limit<1 || +limit>200 || +offset>9999999) throw fail(400,'INVALID_INPUT','Invalid page');
  return [+limit,+offset];
}


export { uuid, fail, required, id, must, page };
