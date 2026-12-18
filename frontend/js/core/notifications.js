/**
 * EventQR Unified Notification Center (User & Organizer)
 */
(function (global) {
    'use strict';

    if (global.__eqrNotificationsLoaded) return;
    global.__eqrNotificationsLoaded = true;

    let allNotifications = [];

    function getUserId() {
        if (global.EventQRApi) return global.EventQRApi.getUserId();
        try {
            const u = JSON.parse(localStorage.getItem('currentUser'));
            return u ? (u.user_id ?? u.id ?? null) : null;
        } catch (_) {
            return null;
        }
    }

    function escapeHtml(text) {
        if (global.EventQRApi) return global.EventQRApi.escapeHtml(text);
        const div = document.createElement('div');
        div.textContent = text ?? '';
        return div.innerHTML;
    }

    function formatTimeAgo(dateString) {
        if (!dateString) return '';
        const date = new Date(dateString);
        if (isNaN(date.getTime())) return '';
        const diffSec = Math.floor((Date.now() - date.getTime()) / 1000);
        if (diffSec < 60) return 'Vừa xong';
        const diffMin = Math.floor(diffSec / 60);
        if (diffMin < 60) return `${diffMin} phút trước`;
        const diffHr = Math.floor(diffMin / 60);
        if (diffHr < 24) return `${diffHr} giờ trước`;
        const diffDay = Math.floor(diffHr / 24);
        if (diffDay < 7) return `${diffDay} ngày trước`;
        return date.toLocaleDateString('vi-VN');
    }

    async function apiFetch(path, method = 'GET') {
        if (global.EventQRApi) {
            return global.EventQRApi.request(path, { method });
        }
        const res = await fetch(`http://localhost:8080/api${path}`, { method });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
    }

    async function loadNotifications(userId) {
        const uid = userId || getUserId();
        if (!uid) return;
        try {
            const list = await apiFetch(`/notifications/user/${uid}`);
            allNotifications = Array.isArray(list) ? list : [];
            renderNotifications();
            renderBadgeCount(allNotifications.filter((n) => n.status === 'unread').length);
        } catch (err) {
            const listEl = document.getElementById('notificationList');
            if (listEl) {
                listEl.innerHTML = '<div class="notification-empty">Không thể tải thông báo</div>';
            }
        }
    }

    async function updateNotificationBadge(userId) {
        const uid = userId || getUserId();
        if (!uid) return;
        try {
            const data = await apiFetch(`/notifications/user/${uid}/count`);
            renderBadgeCount(data && typeof data.count === 'number' ? data.count : 0);
        } catch (_) {
            // Silent fail when offline
        }
    }

    function renderBadgeCount(count) {
        const badge = document.getElementById('notification-badge');
        if (!badge) return;
        if (count > 0) {
            badge.textContent = count > 99 ? '99+' : String(count);
            badge.style.display = 'inline-flex';
        } else {
            badge.textContent = '0';
            badge.style.display = 'none';
        }
    }

    function renderNotifications() {
        const listEl = document.getElementById('notificationList');
        if (!listEl) return;

        if (!allNotifications.length) {
            listEl.innerHTML = '<div class="notification-empty">Chưa có thông báo nào</div>';
            return;
        }

        const sorted = [...allNotifications].sort((a, b) => {
            const aUnread = a.status === 'unread' ? 1 : 0;
            const bUnread = b.status === 'unread' ? 1 : 0;
            if (aUnread !== bUnread) return bUnread - aUnread;
            return new Date(b.createdAt || 0).getTime() - new Date(a.createdAt || 0).getTime();
        });

        listEl.innerHTML = sorted
            .map((notif) => {
                const isUnread = notif.status === 'unread';
                return `
                <div class="notification-item ${isUnread ? 'unread' : ''}"
                     data-notif-id="${notif.notificationId}"
                     onclick="handleNotificationClick(${notif.notificationId}, ${notif.userId})">
                    <div class="notification-item-icon">
                        <i class="fas fa-bell"></i>
                    </div>
                    <div class="notification-item-content">
                        <div class="notification-item-title">${escapeHtml(notif.title || 'Thông báo')}</div>
                        <div class="notification-item-message">${escapeHtml(notif.message || '')}</div>
                        <div class="notification-item-time">${formatTimeAgo(notif.createdAt)}</div>
                    </div>
                </div>`;
            })
            .join('');
    }

    async function handleNotificationClick(notificationId, userId) {
        const uid = userId || getUserId();
        if (!uid || !notificationId) return;
        try {
            await apiFetch(`/notifications/${notificationId}/read?userId=${uid}`, 'PUT');
            const target = allNotifications.find((n) => n.notificationId === notificationId);
            if (target) target.status = 'read';
            renderNotifications();
            renderBadgeCount(allNotifications.filter((n) => n.status === 'unread').length);
        } catch (_) {
            // Ignore transient error
        }
    }

    async function markAllNotificationsAsRead() {
        const uid = getUserId();
        if (!uid) return;
        try {
            await apiFetch(`/notifications/user/${uid}/read-all`, 'PUT');
            allNotifications.forEach((n) => {
                n.status = 'read';
            });
            renderNotifications();
            renderBadgeCount(0);
        } catch (_) {
            // Fallback for older endpoints
            const unread = allNotifications.filter((n) => n.status === 'unread');
            await Promise.all(
                unread.map((n) => apiFetch(`/notifications/${n.notificationId}/read?userId=${uid}`, 'PUT').catch(() => null))
            );
            allNotifications.forEach((n) => {
                n.status = 'read';
            });
            renderNotifications();
            renderBadgeCount(0);
        }
    }

    function toggleNotificationPanel() {
        const panel = document.getElementById('notificationPanel');
        if (!panel) return;
        const isOpening = !panel.classList.contains('active') && !panel.classList.contains('show');
        panel.classList.toggle('active', isOpening);
        panel.classList.toggle('show', isOpening);
        if (isOpening) {
            loadNotifications();
        }
    }

    function viewAllNotifications() {
        loadNotifications();
    }

    function pushRealtimeNotification(notificationData) {
        if (!notificationData) return;
        const exists = allNotifications.some(
            (n) => n.notificationId && n.notificationId === notificationData.notificationId
        );
        if (!exists) {
            allNotifications.unshift({
                notificationId: notificationData.notificationId || Date.now(),
                userId: notificationData.userId || getUserId(),
                eventId: notificationData.eventId || null,
                title: notificationData.title || 'Thông báo mới',
                message: notificationData.message || '',
                status: 'unread',
                createdAt: notificationData.createdAt || new Date().toISOString()
            });
            renderNotifications();
            renderBadgeCount(allNotifications.filter((n) => n.status === 'unread').length);
        } else {
            updateNotificationBadge();
        }
    }

    document.addEventListener('click', (e) => {
        const panel = document.getElementById('notificationPanel');
        const btn = document.getElementById('notificationBtn');
        if (panel && (panel.classList.contains('active') || panel.classList.contains('show'))) {
            if (!panel.contains(e.target) && (!btn || !btn.contains(e.target))) {
                panel.classList.remove('active', 'show');
            }
        }
    });

    document.addEventListener('DOMContentLoaded', () => {
        const uid = getUserId();
        if (uid && document.getElementById('notification-badge')) {
            loadNotifications(uid);
        }
    });

    global.initNotifications = () => loadNotifications();
    global.loadNotifications = loadNotifications;
    global.updateNotificationBadge = updateNotificationBadge;
    global.toggleNotificationPanel = toggleNotificationPanel;
    global.handleNotificationClick = handleNotificationClick;
    global.markAllNotificationsAsRead = markAllNotificationsAsRead;
    global.viewAllNotifications = viewAllNotifications;
    global.addNotificationToPanel = pushRealtimeNotification;
})(typeof window !== 'undefined' ? window : globalThis);
