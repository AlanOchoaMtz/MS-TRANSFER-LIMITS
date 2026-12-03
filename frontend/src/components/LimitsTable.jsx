import { CHANNEL_LABELS, money } from '../format.js';

/** Renders AccountLimitsResponse: one row per ChannelLimitStatus, with an Edit action. */
export default function LimitsTable({ account, onEdit, onAdd, canAdd }) {
  return (
    <div className="rounded-xl bg-white shadow-sm ring-1 ring-slate-200">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 px-5 py-4">
        <div>
          <h2 className="text-lg font-semibold">
            Account <span className="font-mono">{account.accountId}</span>
          </h2>
          <p className="text-sm text-slate-500">Business day {account.date}</p>
        </div>
        {canAdd && (
          <button
            onClick={onAdd}
            className="rounded-lg border border-indigo-200 px-3 py-1.5 text-sm font-medium text-indigo-700 hover:bg-indigo-50"
          >
            + Add channel
          </button>
        )}
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs tracking-wide text-slate-500 uppercase">
            <tr>
              <th className="px-5 py-3">Channel</th>
              <th className="px-5 py-3 text-right">Per operation</th>
              <th className="px-5 py-3 text-right">Daily limit</th>
              <th className="px-5 py-3 text-right">Consumed today</th>
              <th className="px-5 py-3 text-right">Remaining today</th>
              <th className="px-5 py-3">Usage</th>
              <th className="px-5 py-3" />
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {account.channels.map((status) => {
              const used = Math.min(100, (Number(status.consumedToday) / Number(status.dailyLimit)) * 100);
              return (
                <tr key={status.channel}>
                  <td className="px-5 py-3 font-medium">{CHANNEL_LABELS[status.channel] ?? status.channel}</td>
                  <td className="px-5 py-3 text-right tabular-nums">{money(status.perOperationLimit)}</td>
                  <td className="px-5 py-3 text-right tabular-nums">{money(status.dailyLimit)}</td>
                  <td className="px-5 py-3 text-right tabular-nums">{money(status.consumedToday)}</td>
                  <td className="px-5 py-3 text-right font-semibold tabular-nums">
                    {money(status.remainingToday)}
                  </td>
                  <td className="px-5 py-3">
                    <div className="h-2 w-28 rounded-full bg-slate-100">
                      <div
                        className={`h-2 rounded-full ${used >= 100 ? 'bg-red-500' : used >= 80 ? 'bg-amber-500' : 'bg-emerald-500'}`}
                        style={{ width: `${used}%` }}
                      />
                    </div>
                    <span className="text-xs text-slate-500">{used.toFixed(0)}%</span>
                  </td>
                  <td className="px-5 py-3 text-right">
                    <button
                      onClick={() => onEdit(status)}
                      className="rounded-lg px-3 py-1.5 font-medium text-indigo-700 hover:bg-indigo-50"
                    >
                      Edit
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
