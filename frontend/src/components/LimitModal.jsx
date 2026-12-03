import { useState } from 'react';
import { toProblem, updateLimit } from '../api/limitsApi.js';
import { amountError, CHANNEL_LABELS } from '../format.js';
import ProblemAlert from './ProblemAlert.jsx';

/**
 * Edit an existing channel (status given) or add a new one (availableChannels given).
 * Validates like the API (positive, 2 decimals, per operation <= daily), then PUTs.
 */
export default function LimitModal({ accountId, status, availableChannels, onClose, onSaved }) {
  const editing = Boolean(status);
  const [channel, setChannel] = useState(status?.channel ?? availableChannels[0]);
  const [perOperationLimit, setPerOperationLimit] = useState(status ? String(status.perOperationLimit) : '');
  const [dailyLimit, setDailyLimit] = useState(status ? String(status.dailyLimit) : '');
  const [error, setError] = useState(null);
  const [problem, setProblem] = useState(null);
  const [saving, setSaving] = useState(false);

  const validate = () =>
    amountError(perOperationLimit, 'Per-operation limit') ??
    amountError(dailyLimit, 'Daily limit') ??
    (Number(perOperationLimit) > Number(dailyLimit) ? 'Per-operation limit must not exceed the daily limit.' : null);

  const submit = async (event) => {
    event.preventDefault();
    const message = validate();
    setError(message);
    setProblem(null);
    if (message) return;
    setSaving(true);
    try {
      await updateLimit(accountId, channel, {
        perOperationLimit: Number(perOperationLimit),
        dailyLimit: Number(dailyLimit),
      });
      onSaved();
    } catch (err) {
      setProblem(toProblem(err));
    } finally {
      setSaving(false);
    }
  };

  const input =
    'mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none';

  return (
    <div className="fixed inset-0 z-10 flex items-center justify-center bg-slate-900/40 p-4" onClick={onClose}>
      <form
        onSubmit={submit}
        onClick={(event) => event.stopPropagation()}
        className="w-full max-w-md space-y-4 rounded-xl bg-white p-6 shadow-xl"
        aria-modal="true"
        role="dialog"
      >
        <h3 className="text-lg font-semibold">
          {editing ? `Edit ${CHANNEL_LABELS[channel]} limits` : 'Add channel'}
          <span className="ml-2 font-mono text-sm font-normal text-slate-500">{accountId}</span>
        </h3>

        {!editing && (
          <label className="block text-sm font-medium">
            Channel
            <select value={channel} onChange={(event) => setChannel(event.target.value)} className={input}>
              {availableChannels.map((c) => (
                <option key={c} value={c}>
                  {CHANNEL_LABELS[c]}
                </option>
              ))}
            </select>
          </label>
        )}

        <label className="block text-sm font-medium">
          Per-operation limit (MXN)
          <input
            inputMode="decimal"
            value={perOperationLimit}
            onChange={(event) => setPerOperationLimit(event.target.value)}
            className={input}
            autoFocus
          />
        </label>
        <label className="block text-sm font-medium">
          Daily limit (MXN)
          <input
            inputMode="decimal"
            value={dailyLimit}
            onChange={(event) => setDailyLimit(event.target.value)}
            className={input}
          />
        </label>

        {error && <p className="text-sm text-red-700">{error}</p>}
        <ProblemAlert problem={problem} />

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg px-4 py-2 font-medium text-slate-600 hover:bg-slate-100">
            Cancel
          </button>
          <button
            type="submit"
            disabled={saving}
            className="rounded-lg bg-indigo-600 px-4 py-2 font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {saving ? 'Saving…' : editing ? 'Update' : 'Create'}
          </button>
        </div>
      </form>
    </div>
  );
}
