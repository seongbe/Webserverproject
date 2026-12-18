import { NavLink, Outlet } from 'react-router-dom';

function TabIcon({ name }) {
  if (name === 'match') {
    return (
      <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
        <rect x="3" y="6" width="18" height="12" rx="2" />
        <path d="M9 6v12M15 6v12" strokeDasharray="2 2" />
      </svg>
    );
  }
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21c0-4 4-6 8-6s8 2 8 6" />
    </svg>
  );
}

/** 하단 탭바가 있는 기본 화면 틀 */
export default function Layout() {
  return (
    <div className="app-shell">
      <main className="page with-tabbar">
        <Outlet />
      </main>
      <nav className="tabbar">
        <NavLink to="/" end className="tab">
          <TabIcon name="match" />
          <span>경기</span>
        </NavLink>
        <NavLink to="/my" className="tab">
          <TabIcon name="my" />
          <span>MY</span>
        </NavLink>
      </nav>
    </div>
  );
}
