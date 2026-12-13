
import { useState, useRef, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, setAuth } from './api.js';

const home = {
  CUSTOMER: '/customer',
  PROVIDER: '/provider',
  ADMIN: '/admin'
};

// Reusable Password Input with Show/Hide functionality
function PasswordInput({
  value,
  onChange,
  placeholder,
  autoComplete,
  minLength,
  required
}) {
  const [show, setShow] = useState(false);
  const wrapperRef = useRef(null);

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (
        wrapperRef.current &&
        !wrapperRef.current.contains(event.target)
      ) {
        setShow(false);
      }
    };

    document.addEventListener('mousedown', handleClickOutside);

    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, []);

  return (
    <div className="password-input-wrapper" ref={wrapperRef}>
      <input
        type={show ? 'text' : 'password'}
        placeholder={placeholder}
        autoComplete={autoComplete}
        minLength={minLength}
        required={required}
        value={value}
        onChange={onChange}
      />

      <button
        type="button"
        className="password-eye"
        onClick={() => setShow(!show)}
        aria-label={show ? 'Hide password' : 'Show password'}
      >
        {show ? '🙈' : '👁️'}
      </button>
    </div>
  );
}

// Authentication Sidebar
function AuthAside({ register = false }) {
  return (
    <aside className="auth-aside">
      <div className="auth-aside-content">
        <span className="eyebrow eyebrow-light">
          A LITTLE TASTE OF HOME
        </span>

        <h1>
          {register
            ? 'Your next favourite meal is closer than you think.'
            : 'Homemade food, made easy.'}
        </h1>

        <p>
          Discover fresh, comforting tiffins from local kitchens around you.
        </p>

        <div className="food-orbit">
          <div className="food-circle food-circle-main">🍱</div>
          <span className="food-float food-float-one">🥗</span>
          <span className="food-float food-float-two">🥘</span>
          <span className="food-float food-float-three">🌶️</span>
        </div>

        <div className="aside-foot">
          <span>✦</span> Freshly made, thoughtfully delivered.
        </div>
      </div>
    </aside>
  );
}

