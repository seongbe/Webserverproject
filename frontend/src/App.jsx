import { Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext.jsx';
import Layout from './components/Layout.jsx';
import RequireAuth from './components/RequireAuth.jsx';
import MatchListPage from './pages/MatchListPage.jsx';
import MatchDetailPage from './pages/MatchDetailPage.jsx';
import SeatPage from './pages/SeatPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import SignUpPage from './pages/SignUpPage.jsx';
import MyPage from './pages/MyPage.jsx';
import ReservationPage from './pages/ReservationPage.jsx';
import './styles/global.css';

export default function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<MatchListPage />} />
          <Route path="/my" element={<RequireAuth><MyPage /></RequireAuth>} />
        </Route>
        <Route path="/matches/:matchId" element={<MatchDetailPage />} />
        <Route path="/matches/:matchId/seats" element={<RequireAuth><SeatPage /></RequireAuth>} />
        <Route path="/reservations/:reservationId" element={<RequireAuth><ReservationPage /></RequireAuth>} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignUpPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  );
}
