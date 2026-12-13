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

  // Refund status tracking
  const [refundStatuses, setRefundStatuses] = useState({});
  const [checkingRefunds, setCheckingRefunds] = useState({});

  // Nearest kitchens
  const [coords, setCoords] = useState(null);
  const [radius, setRadius] = useState(5);
  const [kitchens, setKitchens] = useState(null);
  const [kitchenId, setKitchenId] = useState(null);
  const [locMsg, setLocMsg] = useState('');
  const [locating, setLocating] = useState(false);

  const loadKitchens = async (c, r) => {
    try {
      setKitchens(await api(`/providers/nearby?lat=${c.lat}&lng=${c.lng}&radiusKm=${r}`));
      setLocMsg('');
    } catch (e) {
      setLocMsg(e.message);
    }
  };

  const findNearby = () => {
    if (!navigator.geolocation) {
      setLocMsg('Location is not supported by this browser.');
      return;
    }

    setLocating(true);
    setLocMsg('');

    navigator.geolocation.getCurrentPosition(
      ({ coords: p }) => {
        const c = { lat: p.latitude, lng: p.longitude };
        setCoords(c);
        setKitchenId(null);
        loadKitchens(c, radius).finally(() => setLocating(false));
      },
      () => {
        setLocating(false);
        setLocMsg('Could not get your location. Please allow location access in your browser.');
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  const changeRadius = (r) => {
    setRadius(r);
    setKitchenId(null);
    if (coords) loadKitchens(coords, r);
  };

  const shownMenu = kitchenId
    ? menu?.filter((m) => m.provider?.id === kitchenId)
    : menu;

  const order = async (id) => {
    setMsg('');

    try {
      const o = await api('/orders', {
        method: 'POST',
        body: {
          menuItemId: id,
          quantity: Number(qty[id] || 1)
        }
      });

      setMsg(
        `Order #${o.id} placed. Total ${inr(o.totalAmount)} (food ${inr(o.foodAmount)} + platform fee ${inr(o.platformFee)}). Click Pay Now in My orders.`
      );

      reloadOrders();
    } catch (e) {
      setMsg(e.message);
    }
  };

  const pay = async (o) => {
    setMsg('');

    try {
      const d = await api('/payments/create/' + o.id, {
        method: 'POST'
      });

      await new Promise((res, rej) => {
        if (window.Cashfree) return res();

        const s = document.createElement('script');
        s.src = 'https://sdk.cashfree.com/js/v3/cashfree.js';
        s.onload = res;
        s.onerror = () => rej(new Error('Could not load Cashfree checkout'));
        document.head.appendChild(s);
      });

      const cashfree = window.Cashfree({ mode: d.mode });

      const result = await cashfree.checkout({
        paymentSessionId: d.paymentSessionId,
        redirectTarget: '_modal'
      });

      if (result.error) {
        setMsg(result.error.message || 'Payment failed');
        return;
      }

      await api('/payments/verify/' + o.id, {
        method: 'POST'
      });

      setMsg(`Payment successful. Order #${o.id} is confirmed.`);
    } catch (e) {
      setMsg(e.message);
    }

    reloadOrders();
  };

  const cancelOrder = async (o) => {
    if (!window.confirm(`Cancel order #${o.id}?`)) return;

    try {
      await api('/orders/' + o.id + '/cancel', {
        method: 'PATCH'
      });

      setMsg(`Order #${o.id} cancelled.`);
    } catch (e) {
      setMsg(e.message);
    }

    reloadOrders();
  };

  // Request refund
  const cancelPaid = async (o) => {
    if (!window.confirm(`Cancel order #${o.id} and refund ${inr(o.totalAmount)}?`)) return;

    try {
      const r = await api('/payments/refund/' + o.id, {
        method: 'POST'
      });

      setRefundStatuses((prev) => ({
        ...prev,
        [o.id]: r.refundStatus || 'PENDING'
      }));

      setMsg(
        `Order #${o.id} cancelled. Refund request submitted (${r.refundStatus || 'PENDING'}).`
      );
    } catch (e) {
      setMsg(e.message);
    }

    reloadOrders();
  };

  // Fetch latest refund status directly from Cashfree through backend
  const checkRefundStatus = async (o) => {
    setCheckingRefunds((prev) => ({
      ...prev,
      [o.id]: true
    }));

    try {
      const result = await api('/payments/refund/' + o.id + '/status');

      setRefundStatuses((prev) => ({
        ...prev,
        [o.id]: result.refundStatus || 'UNKNOWN'
      }));

      setMsg(`Refund status for order #${o.id}: ${result.refundStatus || 'UNKNOWN'}`);
    } catch (e) {
      setMsg(e.message);
    } finally {
      setCheckingRefunds((prev) => ({
        ...prev,
        [o.id]: false
      }));
    }
  };

  return (
    <div className="portal">
      <PageHeading
        eyebrow="YOUR DAILY DOSE OF DELICIOUS"
        title="A little taste of home."
        description="Find something fresh, comforting and made with care."
        right={
          <label className="date-control">
            Choose date
            <input
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </label>
        }
      />

      <section className="welcome-banner">
        <div>
          <span className="eyebrow eyebrow-light">GOOD FOOD, GOOD DAY</span>
          <h2>Made with love.<br />Ready for your table.</h2>
          <p>Explore today's homemade specials from local kitchens.</p>
        </div>
        <div className="welcome-emoji">🥘</div>
        <span className="banner-sparkle sparkle-one">✦</span>
        <span className="banner-sparkle sparkle-two">✧</span>
      </section>

      {msg && <p className="alert alert-success">{msg}</p>}

      {/* NEARBY KITCHENS */}
      <section className="section-block">
        <div className="section-title">
          <div>
            <span className="eyebrow">CLOSE TO YOU</span>
            <h2>Kitchens near you</h2>
          </div>

          <div className="nearby-controls">
            <select
              value={radius}
              onChange={(e) => changeRadius(Number(e.target.value))}
              aria-label="Search radius"
            >
              <option value={2}>Within 2 km</option>
              <option value={5}>Within 5 km</option>
              <option value={10}>Within 10 km</option>
            </select>

            <button
              className="button button-primary button-small"
              onClick={findNearby}
              disabled={locating}
            >
              {locating ? 'Locating…' : '⌖ Use my location'}
            </button>
          </div>
        </div>

        {locMsg && <p className="alert alert-error">{locMsg}</p>}

        {kitchens === null && !locMsg && (
          <p className="muted">
            Allow location access to see the closest kitchens first.
            Your location is used only for this search.
          </p>
        )}

        {kitchens?.length === 0 && (
          <EmptyState
            icon="📍"
            title="No kitchens found nearby"
            text="Try a larger radius. Kitchens appear here once they have saved their location."
          />
        )}

        {kitchens?.length > 0 && (
          <div className="kitchen-list">
            <button
              className={'kitchen-chip' + (kitchenId === null ? ' active' : '')}
              onClick={() => setKitchenId(null)}
            >
              <b>All kitchens</b>
              <span>Show every menu</span>
            </button>

            {kitchens.map((k) => (
              <button
                key={k.id}
                className={'kitchen-chip' + (kitchenId === k.id ? ' active' : '')}
                onClick={() => setKitchenId(k.id)}
              >
                <b>{k.businessName}</b>
                <span>
                  {[k.area, k.city].filter(Boolean).join(', ')} · {k.distanceKm} km
                </span>
              </button>
            ))}
          </div>
        )}
      </section>

      {/* TODAY'S MENU */}
      <section className="section-block">
        <div className="section-title">
          <div>
            <span className="eyebrow">FRESH FROM THE KITCHEN</span>
            <h2>Today's menu</h2>
          </div>
          <span className="soft-pill">
            {shownMenu?.length ?? '…'} meals available
          </span>
        </div>

        {mErr && <p className="alert alert-error">{mErr}</p>}

        {shownMenu?.length === 0 && (
          <EmptyState
            icon="🍽️"
            title="No meals found"
            text={kitchenId
              ? 'This kitchen has no meals on this date. Try another date or kitchen.'
              : 'Try another date to discover available tiffins.'}
          />
        )}

        <div className="meal-grid">
          {shownMenu?.map((m, index) => (
            <article className="meal-card" key={m.id}>
              <div className={`meal-art meal-art-${index % 4}`}>
                <span className="meal-emoji">
                  {['🍛', '🥗', '🍱', '🥘'][index % 4]}
                </span>
                <span className="meal-label">HOMEMADE</span>
              </div>

              <div className="meal-content">
                <div className="meal-provider">
                  {m.provider?.businessName || m.provider?.name || 'Local kitchen'}
                </div>

                <h3>{m.dishName}</h3>

                <div className="meal-meta">
                  <span>✦ Freshly prepared</span>
                  <b>{inr(m.price)}</b>
                </div>

                <div className="meal-actions">
                  <label className="quantity-label">
                    Qty
                    <input
                      className="qty-input"
                      type="number"
                      min="1"
                      max="20"
                      value={qty[m.id] || 1}
                      onChange={(e) =>
                        setQty({ ...qty, [m.id]: e.target.value })
                      }
                    />
                  </label>

                  <button
                    className="button button-primary"
                    onClick={() => order(m.id)}
                  >
                    Add to order <span>+</span>
                  </button>
                </div>
              </div>
            </article>
          ))}
        </div>

        {menu === null && !mErr && (
          <div className="loading-line">Finding fresh meals for you…</div>
        )}
      </section>

      {/* MY ORDERS */}
      <section className="section-block">
        <div className="section-title">
          <div>
            <span className="eyebrow">YOUR FOOD JOURNEY</span>
            <h2>My orders</h2>
          </div>

          <span className="soft-pill">
            {orders?.length ?? '…'} total orders
          </span>
        </div>

        {!orders?.length && orders !== null && (
          <EmptyState
            icon="🧾"
            title="No orders yet"
            text="Your next delicious meal is just a few clicks away."
          />
        )}

        <div className="orders-list">
          {orders?.slice().reverse().map((o) => {
            const refundStatus =
              refundStatuses[o.id] || o.refundStatus || 'PENDING';

            return (
              <article className="order-card" key={o.id}>
                <div className="order-icon">🍱</div>

                <div className="order-info">
                  <b>{o.menuItem?.dishName || 'Tiffin order'}</b>
                  <span>
                    Order #{o.id} · {o.menuItem?.menuDate} · Qty {o.quantity}
                  </span>
                </div>

                <div className="order-bill">
                  <strong className="order-total">
                    {inr(o.totalAmount)}
                  </strong>
                  <small>
                    Food {inr(o.foodAmount)} + Platform fee {inr(o.platformFee)}
                  </small>
                </div>

                <span className={'status-pill ' + o.status}>
                  {o.status.replace('_', ' ')}
                </span>

                {/* REFUND INFORMATION */}
                {o.refundId && (
                  <div className="refund-info">
                    <small className="muted">
                      Refund ID: {o.refundId}
                    </small>

                    <small className="muted">
                      Refund status: <strong>{refundStatus}</strong>
                    </small>

                    <button
                      className="button button-light button-small"
                      onClick={() => checkRefundStatus(o)}
                      disabled={!!checkingRefunds[o.id]}
                    >
                      {checkingRefunds[o.id]
                        ? 'Checking…'
                        : 'Check refund status ↻'}
                    </button>
                  </div>
                )}

                {o.status === 'PENDING_PAYMENT' && (
                  <>
                    <button
                      className="button button-primary button-small"
                      onClick={() => pay(o)}
                    >
                      Pay now →
                    </button>

                    <button
                      className="button button-light button-small"
                      onClick={() => cancelOrder(o)}
                    >
                      Cancel
                    </button>
                  </>
                )}

                {o.status === 'CONFIRMED' && (
                  <button
                    className="button button-light button-small"
                    onClick={() => cancelPaid(o)}
                  >
                    Cancel and refund
                  </button>
                )}
              </article>
            );
          })}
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
  const [stats, , reloadStats] = useLoad(() => api('/admin/stats'), []);
  const [msg, setMsg] = useState('');
  const approve = async (id) => {
    try { await api(`/admin/providers/${id}/approve`, { method: 'PATCH' }); setMsg('Provider approved successfully.'); reload(); reloadStats(); }
    catch (e) { setMsg(e.message); }
  };

  return (
    <div className="portal">
      <PageHeading eyebrow="KEEP THE COMMUNITY THRIVING" title="Admin dashboard" description="Review local kitchens and keep an eye on the platform." />
      <div className="stats-grid">
        <div className="stat-card"><span className="stat-icon">💰</span><span>Platform fees</span><b>{stats ? inr(stats.platformRevenue) : '—'}</b><small>Gross, before gateway charges</small></div>
        <div className="stat-card"><span className="stat-icon">📦</span><span>Paid orders</span><b>{stats?.paidOrders ?? '—'}</b><small>{stats ? `${stats.unpaidOrders} unpaid · ${stats.cancelledOrders} cancelled` : ''}</small></div>
        <div className="stat-card"><span className="stat-icon">🍲</span><span>Food sales</span><b>{stats ? inr(stats.foodSales) : '—'}</b><small>Owed to kitchens</small></div>
        <div className="stat-card"><span className="stat-icon">🏡</span><span>Approved kitchens</span><b>{stats?.approvedKitchens ?? '—'}</b><small>Live on the platform</small></div>
      </div>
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