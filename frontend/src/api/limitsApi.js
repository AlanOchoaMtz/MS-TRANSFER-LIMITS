import axios from 'axios';

/** Single Axios instance for MS-TRANSFER-LIMITS. Same origin: /api is proxied to the service. */
const http = axios.create({
  baseURL: '/api/v1',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
});

const accountPath = (accountId) => `/accounts/${encodeURIComponent(accountId)}`;

/** GET limits and today's consumption -> AccountLimitsResponse. */
export async function getLimits(accountId) {
  const { data } = await http.get(`${accountPath(accountId)}/limits`);
  return data;
}

/** PUT (create or replace) one channel's limits -> ChannelLimitStatus. */
export async function updateLimit(accountId, channel, { perOperationLimit, dailyLimit }) {
  const { data } = await http.put(`${accountPath(accountId)}/limits/${channel}`, {
    perOperationLimit,
    dailyLimit,
  });
  return data;
}

/** POST validate a transfer and consume the daily limit -> TransferValidationResponse. */
export async function validateTransfer(accountId, { channel, amount }) {
  const { data } = await http.post(`${accountPath(accountId)}/transfer-validations`, {
    channel,
    amount,
  });
  return data;
}

/**
 * Normalizes any Axios error into the RFC 9457 shape the service returns
 * ({ status, title, detail, code, traceId }), including network failures and timeouts.
 */
export function toProblem(error) {
  const body = error?.response?.data;
  if (body && typeof body === 'object' && 'status' in body) {
    return body;
  }
  if (error?.response) {
    return { status: error.response.status, title: error.response.statusText || 'Request failed' };
  }
  return {
    status: 0,
    title: error?.code === 'ECONNABORTED' ? 'Request timed out' : 'Service unreachable',
    detail: 'Check that the API is running (docker compose up).',
  };
}
