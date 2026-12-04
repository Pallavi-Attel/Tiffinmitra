const API = import.meta.env.VITE_API || 'http://localhost:8080/api';

export const getAuth = () => JSON.parse(localStorage.getItem('auth') || 'null');
export const setAuth = (a) => (
  a ? localStorage.setItem('auth', JSON.stringify(a)) : localStorage.removeItem('auth')
);

export async function api(path, { method = 'GET', body } = {}) {
  const a = getAuth();
  const res = await fetch(API + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(a ? { Authorization: 'Bearer ' + a.token } : {})
    },
    body: body ? JSON.stringify(body) : undefined
  });

  const data = await res.json().catch(() => null);
  if (res.status === 401 || res.status === 403) {
    if (a && res.status === 401) {
      setAuth(null);
      window.location.href = '/login';
    }
  }
  if (!res.ok) throw new Error(data?.error || data?.message || 'Request failed (' + res.status + ')');
  return data;
}
