import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { getMyReservations } from '../api/reservations.js';
import { useFetch } from '../hooks.js';
import { formatDateTime, formatWon } from '../format.js';
import { Loading, ErrorState, Empty } from '../components/States.jsx';

const GENDER = { MALE: '남성', FEMALE: '여성' };

export default function MyPage() {
  const { member, logout } = useAuth();
  const navigate = useNavigate();
  const { data: reservations, error, loading, reload } = useFetch(() => getMyReservations(), []);

  const onLogout = async () => {
    await logout();
    navigate('/', { replace: true });
  };

  return (
    <>
      <header className="home-header">
        <h1 className="display">MY</h1>
        <button type="button" className="chip" onClick={onLogout}>
          로그아웃
        </button>
      </header>

      <section className="card profile">
        <div className="avatar" aria-hidden="true">{member.name.slice(0, 1)}</div>
        <div>
          <p className="match-title">{member.name}</p>
          <p className="muted">@{member.loginId}</p>
        </div>
      </section>
      <dl className="info-list card">
        <div>
          <dt>전화번호</dt>
          <dd>{member.phone}</dd>
        </div>
        <div>
          <dt>성별</dt>
          <dd>{GENDER[member.gender] ?? member.gender}</dd>
        </div>
      </dl>

      <h2 className="section-title">예매 내역</h2>
      {loading && <Loading />}
      {error && <ErrorState message={error.message} onRetry={reload} />}
      {reservations && reservations.length === 0 && <Empty message="아직 예매한 경기가 없어요." />}
      <ul className="card-list">
        {reservations?.map((r) => (
          <li key={r.id}>
            <Link to={`/reservations/${r.id}`} className={`card match-card ${r.status === 'CANCELLED' ? 'is-dim' : ''}`}>
              <div className="match-card-top">
                <span className={`badge ${r.status === 'CONFIRMED' ? 'badge-accent' : 'badge-muted'}`}>
                  {r.status === 'CONFIRMED' ? '예매 완료' : '취소됨'}
                </span>
                <span className="muted small">{formatDateTime(r.createdAt)} 예매</span>
              </div>
              <p className="match-title">{r.matchTitle}</p>
              <div className="row-between">
                <span className="muted">{r.seats.map((s) => `${s.seatRow}-${s.seatNumber}`).join(', ')}</span>
                <strong>{formatWon(r.totalAmount)}</strong>
              </div>
            </Link>
          </li>
        ))}
      </ul>
    </>
  );
}
