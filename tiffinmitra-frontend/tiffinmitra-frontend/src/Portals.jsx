import { useEffect, useState, useCallback } from 'react';
import { api } from './api.js';

const today = () => new Date().toISOString().slice(0, 10);
const inr = (n) => '₹' + Number(n).toFixed(2);

function useLoad(fn, deps) {
  const [data, setData] = useState(null);
  const [err, setErr] = useState('');
  const reload = useCallback(() => {
    setErr('');
    return fn().then(setData).catch((e) => setErr(e.message));
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);
  useEffect(() => { reload(); }, [reload]);
  return [data, err, reload];
}

function PageHeading({ eyebrow, title, description, right }) {
  return <div className="page-heading"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{description}</p></div>{right && <div className="heading-action">{right}</div>}</div>;
}

function EmptyState({ icon = '🍃', title, text }) {
  return <div className="empty-state"><span>{icon}</span><b>{title}</b><p>{text}</p></div>;
}

export function Customer() {
  const [date, setDate] = useState(today());
  const [menu, mErr] = useLoad(() => api('/menus?date=' + date), [date]);
  const [orders, , reloadOrders] = useLoad(() => api('/orders/mine'), []);
  const [qty, setQty] = useState({});
  const [msg, setMsg] = useState('');

  const order = async (id) => {
    setMsg('');
    try {
      const o = await api('/orders', { method: 'POST', body: { menuItemId: id, quantity: Number(qty[id] || 1) } });
      setMsg(`Order #${o.id} placed. Total ${inr(o.totalAmount)} (food ${inr(o.foodAmount)} + platform fee ${inr(o.platformFee)}). Click Pay Now in My orders.`);
      reloadOrders();
    } catch (e) { setMsg(e.message); }
  };

  const pay = async (o) => {
    setMsg('');
    try {
      const d = await api('/payments/create/' + o.id, {
        method: 'POST',
        body: { frontendUrl: window.location.origin },
      });
      await new Promise((res, rej) => {
        if (window.Cashfree) return res();
        const s = document.createElement('script');
        s.src = 'https://sdk.cashfree.com/js/v3/cashfree.js';
        s.onload = res; s.onerror = () => rej(new Error('Could not load Cashfree checkout'));
        document.head.appendChild(s);
      });
      const cashfree = window.Cashfree({ mode: d.mode });
      cashfree.checkout({ paymentSessionId: d.paymentSessionId, redirectTarget: '_self' });
    } catch (e) { setMsg(e.message); }
  };

  const cancelOrder = async (o) => {
    if (!window.confirm(`Cancel order #${o.id}?`)) return;
    try {
      await api('/orders/' + o.id + '/cancel', { method: 'PATCH' });
      setMsg(`Order #${o.id} cancelled.`);
    } catch (e) { setMsg(e.message); }
    reloadOrders();
  };

  // After Cashfree sends the customer back (?pay=ORDER_ID), ask the backend to verify the payment.
  useEffect(() => {
    const id = new URLSearchParams(window.location.search).get('pay');
    if (!id) return;
    window.history.replaceState({}, '', window.location.pathname);
    let tries = 0;
    const check = async () => {
      try {
        await api('/payments/verify/' + id, { method: 'POST' });
        setMsg(`Payment successful. Order #${id} is confirmed.`);
        reloadOrders();
      } catch (e) {
        if (++tries < 5) setTimeout(check, 2000);
        else { setMsg(e.message); reloadOrders(); }
      }
    };
    check();
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div className="portal">
      <PageHeading eyebrow="YOUR DAILY DOSE OF DELICIOUS" title="A little taste of home." description="Find something fresh, comforting and made with care." right={<label className="date-control">Choose date<input type="date" value={date} onChange={(e) => setDate(e.target.value)} /></label>} />
      <section className="welcome-banner">
        <div><span className="eyebrow eyebrow-light">GOOD FOOD, GOOD DAY</span><h2>Made with love.<br />Ready for your table.</h2><p>Explore today's homemade specials from local kitchens.</p></div>
        <div className="welcome-emoji">🥘</div>
        <span className="banner-sparkle sparkle-one">✦</span><span className="banner-sparkle sparkle-two">✧</span>
      </section>
      {msg && <p className="alert alert-success">{msg}</p>}
      <section className="section-block">
        <div className="section-title"><div><span className="eyebrow">FRESH FROM THE KITCHEN</span><h2>Today's menu</h2></div><span className="soft-pill">{menu?.length ?? '…'} meals available</span></div>
        {mErr && <p className="alert alert-error">{mErr}</p>}
        {menu?.length === 0 && <EmptyState icon="🍽️" title="No meals on this date" text="Try another date to discover available tiffins." />}
        <div className="meal-grid">
          {menu?.map((m, index) => (
            <article className="meal-card" key={m.id}>
              <div className={`meal-art meal-art-${index % 4}`}><span className="meal-emoji">{['🍛','🥗','🍱','🥘'][index % 4]}</span><span className="meal-label">HOMEMADE</span></div>
              <div className="meal-content">
                <div className="meal-provider">{m.provider?.businessName || m.provider?.name || 'Local kitchen'}</div>
                <h3>{m.dishName}</h3>
                <div className="meal-meta"><span>✦ Freshly prepared</span><b>{inr(m.price)}</b></div>
                <div className="meal-actions"><label className="quantity-label">Qty<input className="qty-input" type="number" min="1" max="20" value={qty[m.id] || 1} onChange={(e) => setQty({ ...qty, [m.id]: e.target.value })} /></label><button className="button button-primary" onClick={() => order(m.id)}>Add to order <span>+</span></button></div>
              </div>
            </article>
          ))}
        </div>
        {menu === null && !mErr && <div className="loading-line">Finding fresh meals for you…</div>}
      </section>
      <section className="section-block">
        <div className="section-title"><div><span className="eyebrow">YOUR FOOD JOURNEY</span><h2>My orders</h2></div><span className="soft-pill">{orders?.length ?? '…'} total orders</span></div>
        {!orders?.length && orders !== null && <EmptyState icon="🧾" title="No orders yet" text="Your next delicious meal is just a few clicks away." />}
        <div className="orders-list">
          {orders?.slice().reverse().map((o) => (
            <article className="order-card" key={o.id}>
              <div className="order-icon">🍱</div>
              <div className="order-info"><b>{o.menuItem.dishName}</b><span>Order #{o.id} · {o.menuItem.menuDate} · Qty {o.quantity}</span></div>
              <strong className="order-total">{inr(o.totalAmount)}</strong>
              <span className={'status-pill ' + o.status}>{o.status.replace('_', ' ')}</span>
              {o.status === 'PENDING_PAYMENT' && <button className="button button-primary button-small" onClick={() => pay(o)}>Pay now →</button>}
              {o.status === 'PENDING_PAYMENT' && <button className="button button-light button-small" onClick={() => cancelOrder(o)}>Cancel</button>}
            </article>
          ))}
        </div>
      </section>
    </div>
  );
}

export function Provider() {
  const [f, setF] = useState({ dishName: '', price: '', menuDate: today() });
  const [date, setDate] = useState(today());
  const [mine, , reloadMine] = useLoad(() => api('/menus/mine'), []);
  const [day, dErr, reloadDay] = useLoad(() => api('/orders/provider?date=' + date), [date]);
  const [msg, setMsg] = useState('');

  const add = async (e) => {
    e.preventDefault(); setMsg('');
    try {
      await api('/menus', { method: 'POST', body: { ...f, price: Number(f.price) } });
      setF({ ...f, dishName: '', price: '' }); reloadMine(); setMsg('Your dish has been added to the menu.');
    } catch (x) { setMsg(x.message); }
  };
  const setStatus = async (id, status) => {
    try { await api(`/orders/${id}/status?status=${status}`, { method: 'PATCH' }); reloadDay(); }
    catch (e) { setMsg(e.message); }
  };

  return (
    <div className="portal">
      <PageHeading eyebrow="YOUR KITCHEN, YOUR BUSINESS" title="Kitchen dashboard" description="Manage your daily menu and keep every order moving." />
      <div className="stats-grid">
        <div className="stat-card"><span className="stat-icon">🍲</span><span>Menu items</span><b>{mine?.length ?? '—'}</b><small>Your published dishes</small></div>
        <div className="stat-card"><span className="stat-icon">📦</span><span>Orders today</span><b>{day?.orders?.length ?? '—'}</b><small>For the selected date</small></div>
        <div className="stat-card"><span className="stat-icon">✨</span><span>Confirmed meals</span><b>{day?.orders?.filter((o) => o.status === 'CONFIRMED').length ?? '—'}</b><small>Ready to prepare</small></div>
      </div>
      {msg && <p className="alert alert-success">{msg}</p>}
      <div className="provider-grid">
        <form className="panel-card" onSubmit={add}>
          <div className="section-title"><div><span className="eyebrow">SHARE THE LOVE</span><h2>Add a dish</h2></div><span className="panel-icon">＋</span></div>
          <p className="muted">Put today's special on the menu.</p>
          <label>Dish name<input placeholder="e.g. Homestyle dal rice" required value={f.dishName} onChange={(e) => setF({ ...f, dishName: e.target.value })} /></label>
          <div className="form-two"><label>Price (₹)<input type="number" min="1" placeholder="120" required value={f.price} onChange={(e) => setF({ ...f, price: e.target.value })} /></label><label>Menu date<input type="date" required value={f.menuDate} onChange={(e) => setF({ ...f, menuDate: e.target.value })} /></label></div>
          <button className="button button-primary button-wide">Publish dish <span>→</span></button>
          {mine?.length > 0 && <div className="recent-menu"><b>Recently added</b>{mine.slice().reverse().slice(0, 5).map((m) => <div className="recent-row" key={m.id}><span>{m.dishName}<small>{m.menuDate}</small></span><strong>{inr(m.price)}</strong></div>)}</div>}
        </form>
        <section className="panel-card">
          <div className="section-title"><div><span className="eyebrow">STAY ON TOP OF IT</span><h2>Orders to prepare</h2></div><span className="panel-icon">↗</span></div>
          <label className="date-control">Orders for<input type="date" value={date} onChange={(e) => setDate(e.target.value)} /></label>
          {dErr && <p className="alert alert-error">{dErr}</p>}
          {day && <div className="meal-count">Meal count <b>{Object.entries(day.mealCounts || {}).map(([k, v]) => `${k}: ${v}`).join(' · ') || 'No confirmed orders'}</b></div>}
          {!day?.orders?.length && day !== null && <EmptyState icon="🧺" title="No orders to prepare" text="Confirmed customer orders will appear here." />}
          <div className="provider-orders">{day?.orders?.map((o) => (
            <div className="provider-order" key={o.id}>
              <div className="order-icon">🥡</div><div className="order-info"><b>{o.menuItem.dishName} × {o.quantity}</b><span>#{o.id} · {o.customer.name}</span></div>
              <span className={'status-pill ' + o.status}>{o.status.replace('_', ' ')}</span>
              <div className="order-buttons"><button className="button button-light button-small" onClick={() => setStatus(o.id, 'PREPARING')}>Preparing</button><button className="button button-primary button-small" onClick={() => setStatus(o.id, 'DELIVERED')}>Delivered</button></div>
            </div>
          ))}</div>
        </section>
      </div>
    </div>
  );
}

export function Admin() {
  const [list, err, reload] = useLoad(() => api('/admin/providers/pending'), []);
  const [msg, setMsg] = useState('');
  const approve = async (id) => {
    try { await api(`/admin/providers/${id}/approve`, { method: 'PATCH' }); setMsg('Provider approved successfully.'); reload(); }
    catch (e) { setMsg(e.message); }
  };

  return (
    <div className="portal">
      <PageHeading eyebrow="KEEP THE COMMUNITY THRIVING" title="Admin dashboard" description="Review local kitchens and help trusted providers join TiffinMitra." />
      <div className="admin-banner"><div><span className="eyebrow eyebrow-light">COMMUNITY FIRST</span><h2>Good kitchens make<br />great communities.</h2><p>Review provider details before approving their account.</p></div><div className="admin-illustration">🏡</div></div>
      <section className="panel-card admin-panel">
        <div className="section-title"><div><span className="eyebrow">PROVIDER ONBOARDING</span><h2>Pending approvals</h2></div><span className="soft-pill">{list?.length ?? '…'} waiting</span></div>
        {err && <p className="alert alert-error">{err}</p>}
        {msg && <p className="alert alert-success">{msg}</p>}
        {!list?.length && list !== null && <EmptyState icon="🎉" title="You're all caught up" text="There are no providers waiting for approval." />}
        <div className="provider-list">{list?.map((p) => (
          <div className="provider-row" key={p.id}>
            <div className="provider-avatar">{(p.businessName || p.name || 'K').charAt(0).toUpperCase()}</div>
            <div className="order-info"><b>{p.businessName}</b><span>{p.name} · {p.email}</span></div>
            <span className="status-pill status-pending">Awaiting review</span>
            <button className="button button-primary button-small" onClick={() => approve(p.id)}>Approve provider ✓</button>
          </div>
        ))}</div>
        <p className="helper-note">Please verify the provider's FSSAI registration and business details before approving.</p>
      </section>
    </div>
  );
}