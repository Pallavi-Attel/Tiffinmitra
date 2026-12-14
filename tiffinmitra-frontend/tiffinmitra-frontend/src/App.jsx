import { Routes, Route, Navigate, Link, useLocation } from 'react-router-dom';
import { getAuth, setAuth } from './api.js';
import { Login, Register } from './AuthPages.jsx';
import { Customer, Provider, Admin } from './Portals.jsx';
import Landing from './Landing.jsx';

const home = { CUSTOMER: '/customer', PROVIDER: '/provider', ADMIN: '/admin' };

function Guard({ role, children }) {
  const a = getAuth();
  if (!a) return <Navigate to="/login" replace />;
  if (a.role !== role) return <Navigate to={home[a.role]} replace />;
  return children;
}

function Header() {
  const a = getAuth();
  return (
    <header className="topbar">
      <Link to={a ? home[a.role] : '/'} className="brand">
        <span className="brand-mark">t</span>
        <span>Tiffin<span className="brand-highlight">Mitra</span><small>HOMEMADE HAPPINESS</small></span>
      </Link>
      <div className="topbar-right">
        <span className="topbar-note">Good food. Good mood. <span>✦</span></span>
        {a ? (
          <div className="user-menu">
            <span className="avatar">{(a.name || 'U').charAt(0).toUpperCase()}</span>
            <span className="user-name">{a.name}<small>{a.role.toLowerCase()}</small></span>
            <button className="button button-ghost button-small" onClick={() => { setAuth(null); window.location.href = '/'; }}>Log out</button>
          </div>
        ) : (
          <Link className="button button-dark button-small" to="/login">Sign in <span>↗</span></Link>
        )}
      </div>
    </header>
  );
}

export default function App() {
  const a = getAuth();
  const { pathname } = useLocation();

  // Visitors who are not logged in see the landing page at "/"
  if (pathname === '/' && !a) return <Landing />;

  return (
    <div className="app-shell">
      <Header />
      <main className="page-shell">
        <Routes>
          <Route path="/" element={<Navigate to={a ? home[a.role] : '/login'} replace />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/customer" element={<Guard role="CUSTOMER"><Customer /></Guard>} />
          <Route path="/provider" element={<Guard role="PROVIDER"><Provider /></Guard>} />
          <Route path="/admin" element={<Guard role="ADMIN"><Admin /></Guard>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer className="site-footer"><span>© {new Date().getFullYear()} TiffinMitra</span><span>Made with <b>♥</b> for homemade food</span></footer>
    </div>
  );
}