// LOGIN COMPONENT
export function Login() {
  const [f, setF] = useState({
    email: '',
    password: ''
  });

  const [err, setErr] = useState('');
  const [loading, setLoading] = useState(false);

  const nav = useNavigate();

  const submit = async (e) => {
    e.preventDefault();
    setErr('');
    setLoading(true);

    try {
      const d = await api('/auth/login', {
        method: 'POST',
        body: f
      });

      setAuth(d);
      nav(home[d.role]);
    } catch (x) {
      setErr(x.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-layout">
      <AuthAside />

      <section className="auth-panel">
        <div className="auth-form-wrap">
          <span className="eyebrow">WELCOME BACK</span>

          <h2>Sign in to your account</h2>

          <p className="muted">
            Your favourite homemade meals are waiting.
          </p>

          <form className="auth-form" onSubmit={submit}>
            <label>
              Email address
              <input
                placeholder="you@example.com"
                type="email"
                autoComplete="email"
                required
                value={f.email}
                onChange={(e) =>
                  setF({ ...f, email: e.target.value })
                }
              />
            </label>

            <label>
              Password
              <PasswordInput
                placeholder="Enter your password"
                autoComplete="current-password"
                required
                value={f.password}
                onChange={(e) =>
                  setF({ ...f, password: e.target.value })
                }
              />
            </label>

            {err && (
              <p className="alert alert-error">{err}</p>
            )}

            <button
              className="button button-primary button-wide"
              disabled={loading}
            >
              {loading ? 'Signing in…' : 'Sign in'}
              <span>→</span>
            </button>
          </form>

          <p className="auth-switch">
            New to TiffinMitra? <Link to="/register">Create an account</Link>
          </p>

          <div className="auth-trust">
            <span>✓</span> Simple ordering
            <span>✓</span> Local kitchens
            <span>✓</span> Comfort food
          </div>
        </div>
      </section>
    </div>
  );
}

// REGISTER COMPONENT
export function Register() {
  const [f, setF] = useState({
    name: '',
    email: '',
    phone: '',
    password: '',
    role: 'CUSTOMER',
    businessName: '',
    address: '',
    area: '',
    city: '',
    state: '',
    pincode: '',
    latitude: '',
    longitude: ''
  });

  const [err, setErr] = useState('');
  const [ok, setOk] = useState('');
  const [loading, setLoading] = useState(false);

  const set = (k) => (e) =>
    setF({ ...f, [k]: e.target.value });

  const captureLocation = () => {
    setErr('');

    if (!navigator.geolocation) {
      setErr(
        'Location is not supported by this browser. Please enter your address manually.'
      );
      return;
    }

    navigator.geolocation.getCurrentPosition(
      ({ coords }) =>
        setF((current) => ({
          ...current,
          latitude: coords.latitude.toString(),
          longitude: coords.longitude.toString()
        })),

      () =>
        setErr(
          'Could not access your location. Allow location permission or enter your address manually.'
        ),

      {
        enableHighAccuracy: true,
        timeout: 10000
      }
    );
  };

  const submit = async (e) => {
    e.preventDefault();
    setErr('');
    setOk('');
    setLoading(true);

    try {
      await api('/auth/register', {
        method: 'POST',
        body: f
      });

      setOk(
        f.role === 'PROVIDER'
          ? 'Registered. An admin must approve your account before you can publish menus.'
          : 'Registered. You can log in now.'
      );
    } catch (x) {
      setErr(x.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-layout auth-layout-register">
      <AuthAside register />

      <section className="auth-panel">
        <div className="auth-form-wrap">
          <span className="eyebrow">JOIN THE TABLE</span>

          <h2>Create your account</h2>

          <p className="muted">
            A few details and you're all set.
          </p>

          <form className="auth-form" onSubmit={submit}>
            <label>
              I am here to…
              <select value={f.role} onChange={set('role')}>
                <option value="CUSTOMER">
                  Order homemade tiffin
                </option>
                <option value="PROVIDER">
                  Share my tiffin business
                </option>
              </select>
            </label>

            <label>
              Full name
              <input
                placeholder="Your full name"
                required
                value={f.name}
                onChange={set('name')}
              />
            </label>

            {f.role === 'PROVIDER' && (
              <>
                <label>
                  Business name
                  <input
                    placeholder="Your kitchen or business name"
                    required
                    value={f.businessName}
                    onChange={set('businessName')}
                  />
                </label>

                <div className="provider-location-fields">
                  <div className="location-heading">
                    <div>
                      <strong>Kitchen location</strong>
                      <small>
                        Customers will use this to find nearby food providers.
                      </small>
                    </div>

                    <button
                      className="button button-light location-button"
                      type="button"
                      onClick={captureLocation}
                    >
                      ⌖ Use My Location
                    </button>
                  </div>

                  <label>
                    Full address
                    <input
                      placeholder="Shop / house number, street"
                      required
                      value={f.address}
                      onChange={set('address')}
                    />
                  </label>

                  <div className="form-two">
                    <label>
                      Area / locality
                      <input
                        placeholder="e.g. Wakad"
                        required
                        value={f.area}
                        onChange={set('area')}
                      />
                    </label>

                    <label>
                      City
                      <input
                        placeholder="e.g. Pune"
                        required
                        value={f.city}
                        onChange={set('city')}
                      />
                    </label>
                  </div>

                  <div className="form-two">
                    <label>
                      State
                      <input
                        placeholder="e.g. Maharashtra"
                        required
                        value={f.state}
                        onChange={set('state')}
                      />
                    </label>

                    <label>
                      PIN code
                      <input
                        placeholder="6-digit PIN code"
                        inputMode="numeric"
                        pattern="[0-9]{6}"
                        maxLength={6}
                        required
                        value={f.pincode}
                        onChange={set('pincode')}
                      />
                    </label>
                  </div>

                  <div className="form-two">
                    <label>
                      Latitude
                      <input
                        placeholder="Use location button"
                        readOnly
                        value={f.latitude}
                      />
                    </label>

                    <label>
                      Longitude
                      <input
                        placeholder="Use location button"
                        readOnly
                        value={f.longitude}
                      />
                    </label>
                  </div>

                  <p className="location-help">
                    You can enter your address manually. Use My Location
                    fills in the map coordinates after you allow browser permission.
                  </p>
                </div>
              </>
            )}

            <label>
              Email address
              <input
                placeholder="you@example.com"
                type="email"
                required
                value={f.email}
                onChange={set('email')}
              />
            </label>

            <label>
              Mobile number
              <input
                placeholder="10-digit mobile number"
                inputMode="numeric"
                pattern="[6-9][0-9]{9}"
                maxLength={10}
                required
                value={f.phone}
                onChange={set('phone')}
              />
            </label>

            <label>
              Password
              <PasswordInput
                placeholder="At least 8 characters"
                minLength={8}
                required
                value={f.password}
                onChange={set('password')}
              />
            </label>

            {err && (
              <p className="alert alert-error">{err}</p>
            )}

            {ok && (
              <p className="alert alert-success">{ok}</p>
            )}

            <button
              className="button button-primary button-wide"
              disabled={loading}
            >
              {loading ? 'Creating account…' : 'Create account'}
              <span>→</span>
            </button>
          </form>

          <p className="auth-switch">
            Already have an account? <Link to="/login">Sign in</Link>
          </p>
        </div>
      </section>
    </div>
  );
}
