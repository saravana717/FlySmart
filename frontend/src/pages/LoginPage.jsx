import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Eye, EyeOff, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../utils/errorUtils';

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const fromLocation = location.state?.from;
  const redirectTarget = fromLocation
    ? `${fromLocation.pathname}${fromLocation.search || ''}`
    : '/account';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const validate = () => {
    const errors = {};
    if (!email.trim()) {
      errors.email = 'Email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      errors.email = 'Please enter a valid email address.';
    }
    if (!password) {
      errors.password = 'Password is required.';
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setServerError('');
    if (!validate()) {
      return;
    }

    setSubmitting(true);
    try {
      await login({
        email: email.trim(),
        password,
      });
      navigate(redirectTarget, { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to sign in. Please verify your credentials.');
      setServerError(parsed.message);
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="auth-page">
      <div className="auth-shell">
        <aside className="auth-aside">
          <div>
            <h1>Welcome Back to FlySmart</h1>
            <p>
              Sign in with your FlySmart account to manage your traveler profile and upcoming
              airline reservations.
            </p>
          </div>
          <div className="auth-highlights">
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Instant JWT-authenticated session</span>
            </div>
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Protected traveler &amp; admin access</span>
            </div>
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Encrypted password verification</span>
            </div>
          </div>
        </aside>

        <div className="auth-form-panel">
          <div className="auth-form-header">
            <h2>Sign In</h2>
            <p>Enter your registered email and password to continue.</p>
          </div>

          {serverError && (
            <div className="alert-banner alert-error" role="alert">
              <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
              <span>{serverError}</span>
            </div>
          )}

          <form className="form-stack" onSubmit={handleSubmit} noValidate>
            <div className="form-field">
              <label htmlFor="login-email" className="form-label">
                Email Address
              </label>
              <input
                id="login-email"
                type="email"
                autoComplete="email"
                className={`form-input ${fieldErrors.email ? 'has-error' : ''}`}
                placeholder="you@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="login-password" className="form-label">
                Password
              </label>
              <div className="input-wrapper">
                <input
                  id="login-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  className={`form-input with-toggle ${fieldErrors.password ? 'has-error' : ''}`}
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  className="password-toggle-btn"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  onClick={() => setShowPassword((prev) => !prev)}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
              <LogIn size={17} />
              <span>{submitting ? 'Signing In...' : 'Sign In'}</span>
            </button>
          </form>

          <p className="auth-footer-note">
            New to FlySmart? <Link to="/register">Create a traveler account</Link>
          </p>
        </div>
      </div>
    </section>
  );
}
