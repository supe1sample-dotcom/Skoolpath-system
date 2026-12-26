export function apiError(error, _request, response, next) {
  if (response.headersSent) return next(error);
  const { status, ...body } = publicError(error);
  response.status(status).json({ error: body });
}

export function publicError(error) {
  if (error.status===503 && error.code==='DELIVERY_UNAVAILABLE') return {status:503,code:error.code,message:'OTP delivery not configured'};
  if (error.code==='23505' && ['active_student_roster','roster_capacity'].includes(error.constraint))
    return {status:409,code:'CONFLICT',message:error.constraint==='roster_capacity'?'Bus capacity exceeded':'Student already on another active trip'};
  const databaseMessages = { '23505': [409, 'Record already exists'], '23503': [400, 'Invalid record reference'], '23514': [400, 'Invalid record value'], '22P02': [400, 'Invalid input value'], '22008': [400, 'Invalid date or time'], '42501': [403, 'Forbidden'] };
  if (databaseMessages[error.code]) {
    const [status, message] = databaseMessages[error.code];
    return { status, code: 'DATABASE_ERROR', message };
  }
  if (Number.isInteger(error.status) && error.status >= 400 && error.status < 500 && /^[A-Z_]+$/.test(error.code ?? '')) {
    return { status: error.status, code: error.code, message: error.message };
  }
  return { status: 500, code: 'DATABASE_ERROR', message: 'Server error' };
}

