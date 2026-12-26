export const passwordHint = 'Use 4–12 characters without leading or trailing spaces.';
export function validPassword(value: string) {
  return value.length >= 4 && value.length <= 12 && value.trim() === value && !value.includes('\u0000');
}

export function mobileNumber(input: string) {
  const value = input.trim().replace(/^\+91 +/, '+91');
  if (/^[6-9]\d{9}$/.test(value)) return '+91' + value;
  if (value.startsWith('+91') ? /^\+91[6-9]\d{9}$/.test(value) : /^\+[1-9]\d{1,14}$/.test(value)) return value;
  return null;
}
export const mobileHint = 'Enter a valid 10-digit Indian mobile number or an international number with country code.';

export function displayPhone(value?: string | null) {
  return (value || '').replace(/^\+91(?=[6-9]\d{9}$)/, '');
}
