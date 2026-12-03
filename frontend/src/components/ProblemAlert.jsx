/** Shows an RFC 9457 problem returned by the API (title, detail, code and traceId for Jaeger). */
export default function ProblemAlert({ problem }) {
  if (!problem) return null;
  return (
    <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
      <p className="font-semibold">
        {problem.status ? `${problem.status} · ` : ''}
        {problem.title}
      </p>
      {problem.detail && <p className="mt-1">{problem.detail}</p>}
      {(problem.code || problem.traceId) && (
        <p className="mt-2 font-mono text-xs text-red-600">
          {problem.code}
          {problem.traceId && ` · traceId ${problem.traceId}`}
        </p>
      )}
    </div>
  );
}
