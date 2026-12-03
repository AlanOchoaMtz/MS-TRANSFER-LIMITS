import { useState } from 'react';
import { toProblem, validateTransfer } from '../api/limitsApi.js';
import { amountError, CHANNEL_LABELS, money } from '../format.js';
import ProblemAlert from './ProblemAlert.jsx';

/** POST /transfer-validations: shows the approval or the 422/400 problem, then refreshes the table. */
export default function TransferForm({ accountId, channels, onValidated }) {
  const [channel, setChannel] = useState(channels[0]);
  const [amount, setAmount] = useState('');
  const [error, setError] = useState(null);
  const [result, setResult] = useState(null);
  const [problem, setProblem] = useState(null);
  const [sending, setSending] = useState(false);

  const submit = async (event) => {
    event.preventDefault();
    const message = amountError(amount, 'Amount');
    setError(message);
    setResult(null);
    setProblem(null);
    if (message) return;
    setSending(true);
    try {
      setResult(await validateTransfer(accountId, { channel, amount: Number(amount) }));
    } catch (err) {
      setProblem(toProblem(err));
    } finally {
      setSending(false);
      onValidated();
    }
  };

  const field =
    'rounded-lg border border-slate-300 px-3 py-2 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none';

  return (
    <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
      <h2 className="text-lg font-semibold">Validate a transfer</h2>
      <p className="text-sm text-slate-500">Approved transfers consume today&apos;s limit.</p>
      <form onSubmit={submit} className="mt-4 flex flex-col gap-3 sm:flex-row">
        <select value={channel} onChange={(event) => setChannel(event.target.value)} className={field}>
          {channels.map((c) => (
            <option key={c} value={c}>
              {CHANNEL_LABELS[c]}
            </option>
          ))}
        </select>
        <input
          inputMode="decimal"
          value={amount}
          onChange={(event) => setAmount(event.target.value)}
          placeholder="Amount (MXN)"
          className={`flex-1 ${field}`}
        />
        <button
          type="submit"
          disabled={sending}
          className="rounded-lg bg-emerald-600 px-5 py-2 font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
        >
          {sending ? 'Validating…' : 'Validate'}
        </button>
      </form>

      <div className="mt-4 space-y-2">
        {error && <p className="text-sm text-red-700">{error}</p>}
        {result && (
          <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
            <p className="font-semibold">
              Approved · {money(result.amount)} via {CHANNEL_LABELS[result.channel]}
            </p>
            <p className="mt-1">
              Consumed today {money(result.consumedToday)} · remaining {money(result.remainingToday)}
            </p>
          </div>
        )}
        <ProblemAlert problem={problem} />
      </div>
    </div>
  );
}
