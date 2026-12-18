import { useMemo, useRef, useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { getMatch, getSeats } from '../api/matches.js';
import { reserve } from '../api/reservations.js';
import { useFetch } from '../hooks.js';
import { formatDateTime, formatWon } from '../format.js';
import TopBar from '../components/TopBar.jsx';
import { Loading, ErrorState } from '../components/States.jsx';

const MAX_SEATS = 4;

const newKey = () =>
  crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;

export default function SeatPage() {
  const { matchId } = useParams();
  const navigate = useNavigate();
  const { data: match } = useFetch(() => getMatch(matchId), [matchId]);
  const { data, error, loading, reload } = useFetch(() => getSeats(matchId), [matchId]);

  const [selected, setSelected] = useState([]); // seat id 배열
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState(null);
  // 같은 선택으로 재시도하면 같은 키를 쓴다. 선택이 바뀌면 새 키를 만든다
  const idemKey = useRef(newKey());

  const rows = useMemo(() => {
    if (!data) return [];
    const map = new Map();
    for (const s of data.seats) {
      if (!map.has(s.seatRow)) map.set(s.seatRow, []);
      map.get(s.seatRow).push(s);
    }
    return [...map.entries()]
      .sort(([a], [b]) => a.localeCompare(b, 'ko', { numeric: true }))
      .map(([row, seats]) => [row, seats.sort((a, b) => a.seatNumber - b.seatNumber)]);
  }, [data]);

  const seatById = useMemo(() => new Map(data?.seats.map((s) => [s.id, s]) ?? []), [data]);
  const selectedSeats = selected.map((id) => seatById.get(id)).filter(Boolean);
  const total = selectedSeats.reduce((sum, s) => sum + s.price, 0);

  const prices = useMemo(() => {
    const set = new Set(data?.seats.map((s) => s.price));
    return [...set].sort((a, b) => b - a);
  }, [data]);

  if (error?.status === 401) {
    return <Navigate to="/login" replace state={{ from: `/matches/${matchId}/seats` }} />;
  }

  const toggle = (seat) => {
    if (seat.status !== 'AVAILABLE' || submitting) return;
    setMessage(null);
    if (selected.includes(seat.id)) {
      setSelected(selected.filter((id) => id !== seat.id));
    } else if (selected.length >= MAX_SEATS) {
      setMessage(`한 번에 최대 ${MAX_SEATS}석까지 선택할 수 있어요.`);
      return;
    } else {
      setSelected([...selected, seat.id]);
    }
    idemKey.current = newKey();
  };

  const submit = async () => {
    setSubmitting(true);
    setMessage(null);
    try {
      const result = await reserve(Number(matchId), selected, idemKey.current);
      navigate(`/reservations/${result.id}`, { replace: true, state: { justReserved: true } });
    } catch (e) {
      if (e.status === 401) {
        navigate('/login', { state: { from: `/matches/${matchId}/seats` } });
        return;
      }
      if (e.code === 'SEAT_ALREADY_RESERVED') {
        setSelected([]);
        idemKey.current = newKey();
        reload();
      }
      setMessage(e.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="app-shell">
      <main className="page with-cta">
        <TopBar title="좌석 선택" />
        {match && (
          <div className="seat-head">
            <p className="match-title">{match.title}</p>
            <p className="muted">
              {formatDateTime(match.startsAt)} · {match.venue}
            </p>
          </div>
        )}

        {loading && !data && <Loading />}
        {error && error.status !== 401 && <ErrorState message={error.message} onRetry={reload} />}

        {data && (
          <>
            <div className="stage">STAGE / FIELD</div>

            <div className="seat-map" role="grid" aria-label="좌석 배치도">
              {rows.map(([row, seats]) => (
                <div className="seat-row" role="row" key={row}>
                  <span className="seat-row-label">{row}</span>
                  <div className="seat-row-seats">
                    {seats.map((s) => {
                      const isSelected = selected.includes(s.id);
                      const sold = s.status !== 'AVAILABLE';
                      return (
                        <button
                          key={s.id}
                          type="button"
                          role="gridcell"
                          className={`seat ${sold ? 'is-sold' : ''} ${isSelected ? 'is-selected' : ''}`}
                          disabled={sold}
                          aria-pressed={isSelected}
                          aria-label={`${row}열 ${s.seatNumber}번 ${formatWon(s.price)}${sold ? ' 판매 완료' : ''}`}
                          title={`${row}-${s.seatNumber} · ${formatWon(s.price)}`}
                          onClick={() => toggle(s)}
                        >
                          {s.seatNumber}
                        </button>
                      );
                    })}
                  </div>
                </div>
              ))}
            </div>

            <div className="legend">
              <span><i className="dot dot-available" />선택 가능</span>
              <span><i className="dot dot-selected" />선택</span>
              <span><i className="dot dot-sold" />판매 완료</span>
            </div>

            {prices.length > 0 && (
              <p className="hint center">
                좌석 가격 {prices.map(formatWon).join(' / ')} · 잔여 {data.availableSeats}/{data.totalSeats}석
              </p>
            )}
          </>
        )}
      </main>

      <div className="cta-bar sheet">
        {message && <p className="sheet-msg" role="alert">{message}</p>}
        <div className="sheet-row">
          <div>
            <p className="muted small">
              {selectedSeats.length > 0
                ? selectedSeats.map((s) => `${s.seatRow}-${s.seatNumber}`).join(', ')
                : `좌석을 선택해 주세요 (최대 ${MAX_SEATS}석)`}
            </p>
            <p className="sheet-total">{formatWon(total)}</p>
          </div>
          <button
            type="button"
            className="btn btn-primary"
            disabled={selected.length === 0 || submitting}
            onClick={submit}
          >
            {submitting ? '예매 중…' : `${selected.length}석 예매하기`}
          </button>
        </div>
      </div>
    </div>
  );
}
