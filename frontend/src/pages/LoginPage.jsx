import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import TopBar from '../components/TopBar.jsx';

export default function LoginPage() {
  const { member, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from ?? '/';

  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (member && !submitting) return <Navigate to={from} replace />;

  const submit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await login(loginId.trim(), password);
      navigate(from, { replace: true });
    } catch (err) {
      setError(err.code === 'INVALID_CREDENTIALS' ? '아이디 또는 비밀번호가 올바르지 않아요.' : err.message);
      setSubmitting(false);
    }
  };

  return (
    <div className="app-shell">
      <main className="page">
        <TopBar title="" />
        <h1 className="display form-title">
          다시 만나서
          <br />
          반가워요
        </h1>

        <form className="form" onSubmit={submit} noValidate>
          <label className="field">
            <span className="field-label">아이디</span>
            <input
              className="input"
              value={loginId}
              onChange={(e) => setLoginId(e.target.value)}
              autoComplete="username"
              autoCapitalize="none"
              required
            />
          </label>
          <label className="field">
            <span className="field-label">비밀번호</span>
            <input
              className="input"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>

          {error && <p className="form-error" role="alert">{error}</p>}

          <button type="submit" className="btn btn-primary btn-block" disabled={!loginId || !password || submitting}>
            {submitting ? '로그인 중…' : '로그인'}
          </button>
          <Link to="/signup" state={location.state} className="btn btn-secondary btn-block">
            회원가입
          </Link>
        </form>
      </main>
    </div>
  );
}
