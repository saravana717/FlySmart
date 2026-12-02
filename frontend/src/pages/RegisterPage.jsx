import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Eye, EyeOff, UserPlus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../utils/errorUtils';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    phone: '',
    password: '',
    confirmPassword: '',
  });
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (field) => (event) => {
    setForm((prev) => ({ ...prev, [field]: event.target.value }));
  };

  const validate = () => {
    const errors = {};
    const trimmedName = form.fullName.trim();
    const trimmedEmail = form.email.trim();
    const trimmedPhone = form.phone.trim();

    if (trimmedName.length < 2 || trimmedName.length > 100) {
      errors.fullName = 'Full name must be between 2 and 100 characters.';
    }
    if (!trimmedEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      errors.email = 'Please provide a valid email address.';
    }
    if (trimmedPhone && !/^[+0-9\-\s]{7,20}$/.test(trimmedPhone)) {
      errors.phone = 'Phone number must be 7 to 20 digits and may include +, -, or spaces.';
    }
    if (form.password.length < 8 || form.password.length > 72) {
      errors.password = 'Password must be between 8 and 72 characters.';
    }
    if (form.confirmPassword !== form.password) {
      errors.confirmPassword = 'Passwords do not match.';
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
      await register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        phone: form.phone.trim() || null,
        password: form.password,
      });
      navigate('/account', { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to create your account. Please try again.');
      setServerError(parsed.message);
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors((prev) => ({ ...prev, ...parsed.fieldErrors }));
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
            <h1>Join FlySmart Today</h1>
            <p>
              Create your personal traveler profile in seconds and get ready for seamless flight
              search and instant PNR reservations.
            </p>
          </div>
          <div className="auth-highlights">
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Standard traveler account provisioned securely</span>
            </div>
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Passwords hashed with BCrypt on the server</span>
            </div>
            <div className="auth-highlight-item">
              <CheckCircle2 size={18} color="#0EA5E9" />
              <span>Immediate JWT sign-in upon registration</span>
            </div>
          </div>
        </aside>

        <div className="auth-form-panel">
          <div className="auth-form-header">
            <h2>Create Account</h2>
            <p>Fill in your traveler details to register with FlySmart.</p>
          </div>

          {serverError && (
            <div className="alert-banner alert-error" role="alert">
              <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
              <span>{serverError}</span>
            </div>
          )}

          <form className="form-stack" onSubmit={handleSubmit} noValidate>
            <div className="form-field">
              <label htmlFor="register-fullname" className="form-label">
                Full Name
              </label>
              <input
                id="register-fullname"
                type="text"
                autoComplete="name"
                className={`form-input ${fieldErrors.fullName ? 'has-error' : ''}`}
                placeholder="Aarav Sharma"
                value={form.fullName}
                onChange={handleChange('fullName')}
              />
              {fieldErrors.fullName && <span className="field-error">{fieldErrors.fullName}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="register-email" className="form-label">
                Email Address
              </label>
              <input
                id="register-email"
                type="email"
                autoComplete="email"
                className={`form-input ${fieldErrors.email ? 'has-error' : ''}`}
                placeholder="aarav@example.com"
                value={form.email}
                onChange={handleChange('email')}
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="register-phone" className="form-label">
                Phone Number (Optional)
              </label>
              <input
                id="register-phone"
                type="tel"
                autoComplete="tel"
                className={`form-input ${fieldErrors.phone ? 'has-error' : ''}`}
                placeholder="+91 9876543210"
                value={form.phone}
                onChange={handleChange('phone')}
              />
              {fieldErrors.phone && <span className="field-error">{fieldErrors.phone}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="register-password" className="form-label">
                Password
              </label>
              <div className="input-wrapper">
                <input
                  id="register-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="new-password"
                  className={`form-input with-toggle ${fieldErrors.password ? 'has-error' : ''}`}
                  placeholder="At least 8 characters"
                  value={form.password}
                  onChange={handleChange('password')}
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
              <span className="field-hint">Use 8–72 characters.</span>
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="register-confirm-password" className="form-label">
                Confirm Password
              </label>
              <input
                id="register-confirm-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className={`form-input ${fieldErrors.confirmPassword ? 'has-error' : ''}`}
                placeholder="Re-enter your password"
                value={form.confirmPassword}
                onChange={handleChange('confirmPassword')}
              />
              {fieldErrors.confirmPassword && (
                <span className="field-error">{fieldErrors.confirmPassword}</span>
              )}
            </div>

            <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
              <UserPlus size={17} />
              <span>{submitting ? 'Creating Account...' : 'Create Account'}</span>
            </button>
          </form>

          <p className="auth-footer-note">
            Already registered? <Link to="/login">Sign in to your account</Link>
          </p>
        </div>
      </div>
    </section>
  );
}
