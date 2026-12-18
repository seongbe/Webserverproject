const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** "2026-12-20T18:30:00" → "12.20 (일) 18:30" */
export function formatDateTime(value) {
  if (!value) return '';
  const d = new Date(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(d.getMonth() + 1)}.${pad(d.getDate())} (${WEEKDAYS[d.getDay()]}) ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export const formatWon = (n) => `${n.toLocaleString('ko-KR')}원`;

export const MATCH_STATUS = {
  SCHEDULED: { label: '오픈 예정', tone: 'muted' },
  OPEN: { label: '예매 중', tone: 'accent' },
  CLOSED: { label: '예매 마감', tone: 'danger' },
};
