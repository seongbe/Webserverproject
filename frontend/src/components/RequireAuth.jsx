import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { Loading } from './States.jsx';

/** 로그인이 필요한 화면. 비로그인이면 로그인 후 원래 화면으로 돌아오게 한다 */
export default function RequireAuth({ children }) {
  const { member, loading } = useAuth();
  const location = useLocation();
  if (loading) return <Loading />;
  if (!member) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}
