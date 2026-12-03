import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { LogOut, Menu, ShieldCheck, User as UserIcon, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    setMenuOpen(false);
    navigate('/login');
  };

  const closeMenu = () => setMenuOpen(false);

  return (
    <header className="navbar">
      <div className="container navbar-inner">
        <Link to="/" className="brand-link" onClick={closeMenu}>
          <svg width="34" height="34" viewBox="0 0 36 36" aria-hidden="true">
            <rect width="36" height="36" rx="10" fill="#132E53" />
            <path d="M8 19.5L28 10l-5.5 17-5.5-5.5L8 19.5z" fill="#0EA5E9" />
            <path d="M17 21.5L28 10l-9 13.5v4.5l-2-6.5z" fill="#F97316" />
          </svg>
          <span className="brand-wordmark">
            Fly<span className="brand-accent">Smart</span>
          </span>
        </Link>

        <button
          type="button"
          className="mobile-menu-btn"
          aria-label={menuOpen ? 'Close navigation menu' : 'Open navigation menu'}
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((prev) => !prev)}
        >
          {menuOpen ? <X size={20} /> : <Menu size={20} />}
        </button>

        <div className={`nav-collapse ${menuOpen ? 'open' : ''}`}>
          <nav className="nav-links" aria-label="Main Navigation">
            <NavLink to="/" end className="nav-link" onClick={closeMenu}>
              Home
            </NavLink>
            <NavLink to="/flights" className="nav-link" onClick={closeMenu}>
              Search Flights
            </NavLink>
            {isAuthenticated && (
              <>
                <NavLink to="/bookings" className="nav-link" onClick={closeMenu}>
                  My Bookings
                </NavLink>
                <NavLink to="/alerts" className="nav-link" onClick={closeMenu}>
                  Fare Alerts
                </NavLink>
                <NavLink to="/account" className="nav-link" onClick={closeMenu}>
                  My Account
                </NavLink>
              </>
            )}
            {isAdmin && (
              <NavLink to="/admin" className="nav-link" onClick={closeMenu}>
                Admin Portal
              </NavLink>
            )}
          </nav>

          <div className="nav-actions">
            {isAuthenticated ? (
              <>
                <div className="nav-user-pill">
                  {isAdmin ? <ShieldCheck size={16} /> : <UserIcon size={16} />}
                  <span>{user?.fullName}</span>
                  <span className={`role-chip ${isAdmin ? 'admin' : ''}`}>
                    {user?.role}
                  </span>
                </div>
                <button type="button" className="btn btn-ghost" onClick={handleLogout}>
                  <LogOut size={16} />
                  <span>Sign Out</span>
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-ghost" onClick={closeMenu}>
                  Sign In
                </Link>
                <Link to="/register" className="btn btn-primary" onClick={closeMenu}>
                  Get Started
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}
