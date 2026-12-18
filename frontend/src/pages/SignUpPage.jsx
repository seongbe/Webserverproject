import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { signUp, checkLoginIdExists } from '../api/members.js';
import { useAuth } from '../context/AuthContext.jsx';
import TopBar from '../components/TopBar.jsx';

// 백엔드 SignUpRequest 검증 규칙과 맞춘다
const RULES = {
  loginId: [/^[a-z0-9_]{4,20}$/, '아이디는 영문 소문자, 숫자, _ 로 4~20자예요.'],
  password: [/^.{8,64}$/, '비밀번호는 8~64자예요.'],
  name: [/^.{1,50}$/, '이름을 입력해 주세요 (50자 이하).'],
  phone: [/^01[016789]-\d{3,4}-\d{4}$/, '전화번호는 010-1234-5678 형식이에요.'],
};

function validate(form) {
  const errors = {};
  for (const [key, [regex, msg]] of Object.entries(RULES)) {
    if (!regex.test(form[key].trim())) errors[key] = msg;
  }
  if (form.password !== form.passwordConfirm) errors.passwordConfirm = '비밀번호가 일치하지 않아요.';
  if (!form.gender) errors.gender = '성별을 선택해 주세요.';
  return errors;
}

/** 숫자만 입력해도 010-1234-5678 형태로 맞춰준다 */
function formatPhone(value) {
  const d = value.replace(/\D/g, '').slice(0, 11);
  if (d.length < 4) return d;
  if (d.length < 8) return `${d.slice(0, 3)}-${d.slice(3)}`;
  if (d.length === 10) return `${d.slice(0, 3)}-${d.slice(3, 6)}-${d.slice(6)}`;
  return `${d.slice(0, 3)}-${d.slice(3, 7)}-${d.slice(7)}`;
}

export default function SignUpPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();

  const [form, setForm] = useState({ loginId: '', password: '', passwordConfirm: '', name: '', phone: '', gender: '' });
  const [touched, setTouched] = useState({});
  const [idCheck, setIdCheck] = useState({ state: 'idle' }); // idle | checking | ok | taken | error
  const [serverError, setServerError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const errors = validate(form);
  const showError = (key) => touched[key] && errors[key];

  const update = (key) => (e) => {
    const value = key === 'phone' ? formatPhone(e.target.value) : e.target.value;
    setForm((f) => ({ ...f, [key]: value }));
    if (key === 'loginId') setIdCheck({ state: 'idle' });
  };
  const blur = (key) => () => setTouched((t) => ({ ...t, [key]: true }));

  const checkId = async () => {
    setTouched((t) => ({ ...t, loginId: true }));
    if (errors.loginId) return;
    setIdCheck({ state: 'checking' });
    try {
      const { exists } = await checkLoginIdExists(form.loginId.trim());
      setIdCheck({ state: exists ? 'taken' : 'ok' });
    } catch {
      setIdCheck({ state: 'error' });
    }
  };

  const canSubmit = Object.keys(errors).length === 0 && idCheck.state !== 'taken' && !submitting;

  const submit = async (e) => {
    e.preventDefault();
    setTouched({ loginId: true, password: true, passwordConfirm: true, name: true, phone: true, gender: true });
    if (!canSubmit) return;
    setSubmitting(true);
    setServerError(null);
    const { passwordConfirm, ...body } = form;
    try {
      await signUp({ ...body, loginId: body.loginId.trim(), name: body.name.trim() });
      // 가입 직후 바로 로그인해서 원래 가려던 화면으로 보낸다
      await login(body.loginId.trim(), body.password);
      navigate(location.state?.from ?? '/', { replace: true });
    } catch (err) {
      if (err.code === 'DUPLICATE_LOGIN_ID') setIdCheck({ state: 'taken' });
      setServerError(err.message);
      setSubmitting(false);
    }
  };

  const idHint = {
    checking: ['muted', '확인 중…'],
    ok: ['ok', '사용할 수 있는 아이디예요.'],
    taken: ['error', '이미 사용 중인 아이디예요.'],
    error: ['error', '중복 확인에 실패했어요. 다시 시도해 주세요.'],
  }[idCheck.state];

  return (
    <div className="app-shell">
      <main className="page">
        <TopBar title="회원가입" />
        <form className="form" onSubmit={submit} noValidate>
          <label className="field">
            <span className="field-label">아이디</span>
            <div className="input-row">
              <input
                className={`input ${showError('loginId') || idCheck.state === 'taken' ? 'is-error' : ''}`}
                value={form.loginId}
                onChange={update('loginId')}
                onBlur={checkId}
                autoCapitalize="none"
                autoComplete="username"
                placeholder="영문 소문자, 숫자, _ 4~20자"
              />
            </div>
            {showError('loginId') ? (
              <span className="field-msg error">{errors.loginId}</span>
            ) : (
              idHint && <span className={`field-msg ${idHint[0]}`}>{idHint[1]}</span>
            )}
          </label>

          <label className="field">
            <span className="field-label">비밀번호</span>
            <input
              className={`input ${showError('password') ? 'is-error' : ''}`}
              type="password"
              value={form.password}
              onChange={update('password')}
              onBlur={blur('password')}
              autoComplete="new-password"
              placeholder="8~64자"
            />
            {showError('password') && <span className="field-msg error">{errors.password}</span>}
          </label>

          <label className="field">
            <span className="field-label">비밀번호 확인</span>
            <input
              className={`input ${showError('passwordConfirm') ? 'is-error' : ''}`}
              type="password"
              value={form.passwordConfirm}
              onChange={update('passwordConfirm')}
              onBlur={blur('passwordConfirm')}
              autoComplete="new-password"
            />
            {showError('passwordConfirm') && <span className="field-msg error">{errors.passwordConfirm}</span>}
          </label>

          <label className="field">
            <span className="field-label">이름</span>
            <input
              className={`input ${showError('name') ? 'is-error' : ''}`}
              value={form.name}
              onChange={update('name')}
              onBlur={blur('name')}
              autoComplete="name"
            />
            {showError('name') && <span className="field-msg error">{errors.name}</span>}
          </label>

          <label className="field">
            <span className="field-label">전화번호</span>
            <input
              className={`input ${showError('phone') ? 'is-error' : ''}`}
              value={form.phone}
              onChange={update('phone')}
              onBlur={blur('phone')}
              inputMode="numeric"
              autoComplete="tel"
              placeholder="010-1234-5678"
            />
            {showError('phone') && <span className="field-msg error">{errors.phone}</span>}
          </label>

          <fieldset className="field">
            <legend className="field-label">성별</legend>
            <div className="segmented">
              {[
                ['MALE', '남성'],
                ['FEMALE', '여성'],
              ].map(([value, label]) => (
                <button
                  key={value}
                  type="button"
                  className={`segment ${form.gender === value ? 'is-active' : ''}`}
                  aria-pressed={form.gender === value}
                  onClick={() => {
                    setForm((f) => ({ ...f, gender: value }));
                    setTouched((t) => ({ ...t, gender: true }));
                  }}
                >
                  {label}
                </button>
              ))}
            </div>
            {showError('gender') && <span className="field-msg error">{errors.gender}</span>}
          </fieldset>

          {serverError && <p className="form-error" role="alert">{serverError}</p>}

          <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
            {submitting ? '가입 중…' : '가입하기'}
          </button>
        </form>
      </main>
    </div>
  );
}
