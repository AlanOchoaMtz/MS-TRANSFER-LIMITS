export const CHANNELS = ['MOBILE_APP', 'WEB', 'BRANCH'];

export const CHANNEL_LABELS = { MOBILE_APP: 'Mobile app', WEB: 'Web', BRANCH: 'Branch' };

const mxn = new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' });

export const money = (value) => mxn.format(Number(value));

/** Same rule as the API: positive, at most 2 decimals. Returns an error message or null. */
export function amountError(raw, label) {
  if (raw === '' || raw == null) return `${label} is required.`;
  if (!/^\d+(\.\d{1,2})?$/.test(String(raw))) return `${label} must be a positive number with at most 2 decimals.`;
  if (Number(raw) <= 0) return `${label} must be greater than 0.`;
  return null;
}
