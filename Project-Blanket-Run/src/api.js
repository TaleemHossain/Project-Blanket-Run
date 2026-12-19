const API_BASE = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const AUTH_STORAGE_KEY = 'blanket-run-auth';

export function loadAuth() {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveAuth(auth) {
  if (!auth) {
    localStorage.removeItem(AUTH_STORAGE_KEY);
    return;
  }
  localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(auth));
}

let refreshPromise = null;

async function refreshAccessToken() {
  if (refreshPromise) return refreshPromise;
  const auth = loadAuth();
  if (!auth?.refreshToken) return null;

  refreshPromise = (async () => {
    try {
      const res = await fetch(`${API_BASE}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: auth.refreshToken }),
      });
      const json = await res.json().catch(() => null);
      if (!res.ok || !json?.success) {
        saveAuth(null);
        return null;
      }
      saveAuth(json.data);
      return json.data.accessToken;
    } catch {
      saveAuth(null);
      return null;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

export async function request(path, options = {}, retryOn401 = true) {
  const auth = loadAuth();
  const headers = { ...(options.headers || {}) };
  if (options.body && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  if (auth?.accessToken && !options.skipAuth) {
    headers.Authorization = `Bearer ${auth.accessToken}`;
  }

  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });

  if (res.status === 401 && retryOn401 && !options.skipAuth && auth?.refreshToken) {
    const newToken = await refreshAccessToken();
    if (newToken) {
      return request(path, options, false);
    }
  }

  const json = await res.json().catch(() => null);
  if (!res.ok || (json && json.success === false)) {
    const fieldDetails = json?.data && typeof json.data === 'object'
      ? Object.values(json.data).filter((v) => typeof v === 'string').join(', ')
      : '';
    const msg = fieldDetails ? `${json?.message || 'Error'}: ${fieldDetails}` : (json?.message || `Request failed (${res.status})`);
    const err = new Error(msg);
    err.status = res.status;
    err.data = json?.data;
    throw err;
  }
  return json?.data;
}

export async function uploadImage(file, resourceType) {
  const presigned = await request('/api/v1/files/presigned-upload', {
    method: 'POST',
    body: JSON.stringify({
      resourceType,
      contentType: file.type,
      fileSizeBytes: file.size,
    }),
  });

  const isLocalUpload = presigned.uploadUrl.startsWith('/');
  const targetUrl = isLocalUpload ? `${API_BASE}${presigned.uploadUrl}` : presigned.uploadUrl;
  const headers = { ...(presigned.requiredHeaders || {}) };
  if (isLocalUpload) {
    const auth = loadAuth();
    if (auth?.accessToken) {
      headers.Authorization = `Bearer ${auth.accessToken}`;
    }
  }

  const putRes = await fetch(targetUrl, {
    method: presigned.method || 'PUT',
    headers,
    body: file,
  });
  if (!putRes.ok) {
    throw new Error(`Image upload failed (${putRes.status})`);
  }
  return presigned.objectKey;
}

export const api = {
  // Auth
  register: (body) => request('/api/v1/auth/register', { method: 'POST', body: JSON.stringify(body), skipAuth: true }),
  verifyEmail: (body) => request('/api/v1/auth/verify-email', { method: 'POST', body: JSON.stringify(body), skipAuth: true }),
  resendCode: (email) => request('/api/v1/auth/resend-code', { method: 'POST', body: JSON.stringify({ email }), skipAuth: true }),
  login: (body) => request('/api/v1/auth/login', { method: 'POST', body: JSON.stringify(body), skipAuth: true }),
  logout: (refreshToken) => request('/api/v1/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }),

  // Users
  getMe: () => request('/api/v1/users/me'),
  updateMe: (body) => request('/api/v1/users/me', { method: 'PUT', body: JSON.stringify(body) }),
  updateLocation: (body) => request('/api/v1/users/me/location', { method: 'PATCH', body: JSON.stringify(body) }),

  // Requests
  getPendingRequests: () => request('/api/v1/requests/pending'),
  getMyRequests: () => request('/api/v1/requests/my'),
  createRequest: (body) => request('/api/v1/requests', { method: 'POST', body: JSON.stringify(body) }),
  cancelRequest: (id) => request(`/api/v1/requests/${id}`, { method: 'DELETE' }),

  // Deliveries
  acceptRequest: (requestId, amount) => request(`/api/v1/requests/${requestId}/accept`, { method: 'POST', body: JSON.stringify({ amount }) }),
  approveDelivery: (deliveryId) => request(`/api/v1/deliveries/${deliveryId}/approve`, { method: 'POST' }),
  rejectDelivery: (deliveryId) => request(`/api/v1/deliveries/${deliveryId}/reject`, { method: 'POST' }),
  deliverDelivery: (deliveryId) => request(`/api/v1/deliveries/${deliveryId}/deliver`, { method: 'POST' }),
  getMyDeliveries: () => request('/api/v1/deliveries/my'),
  getOngoingDeliveries: () => request('/api/v1/deliveries/ongoing'),
  verifyDelivery: (deliveryId, code) => request(`/api/v1/deliveries/${deliveryId}/verify`, { method: 'POST', body: JSON.stringify({ code }) }),
  withdrawDelivery: (deliveryId) => request(`/api/v1/deliveries/${deliveryId}/withdraw`, { method: 'POST' }),

  // Inventory
  addInventory: (body) => request('/api/v1/inventory', { method: 'POST', body: JSON.stringify(body) }),
  getMyInventory: () => request('/api/v1/inventory/my'),
  getNearbyInventory: () => request('/api/v1/inventory/nearby'),
  deleteInventory: (id) => request(`/api/v1/inventory/${id}`, { method: 'DELETE' }),

  // Claims
  submitClaim: (inventoryId, amount) => request(`/api/v1/inventory/${inventoryId}/claim`, { method: 'POST', body: JSON.stringify({ amount }) }),
  approveClaim: (claimId) => request(`/api/v1/claims/${claimId}/approve`, { method: 'POST' }),
  rejectClaim: (claimId) => request(`/api/v1/claims/${claimId}/reject`, { method: 'POST' }),
  deliverClaim: (claimId) => request(`/api/v1/claims/${claimId}/deliver`, { method: 'POST' }),
  verifyClaim: (claimId, code) => request(`/api/v1/claims/${claimId}/verify`, { method: 'POST', body: JSON.stringify({ code }) }),
  getMyClaims: () => request('/api/v1/claims/my'),
  getIncomingClaims: () => request('/api/v1/claims/incoming'),

  // Chat & Notifications
  getChatContacts: () => request('/api/v1/chat/contacts'),
  startConversation: (recipientId) => request('/api/v1/chat/conversations', { method: 'POST', body: JSON.stringify({ recipientId }) }),
  getInbox: () => request('/api/v1/chat/conversations'),
  getMessages: (conversationId) => request(`/api/v1/chat/conversations/${conversationId}/messages?page=0&size=50`),
  sendMessageRest: (conversationId, content) => request(`/api/v1/chat/conversations/${conversationId}/messages`, { method: 'POST', body: JSON.stringify({ conversationId, content }) }),
  markConversationRead: (conversationId) => request(`/api/v1/chat/conversations/${conversationId}/read`, { method: 'POST' }),
  getNotifications: () => request('/api/v1/notifications'),

  // Map & Files
  getNearbyMap: (lat, lng, radiusKm = 500) => {
    const params = new URLSearchParams({ radiusKm: String(radiusKm), size: '100' });
    if (lat != null && lng != null) {
      params.set('lat', String(lat));
      params.set('lng', String(lng));
    }
    return request(`/api/v1/map/nearby?${params.toString()}`);
  },
  getImageViewUrl: (key) => request(`/api/v1/files/view-url?key=${encodeURIComponent(key)}`),
  fetchImageObjectUrl: async (key) => {
    const { url } = await request(`/api/v1/files/view-url?key=${encodeURIComponent(key)}`);
    if (!url.startsWith('/')) return { src: url, revoke: false };
    const auth = loadAuth();
    const res = await fetch(`${API_BASE}${url}`, {
      headers: auth?.accessToken ? { Authorization: `Bearer ${auth.accessToken}` } : {},
    });
    if (!res.ok) throw new Error('Could not load image');
    const blob = await res.blob();
    return { src: URL.createObjectURL(blob), revoke: true };
  },
};
