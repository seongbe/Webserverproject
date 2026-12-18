import { Link } from 'react-router-dom';
import { getMatches } from '../api/matches.js';
import { useFetch } from '../hooks.js';
import { useAuth } from '../context/AuthContext.jsx';
import { formatDateTime } from '../format.js';
import StatusBadge from '../components/StatusBadge.jsx';
import SeatGauge from '../components/SeatGauge.jsx';
import { Loading, ErrorState, Empty } from '../components/States.jsx';

export default function MatchListPage() {
  const { member } = useAuth();
  const { data: matches, error, loading, reload } = useFetch(() => getMatches(), []);

  return (
    <>
      <header className="home-header">
        <h1 className="display">경기 예매</h1>
        {member ? (
          <span className="chip">{member.name}님</span>
        ) : (
          <Link to="/login" className="chip chip-accent">로그인</Link>
        )}
      </header>

      <section className="hero-card">
        <div className="hero-icon" aria-hidden="true">
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
            <rect x="3" y="5" width="18" height="16" rx="3" />
            <path d="M3 10h18M8 3v4M16 3v4" />
          </svg>
        </div>
        <div>
          <p className="hero-title">원하는 경기를 골라 보세요</p>
          <p className="hero-sub">한 번에 최대 4석까지 예매할 수 있어요.</p>
        </div>
      </section>

      <h2 className="section-title">다가오는 경기</h2>

      {loading && <Loading />}
      {error && <ErrorState message={error.message} onRetry={reload} />}
      {matches && matches.length === 0 && <Empty message="예정된 경기가 없어요." />}

      <ul className="card-list">
        {matches?.map((m) => (
          <li key={m.id}>
            <Link to={`/matches/${m.id}`} className={`card match-card ${m.status === 'CLOSED' ? 'is-dim' : ''}`}>
              <div className="match-card-top">
                <StatusBadge status={m.status} />
                <span className="muted">{formatDateTime(m.startsAt)}</span>
              </div>
              <p className="match-title">{m.title}</p>
              <p className="muted">{m.venue}</p>
              <SeatGauge available={m.availableSeats} />
            </Link>
          </li>
        ))}
      </ul>
    </>
  );
}
