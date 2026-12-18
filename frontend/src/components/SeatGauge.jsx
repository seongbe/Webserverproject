/** 잔여석 진행 바. total을 모르면(경기 목록) 숫자만 보여준다 */
export default function SeatGauge({ available, total }) {
  const ratio = total ? Math.max(0, Math.min(1, available / total)) : null;
  return (
    <div className="gauge">
      <div className="gauge-label">
        <span>잔여석</span>
        <span>
          <strong>{available.toLocaleString('ko-KR')}</strong>
          {total ? ` / ${total.toLocaleString('ko-KR')}` : '석'}
        </span>
      </div>
      {ratio !== null && (
        <div className="gauge-track">
          <div className="gauge-fill" style={{ width: `${ratio * 100}%` }} />
        </div>
      )}
    </div>
  );
}
