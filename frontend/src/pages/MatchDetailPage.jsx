import { useNavigate, useParams } from 'react-router-dom';
import { getMatch } from '../api/matches.js';
import { useFetch } from '../hooks.js';
import { useAuth } from '../context/AuthContext.jsx';
import { formatDateTime } from '../format.js';
import TopBar from '../components/TopBar.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import SeatGauge from '../components/SeatGauge.jsx';
import { Loading, ErrorState } from '../components/States.jsx';

export default function MatchDetailPage() {
  const { matchId } = useParams();
  const navigate = useNavigate();
  const { member } = useAuth();
  const { data: match, error, loading, reload } = useFetch(() => getMatch(matchId), [matchId]);

  const seatPath = `/matches/${matchId}/seats`;
  const goSeats = () => {
    if (!member) navigate('/login', { state: { from: seatPath } });
    else navigate(seatPath);
  };

  return (
    <div className="app-shell">
      <main className="page with-cta">
        <TopBar title="경기 정보" />
        {loading && <Loading />}
        {error && (
          <ErrorState
            message={error.code === 'MATCH_NOT_FOUND' ? '경기를 찾을 수 없어요.' : error.message}
            onRetry={error.code === 'MATCH_NOT_FOUND' ? undefined : reload}
          />
        )}
        {match && (
          <>
            <StatusBadge status={match.status} />
            <h2 className="display detail-title">{match.title}</h2>

            <dl className="info-list card">
              <div>
                <dt>일시</dt>
                <dd>{formatDateTime(match.startsAt)}</dd>
              </div>
              <div>
                <dt>장소</dt>
                <dd>{match.venue}</dd>
              </div>
              <div>
                <dt>잔여석</dt>
                <dd>{match.availableSeats.toLocaleString('ko-KR')}석</dd>
              </div>
            </dl>

            <div className="card">
              <SeatGauge available={match.availableSeats} />
              <p className="hint">좌석 배치와 가격은 로그인 후 확인할 수 있어요.</p>
            </div>
          </>
        )}
      </main>

      {match && (
        <div className="cta-bar">
          <button
            type="button"
            className="btn btn-primary btn-block"
            onClick={goSeats}
            disabled={match.status !== 'OPEN' || match.availableSeats === 0}
          >
            {match.status === 'SCHEDULED'
              ? '오픈 예정이에요'
              : match.status === 'CLOSED'
                ? '예매가 마감됐어요'
                : match.availableSeats === 0
                  ? '매진'
                  : member
                    ? '좌석 선택하기'
                    : '로그인하고 좌석 선택하기'}
          </button>
        </div>
      )}
    </div>
  );
}
