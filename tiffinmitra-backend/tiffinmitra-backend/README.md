# TiffinMitra backend (MVP core)
Requires Java 25, Maven, PostgreSQL.
1. `createdb tiffinmitra`
2. Set env vars: DB_PASSWORD, JWT_SECRET (32+ random chars)
3. `mvn spring-boot:run` (tables are auto-created)
4. First admin: register a CUSTOMER, then in psql:
   `UPDATE users SET role='ADMIN', approved=true WHERE email='you@example.com';`

## API
POST /api/auth/register | /api/auth/login
GET  /api/menus?date=YYYY-MM-DD                 (public)
POST /api/menus, GET /api/menus/mine            (PROVIDER, approved)
POST /api/orders, GET /api/orders/mine          (CUSTOMER)
GET  /api/orders/provider?date=                 (PROVIDER: confirmed orders + meal counts)
PATCH /api/orders/{id}/status?status=PREPARING|DELIVERED (PROVIDER)
GET  /api/admin/providers/pending, PATCH /api/admin/providers/{id}/approve (ADMIN)
PATCH /api/admin/orders/{id}/confirm-payment?paymentRef=  (TEMPORARY: replace with Razorpay webhook)
