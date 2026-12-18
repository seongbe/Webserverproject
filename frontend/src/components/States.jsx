export function Loading() {
  return (
    <div className="state">
      <div className="spinner" aria-label="불러오는 중" />
    </div>
  );
}

export function ErrorState({ message, onRetry }) {
  return (
    <div className="state">
      <p className="state-text">{message}</p>
      {onRetry && (
        <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
          다시 시도
        </button>
      )}
    </div>
  );
}

export function Empty({ message }) {
  return (
    <div className="state">
      <p className="state-text">{message}</p>
    </div>
  );
}
