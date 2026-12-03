import { useState } from 'react';

const DEMO_ACCOUNTS = ['1000000001', '1000000002', '1000000003', '1000000004', '1000000005', '9999999999'];

/** Account ID input. The pattern is the one declared in the OpenAPI contract. */
export default function AccountSearch({ onSearch, loading }) {
  const [accountId, setAccountId] = useState('');

  const submit = (event) => {
    event.preventDefault();
    onSearch(accountId.trim());
  };

  const pick = (id) => {
    setAccountId(id);
    onSearch(id);
  };

  return (
    <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
      <form onSubmit={submit} className="flex flex-col gap-3 sm:flex-row">
        <input
          value={accountId}
          onChange={(event) => setAccountId(event.target.value)}
          placeholder="Account ID, e.g. 1000000004"
          pattern="[A-Za-z0-9]{1,34}"
          title="1 to 34 letters or digits"
          required
          className="flex-1 rounded-lg border border-slate-300 px-3 py-2 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none"
        />
        <button
          type="submit"
          disabled={loading}
          className="rounded-lg bg-indigo-600 px-5 py-2 font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          {loading ? 'Searching…' : 'Search'}
        </button>
      </form>
      <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-slate-500">
        <span>Demo accounts:</span>
        {DEMO_ACCOUNTS.map((id) => (
          <button
            key={id}
            type="button"
            onClick={() => pick(id)}
            className="rounded-full bg-slate-100 px-2.5 py-1 font-mono hover:bg-indigo-50 hover:text-indigo-700"
          >
            {id}
          </button>
        ))}
      </div>
    </div>
  );
}
