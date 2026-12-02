import { CheckCircle2, LogOut, RefreshCw, ShieldCheck, User as UserIcon } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function AccountPage() {
  const { user, isAdmin, logout, refreshProfile } = useAuth();
  const navigate = useNavigate();
  const [refreshing, setRefreshing] = useState(false);

  const handleRefresh = async () => {
    setRefreshing(true);
    try {
      await refreshProfile();
    } finally {
      setRefreshing(false);
    }
  };

  const handleSignOut = () => {
    logout();
    navigate('/login');
  };

  return (
    <section className="page-section">
      <div className="container">
        <div className="profile-card">
          <div className="profile-header">
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
              <div className="info-card-icon" style={{ marginBottom: 0 }}>
                {isAdmin ? <ShieldCheck size={22} /> : <UserIcon size={22} />}
              </div>
              <div>
                <h1 style={{ margin: 0, fontSize: '1.4rem' }}>{user?.fullName}</h1>
                <p style={{ margin: '0.2rem 0 0', color: 'var(--fs-text-muted)', fontSize: '0.9rem' }}>
                  Authenticated FlySmart Profile
                </p>
              </div>
            </div>

            <div style={{ display: 'flex', gap: '0.65rem', flexWrap: 'wrap' }}>
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleRefresh}
                disabled={refreshing}
              >
                <RefreshCw size={15} />
                <span>{refreshing ? 'Refreshing...' : 'Verify Session'}</span>
              </button>
              <button type="button" className="btn btn-primary" onClick={handleSignOut}>
                <LogOut size={15} />
                <span>Sign Out</span>
              </button>
            </div>
          </div>

          <div className="alert-banner alert-success">
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>
              Your JWT session is active and verified against <code>/api/v1/auth/me</code>.
            </span>
          </div>

          <div className="profile-grid">
            <div className="profile-stat">
              <div className="profile-stat-label">Full Name</div>
              <div className="profile-stat-value">{user?.fullName}</div>
            </div>

            <div className="profile-stat">
              <div className="profile-stat-label">Email Address</div>
              <div className="profile-stat-value">{user?.email}</div>
            </div>

            <div className="profile-stat">
              <div className="profile-stat-label">Phone Number</div>
              <div className="profile-stat-value">{user?.phone || 'Not provided'}</div>
            </div>

            <div className="profile-stat">
              <div className="profile-stat-label">Account Role</div>
              <div className="profile-stat-value">{user?.role}</div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
