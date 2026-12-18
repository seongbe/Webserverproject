import { MATCH_STATUS } from '../format.js';

export default function StatusBadge({ status }) {
  const s = MATCH_STATUS[status] ?? { label: status, tone: 'muted' };
  return <span className={`badge badge-${s.tone}`}>{s.label}</span>;
}
