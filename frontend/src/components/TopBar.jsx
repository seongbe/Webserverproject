import { useNavigate } from 'react-router-dom';

export default function TopBar({ title, right }) {
  const navigate = useNavigate();
  return (
    <header className="topbar">
      <button type="button" className="icon-btn" onClick={() => navigate(-1)} aria-label="뒤로 가기">
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
          <path d="M15 5l-7 7 7 7" />
        </svg>
      </button>
      <h1 className="topbar-title">{title}</h1>
      <div className="topbar-right">{right}</div>
    </header>
  );
}
