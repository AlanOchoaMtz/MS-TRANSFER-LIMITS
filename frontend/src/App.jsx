import { useState } from 'react';
import { getLimits, toProblem } from './api/limitsApi.js';
import AccountSearch from './components/AccountSearch.jsx';
import LimitModal from './components/LimitModal.jsx';
import LimitsTable from './components/LimitsTable.jsx';
import ProblemAlert from './components/ProblemAlert.jsx';
import TransferForm from './components/TransferForm.jsx';
import { CHANNELS } from './format.js';

export default function App() {
  const [accountId, setAccountId] = useState(null);
  const [account, setAccount] = useState(null);
  const [notFound, setNotFound] = useState(false);
  const [problem, setProblem] = useState(null);
  const [loading, setLoading] = useState(false);
  // null = closed, { status } = edit a channel, { status: null } = add a channel
  const [modal, setModal] = useState(null);

  const load = async (id) => {
    setAccountId(id);
    setLoading(true);
    setProblem(null);
    try {
      setAccount(await getLimits(id));
      setNotFound(false);
    } catch (err) {
      const p = toProblem(err);
      setAccount(null);
      setNotFound(p.status === 404);
      if (p.status !== 404) setProblem(p);
    } finally {
      setLoading(false);
    }
  };

  const configured = account?.channels.map((c) => c.channel) ?? [];
  const available = CHANNELS.filter((c) => !configured.includes(c));

  return (
    <div className="mx-auto max-w-5xl space-y-6 px-4 py-8">
      <header>
        <h1 className="text-2xl font-bold tracking-tight">Transfer Limits</h1>
        <p className="text-slate-500">Look up an account, edit its channel limits and validate transfers.</p>
      </header>

      <AccountSearch onSearch={load} loading={loading} />
      <ProblemAlert problem={problem} />

      {notFound && (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center">
          <p className="font-medium">
            No limits configured for account <span className="font-mono">{accountId}</span>.
          </p>
          <button
            onClick={() => setModal({ status: null })}
            className="mt-4 rounded-lg bg-indigo-600 px-4 py-2 font-medium text-white hover:bg-indigo-700"
          >
            + Add channel
          </button>
        </div>
      )}

      {account && (
        <>
          <LimitsTable
            account={account}
            canAdd={available.length > 0}
            onEdit={(status) => setModal({ status })}
            onAdd={() => setModal({ status: null })}
          />
          <TransferForm
            key={account.accountId}
            accountId={account.accountId}
            channels={configured}
            onValidated={() => load(account.accountId)}
          />
        </>
      )}

      {modal && (
        <LimitModal
          accountId={accountId}
          status={modal.status}
          availableChannels={available}
          onClose={() => setModal(null)}
          onSaved={() => {
            setModal(null);
            load(accountId);
          }}
        />
      )}
    </div>
  );
}
