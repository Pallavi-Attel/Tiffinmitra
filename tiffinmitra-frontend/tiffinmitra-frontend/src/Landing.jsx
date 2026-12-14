import { Link } from 'react-router-dom';
import './landing.css';

const steps = [
  { icon: '📍', title: 'Find kitchens near you', text: 'Share your location and see approved home kitchens sorted by distance.' },
  { icon: '🍱', title: 'Order and pay online', text: 'Pick today\'s tiffin, see the full price breakdown, and pay securely.' },
  { icon: '😋', title: 'Track and enjoy', text: 'Follow your order from paid to cooking to delivered.' },
];

const features = [
  { icon: '🧭', title: 'Nearest kitchens first', text: 'Distance-based search with a 2, 5 or 10 km radius filter.' },
  { icon: '🔒', title: 'Secure online payment', text: 'Payments go through a trusted gateway and are verified by our server before an order is confirmed.' },
  { icon: '📦', title: 'Live order tracking', text: 'See every stage of your order, from payment to delivery.' },
  { icon: '↩️', title: 'Refund before cooking', text: 'Changed your mind? Cancel a paid order before the kitchen starts and get a full refund.' },
  { icon: '🧾', title: 'Clear pricing', text: 'Food price and the small platform fee are shown separately on every order.' },
  { icon: '🏡', title: 'Homemade and local', text: 'Meals from verified local kitchens, approved before they can sell.' },
];

const kitchenPoints = [
  'Register your kitchen with its address and map location',
  'Publish your daily menu in a minute',
  'See confirmed orders and how many meals to cook',
  'No monthly subscription for kitchens',
];

export default function Landing() {
  return (
    <div className="lp">
      <header className="lp-nav">
        <Link to="/" className="lp-brand"><span>🍱</span> TiffinMitra</Link>
        <nav className="lp-links">
          <a href="#how">How it works</a>
          <a href="#features">Features</a>
          <a href="#kitchens">For kitchens</a>
        </nav>
        <div className="lp-nav-actions">
          <Link to="/login" className="lp-btn lp-btn-ghost">Log in</Link>
          <Link to="/register" className="lp-btn lp-btn-primary">Get started</Link>
        </div>
      </header>

      <section className="lp-hero">
        <div className="lp-hero-text">
          <span className="lp-eyebrow">HOMEMADE TIFFIN, MADE EASY</span>
          <h1>A little taste of home, <span>every day.</span></h1>
          <p>TiffinMitra connects students and working professionals with local home kitchens. Find a kitchen near you, order today's meal and pay online in a few taps.</p>
          <div className="lp-cta">
            <Link to="/register" className="lp-btn lp-btn-primary lp-btn-lg">Order your first tiffin →</Link>
            <Link to="/register" className="lp-btn lp-btn-light lp-btn-lg">Sell from your kitchen</Link>
          </div>
          <ul className="lp-trust">
            <li>✓ Nearby kitchens</li>
            <li>✓ Secure payment</li>
            <li>✓ Easy refunds</li>
          </ul>
        </div>
        <div className="lp-hero-art" aria-hidden="true">
          <div className="lp-plate">🍛</div>
          <span className="lp-float lp-f1">🥗</span>
          <span className="lp-float lp-f2">🥘</span>
          <span className="lp-float lp-f3">🌶️</span>
          <div className="lp-card lp-card-a"><b>Veg Thali</b><small>1.2 km away</small></div>
          <div className="lp-card lp-card-b"><b>Order confirmed</b><small>Preparing now</small></div>
        </div>
      </section>

      <section id="how" className="lp-section">
        <span className="lp-eyebrow">HOW IT WORKS</span>
        <h2>From craving to doorstep in three steps</h2>
        <div className="lp-steps">
          {steps.map((s, i) => (
            <article className="lp-step" key={s.title}>
              <div className="lp-step-num">{i + 1}</div>
              <div className="lp-step-icon">{s.icon}</div>
              <h3>{s.title}</h3>
              <p>{s.text}</p>
            </article>
          ))}
        </div>
      </section>

      <section id="features" className="lp-section lp-alt">
        <span className="lp-eyebrow">WHY TIFFINMITRA</span>
        <h2>Everything you need for daily meals</h2>
        <div className="lp-grid">
          {features.map((f) => (
            <article className="lp-feature" key={f.title}>
              <div className="lp-feature-icon">{f.icon}</div>
              <h3>{f.title}</h3>
              <p>{f.text}</p>
            </article>
          ))}
        </div>
      </section>

      <section id="kitchens" className="lp-section">
        <div className="lp-kitchens">
          <div>
            <span className="lp-eyebrow">FOR HOME KITCHENS</span>
            <h2>Turn your cooking into a business</h2>
            <p>Reach customers around you without phone calls and notebooks. Know exactly how many meals to prepare each day, and cut down on waste.</p>
            <ul className="lp-checks">
              {kitchenPoints.map((p) => <li key={p}>{p}</li>)}
            </ul>
            <Link to="/register" className="lp-btn lp-btn-primary lp-btn-lg">Register your kitchen →</Link>
          </div>
          <div className="lp-kitchens-art" aria-hidden="true">
            <div className="lp-mini"><span>🍲</span><div><b>Orders today</b><small>Meal count: Veg Thali × 12</small></div></div>
            <div className="lp-mini"><span>✅</span><div><b>Admin approved</b><small>Your kitchen is live</small></div></div>
            <div className="lp-mini"><span>📍</span><div><b>Found by nearby customers</b><small>Sorted by distance</small></div></div>
          </div>
        </div>
      </section>

      <section className="lp-final">
        <h2>Hungry? Your next homemade meal is a few taps away.</h2>
        <div className="lp-cta lp-cta-center">
          <Link to="/register" className="lp-btn lp-btn-white lp-btn-lg">Create a free account</Link>
          <Link to="/login" className="lp-btn lp-btn-outline lp-btn-lg">I already have an account</Link>
        </div>
      </section>

      <footer className="lp-footer">
        <div><span>🍱</span> <b>TiffinMitra</b><p>Homemade tiffin from local kitchens.</p></div>
        <div className="lp-footer-links">
          <a href="#how">How it works</a><a href="#features">Features</a><a href="#kitchens">For kitchens</a>
          <Link to="/login">Log in</Link><Link to="/register">Register</Link>
        </div>
        <small>Payments currently run in test mode. © {new Date().getFullYear()} TiffinMitra</small>
      </footer>
    </div>
  );
}