import { useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { getReservation, cancelReservation } from '../api/reservations.js';
import { useFetch } from '../hooks.js';
import { formatDateTime, formatWon } from '../format.js';
import TopBar from '../components/TopBar.jsx';
import { Loading, ErrorState } from '../components/States.jsx';

export default function ReservationPage() {
  const { reservationId } = useParams();
  const location = useLocation();
  const { data: r, error, loading, reload, setData } = useFetch(() => getReservation(reservationId), [reservationId]);
  const [cancelling, setCancelling] = useState(false);
  const [message, setMessage] = useState(null);

  const justReserved = location.state?.justReserved && r?.status === 'CONFIRMED';

  const onCancel = async () => {
    if (!window.confirm('예매를 취소할까요? 취소한 좌석은 다른 사람이 예매할 수 있어요.')) return;
    setCancelling(true);
    setMessage(null);
    try {
      setData(await cancelReservation(reservationId));
    } catch (e) {
      setMessage(e.message);
    } finally {
      setCancelling(false);
    }
  };

  return (
    <div className="app-shell">
      <main className="page with-cta">
        <TopBar title="예매 상세" />
        {loading && <Loading />}
        {error && (
          <ErrorState
            message={error.code === 'RESERVATION_NOT_FOUND' ? '예매를 찾을 수 없어요.' : error.message}
            onRetry={error.code === 'RESERVATION_NOT_FOUND' ? undefined : reload}
          />
        )}

        {r && (
          <>
            {justReserved && (
              <div className="success">
                <div className="success-icon" aria-hidden="true">
                  <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
                    <path d="M5 12l5 5L19 7" />
                  </svg>
                </div>
                <p className="display">예매가 완료됐어요</p>
              </div>
            )}

            <div className="ticket">
              <div className="ticket-top">
                <span className={`badge ${r.status === 'CONFIRMED' ? 'badge-accent' : 'badge-muted'}`}>
                  {r.status === 'CONFIRMED' ? '예매 완료' : '취소됨'}
                </span>
                <p className="match-title">{r.matchTitle}</p>
                <p className="muted small">예매번호 {r.id}</p>
              </div>
              <div className="ticket-cut" aria-hidden="true" />
              <ul className="ticket-seats">
                {r.seats.map((s) => (
                  <li key={s.seatId} className="row-between">
                    <span>{s.seatRow}열 {s.seatNumber}번</span>
                    <span className="muted">{formatWon(s.price)}</span>
                  </li>
                ))}
              </ul>
              <div className="row-between ticket-total">
                <span>총 결제 금액</span>
                <strong>{formatWon(r.totalAmount)}</strong>
              </div>
              <p className="muted small">예매 일시 {formatDateTime(r.createdAt)}</p>
              {r.cancelledAt && <p className="muted small">취소 일시 {formatDateTime(r.cancelledAt)}</p>}
            </div>

            {message && <p className="form-error" role="alert">{message}</p>}
          </>
        )}
      </main>

      {r && (
        <div className="cta-bar cta-split">
          {r.status === 'CONFIRMED' && (
            <button type="button" className="btn btn-secondary" onClick={onCancel} disabled={cancelling}>
              {cancelling ? '취소 중…' : '예매 취소'}
            </button>
          )}
          <Link to="/my" className="btn btn-primary">
            예매 내역 보기
          </Link>
        </div>
      )}
    </div>
  );
}
