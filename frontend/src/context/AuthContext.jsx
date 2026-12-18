import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { getMe } from '../api/members.js';
import { login as loginApi, logout as logoutApi } from '../api/auth.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [member, setMember] = useState(null);
  const [loading, setLoading] = useState(true);

  // 앱 시작 시 세션이 살아 있는지 확인. 이 GET 요청으로 XSRF-TOKEN 쿠키도 받는다
  useEffect(() => {
    getMe()
      .then(setMember)
      .catch(() => setMember(null))
      .finally(() => setLoading(false));
  }, []);

  const login = useCallback(async (loginId, password) => {
    const me = await loginApi(loginId, password);
    setMember(me);
    return me;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutApi();
    } finally {
      setMember(null);
    }
  }, []);

  return (
    <AuthContext.Provider value={{ member, loading, login, logout, setMember }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
