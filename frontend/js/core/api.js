/**
 * EventQR Core API & UI Utilities
 * Centralized HTTP client (with JWT Bearer auth), URL helpers, XSS escaping, and Toast notifications.
 */
(function (global) {
    'use strict';

    const API_ORIGIN = global.EVENTQR_API_ORIGIN || 'http://localhost:8080';
    const API_BASE = `${API_ORIGIN}/api`;
    const STORAGE_USER_KEY = 'currentUser';
    const STORAGE_TOKEN_KEY = 'eventqr_token';

    const DEFAULT_EVENT_IMAGE =
        'https://images.unsplash.com/photo-1540575467063-178a50c2df87?q=80&auto=format&fit=crop&w=1200';

    function getToken() {
        const directToken = localStorage.getItem(STORAGE_TOKEN_KEY);
        if (directToken) return directToken;
        const user = getUser();
        return user && user.token ? user.token : null;
    }

    function getUser() {
        const raw = localStorage.getItem(STORAGE_USER_KEY);
        if (!raw) return null;
        try {
            const parsed = JSON.parse(raw);
            if (parsed && !parsed.user_id && parsed.id) {
                parsed.user_id = parsed.id;
            }
            return parsed;
        } catch (e) {
            localStorage.removeItem(STORAGE_USER_KEY);
            return null;
        }
    }

    function getUserId(user) {
        const u = user || getUser();
        if (!u) return null;
        return u.user_id ?? u.userId ?? u.id ?? null;
    }

    function setSession(authData) {
        if (!authData) return;
        const account = authData.account || authData;
        const role = (authData.role || account.role || 'user').toLowerCase();
        const token = authData.token || getToken() || null;
        const userData = {
            ...account,
            user_id: account.user_id ?? account.id ?? account.userId,
            role
        };
        if (token) {
            userData.token = token;
            localStorage.setItem(STORAGE_TOKEN_KEY, token);
        }
        localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(userData));
        return userData;
    }

    function clearSession() {
        localStorage.removeItem(STORAGE_USER_KEY);
        localStorage.removeItem(STORAGE_TOKEN_KEY);
    }

    function buildHeaders(customHeaders = {}, isFormData = false) {
        const headers = { ...customHeaders };
        const token = getToken();
        if (token && !headers['Authorization']) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        const user = getUser();
        const uid = getUserId(user);
        if (user && (user.role === 'organizer' || user.role === 'admin') && uid && !headers['X-Organizer-Id']) {
            headers['X-Organizer-Id'] = String(uid);
        }
        if (!isFormData && !headers['Content-Type']) {
            headers['Content-Type'] = 'application/json';
        }
        return headers;
    }

    async function request(endpoint, options = {}) {
        const url = endpoint.startsWith('http')
            ? endpoint
            : `${API_BASE}${endpoint.startsWith('/') ? endpoint : '/' + endpoint}`;

        const isFormData = options.body instanceof FormData;
        const fetchOptions = {
            method: options.method || 'GET',
            ...options,
            headers: buildHeaders(options.headers || {}, isFormData)
        };

        if (fetchOptions.body && !isFormData && typeof fetchOptions.body === 'object') {
            fetchOptions.body = JSON.stringify(fetchOptions.body);
        }

        const response = await fetch(url, fetchOptions);

        if (response.status === 401 && !endpoint.includes('/auth/login')) {
            clearSession();
            if (typeof global.redirectToHome === 'function') {
                global.redirectToHome();
            }
            throw new Error('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
        }

        if (options.responseType === 'blob') {
            if (!response.ok) {
                throw new Error(`Không thể tải tệp (HTTP ${response.status})`);
            }
            return response.blob();
        }

        const contentType = response.headers.get('content-type') || '';
        let payload = null;
        if (contentType.includes('application/json')) {
            payload = await response.json().catch(() => null);
        } else {
            const text = await response.text();
            try {
                payload = text ? JSON.parse(text) : null;
            } catch (_) {
                payload = text;
            }
        }

        if (!response.ok) {
            const msg =
                (payload && typeof payload === 'object' && payload.message) ||
                (typeof payload === 'string' && payload) ||
                `Yêu cầu thất bại (HTTP ${response.status})`;
            const err = new Error(msg);
            err.status = response.status;
            err.payload = payload;
            throw err;
        }

        return payload;
    }

    function resolveImageUrl(imageUrl, fallback = DEFAULT_EVENT_IMAGE) {
        if (!imageUrl || typeof imageUrl !== 'string' || !imageUrl.trim()) {
            return fallback;
        }
        const trimmed = imageUrl.trim();
        if (trimmed.startsWith('http://') || trimmed.startsWith('https://') || trimmed.startsWith('data:')) {
            return trimmed;
        }
        if (trimmed.startsWith('/')) {
            return `${API_ORIGIN}${trimmed}`;
        }
        return `${API_ORIGIN}/images/${trimmed}`;
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        const div = document.createElement('div');
        div.textContent = String(value);
        return div.innerHTML;
    }

    function formatDateTime(isoString) {
        if (!isoString) return 'Chưa xác định';
        const d = new Date(isoString);
        if (isNaN(d.getTime())) return 'Chưa xác định';
        return d.toLocaleString('vi-VN', {
            hour: '2-digit',
            minute: '2-digit',
            day: '2-digit',
            month: '2-digit',
            year: 'numeric'
        });
    }

    function formatDateRange(startIso, endIso) {
        if (!startIso) return 'Chưa xác định thời gian';
        const s = formatDateTime(startIso);
        if (!endIso) return s;
        const e = formatDateTime(endIso);
        return `${s} → ${e}`;
    }

    function statusMeta(rawStatus, startTime, endTime) {
        const upper = (rawStatus || '').toUpperCase().trim();
        if (upper === 'CANCELLED') {
            return { key: 'cancelled', code: 'CANCELLED', label: 'Đã hủy', badgeClass: 'eqr-badge-danger' };
        }
        if (upper === 'DRAFT') {
            return { key: 'draft', code: 'DRAFT', label: 'Bản nháp', badgeClass: 'eqr-badge-neutral' };
        }
        if (startTime && endTime) {
            const now = new Date();
            const s = new Date(startTime);
            const e = new Date(endTime);
            if (!isNaN(s.getTime()) && !isNaN(e.getTime())) {
                if (e < now) return { key: 'ended', code: 'COMPLETED', label: 'Đã kết thúc', badgeClass: 'eqr-badge-muted' };
                if (s > now) return { key: 'upcoming', code: 'UPCOMING', label: 'Sắp diễn ra', badgeClass: 'eqr-badge-info' };
                return { key: 'ongoing', code: 'ONGOING', label: 'Đang diễn ra', badgeClass: 'eqr-badge-success' };
            }
        }
        if (upper === 'COMPLETED' || upper === 'ENDED' || upper === 'FINISHED') {
            return { key: 'ended', code: 'COMPLETED', label: 'Đã kết thúc', badgeClass: 'eqr-badge-muted' };
        }
        if (upper === 'ONGOING') {
            return { key: 'ongoing', code: 'ONGOING', label: 'Đang diễn ra', badgeClass: 'eqr-badge-success' };
        }
        if (upper === 'UPCOMING') {
            return { key: 'upcoming', code: 'UPCOMING', label: 'Sắp diễn ra', badgeClass: 'eqr-badge-info' };
        }
        return { key: 'draft', code: 'DRAFT', label: 'Bản nháp', badgeClass: 'eqr-badge-neutral' };
    }

    function ensureToastContainer() {
        let container = document.getElementById('eqr-toast-container');
        if (!container && document.body) {
            container = document.createElement('div');
            container.id = 'eqr-toast-container';
            container.className = 'eqr-toast-container';
            document.body.appendChild(container);
        }
        return container;
    }

    function showToast(message, type = 'info') {
        const container = ensureToastContainer();
        if (!container) return;

        const iconMap = {
            success: 'fa-check-circle',
            error: 'fa-exclamation-circle',
            warning: 'fa-exclamation-triangle',
            info: 'fa-info-circle'
        };
        const safeType = iconMap[type] ? type : 'info';

        const toast = document.createElement('div');
        toast.className = `eqr-toast eqr-toast-${safeType} notification notification-${safeType}`;
        toast.innerHTML = `
            <i class="fas ${iconMap[safeType]} eqr-toast-icon"></i>
            <span class="eqr-toast-text">${escapeHtml(message)}</span>
            <button type="button" class="eqr-toast-close" aria-label="Đóng">&times;</button>
        `;

        toast.querySelector('.eqr-toast-close').addEventListener('click', () => toast.remove());
        container.appendChild(toast);

        setTimeout(() => {
            toast.classList.add('eqr-toast-leaving');
            setTimeout(() => toast.remove(), 260);
        }, 4200);
    }

    const EventQRApi = {
        API_ORIGIN,
        API_BASE,
        DEFAULT_EVENT_IMAGE,
        getToken,
        getUser,
        getUserId,
        setSession,
        clearSession,
        request,
        get: (endpoint, opts) => request(endpoint, { ...opts, method: 'GET' }),
        post: (endpoint, body, opts) => request(endpoint, { ...opts, method: 'POST', body }),
        put: (endpoint, body, opts) => request(endpoint, { ...opts, method: 'PUT', body }),
        del: (endpoint, opts) => request(endpoint, { ...opts, method: 'DELETE' }),
        resolveImageUrl,
        escapeHtml,
        formatDateTime,
        formatDateRange,
        statusMeta,
        showToast
    };

    global.EventQRApi = EventQRApi;
    if (typeof global.showNotification !== 'function') {
        global.showNotification = showToast;
    }
})(typeof window !== 'undefined' ? window : globalThis);
