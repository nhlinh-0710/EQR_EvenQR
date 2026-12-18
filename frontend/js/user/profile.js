/**
 * EventQR User Account Profile Controller (Synced with MySQL Backend)
 */
(function (global) {
    'use strict';

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth();
        if (!userData) return;

        populateProfileInfo(userData);
        loadRegisteredEvents(EventQRApi.getUserId(userData));

        document.getElementById('btnOpenUserEditModal')?.addEventListener('click', openEditProfile);
        document.getElementById('userProfileForm')?.addEventListener('submit', (e) => {
            e.preventDefault();
            saveProfile();
        });
    });

    function populateProfileInfo(user) {
        if (!user) return;
        const name = user.name || 'Người tham dự';
        const roleLabels = {
            admin: 'Quản trị viên',
            organizer: 'Ban tổ chức',
            user: 'Người tham dự sự kiện'
        };

        setText('profile-name', name);
        setText('profile-role', roleLabels[(user.role || 'user').toLowerCase()] || 'Người tham dự sự kiện');
        setText('profile-email-text', user.email || '-');
        setText('profile-phone-text', user.phone || 'Chưa cập nhật');

        const avatar = document.getElementById('profile-avatar');
        if (avatar) {
            avatar.src = `https://ui-avatars.com/api/?name=${encodeURIComponent(name)}&background=4f46e5&color=fff&size=200`;
        }

        if (user.created_at || user.createdAt) {
            const d = new Date(user.created_at || user.createdAt);
            if (!isNaN(d.getTime())) {
                setText('stat-member', d.toLocaleDateString('vi-VN', { month: 'short', year: 'numeric' }));
            }
        }
    }

    async function loadRegisteredEvents(userId) {
        const grid = document.getElementById('userProfileTicketsGrid') || document.querySelector('.ap-grid');
        if (!grid || !userId) return;

        try {
            const list = await EventQRApi.get(`/user/${userId}/tickets`);
            const tickets = Array.isArray(list) ? list : [];

            setText('stat-events', String(tickets.length));
            setText('stat-tickets', String(tickets.filter((t) => !t.cancelled).length));
            setText('stat-checkins', String(tickets.filter((t) => t.checkedIn).length));

            if (!tickets.length) {
                grid.innerHTML = `
                    <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                        <i class="fas fa-ticket-alt"></i>
                        <p>Bạn chưa đăng ký sự kiện nào.</p>
                    </div>
                `;
                return;
            }

            grid.innerHTML = tickets
                .slice(0, 3)
                .map((t) => {
                    const img = EventQRApi.resolveImageUrl(t.imageUrl);
                    const meta = t.cancelled
                        ? { label: 'Đã hủy', badgeClass: 'eqr-badge-danger' }
                        : t.checkedIn
                          ? { label: 'Đã Check-in', badgeClass: 'eqr-badge-success' }
                          : EventQRApi.statusMeta(t.eventStatus, t.startTime, t.endTime);

                    return `
                        <article class="ap-card">
                            <div class="ap-card-cover">
                                <img loading="lazy" src="${EventQRApi.escapeHtml(img)}" alt="${EventQRApi.escapeHtml(t.eventTitle)}">
                            </div>
                            <div class="ap-meta">
                                <h3>${EventQRApi.escapeHtml(t.eventTitle || 'Sự kiện')}</h3>
                                <p class="meta-line">
                                    <i class="fas fa-calendar-alt"></i> ${EventQRApi.formatDateTime(t.startTime)}
                                </p>
                                <p class="meta-line">
                                    <i class="fas fa-map-marker-alt"></i> ${EventQRApi.escapeHtml(t.location || 'Chưa cập nhật')}
                                </p>
                                <p style="font-size: 13px; color: var(--eqr-text-secondary);">
                                    Mã vé: <strong>${EventQRApi.escapeHtml(t.ticketCode || '#' + t.ticketId)}</strong>
                                </p>
                                <div class="ap-tags" style="margin-top: 8px;">
                                    <span class="eqr-badge ${meta.badgeClass}">${meta.label}</span>
                                </div>
                            </div>
                        </article>
                    `;
                })
                .join('');
        } catch (_) {
            grid.innerHTML = `<div class="eqr-empty-box" style="grid-column: 1 / -1;"><p>Không thể tải dữ liệu vé.</p></div>`;
        }
    }

    function openEditProfile() {
        const user = EventQRApi.getUser();
        if (!user) return;
        document.getElementById('editUserName').value = user.name || '';
        document.getElementById('editUserPhone').value = user.phone || '';
        document.getElementById('editUserCurrentPassword').value = '';
        document.getElementById('editUserNewPassword').value = '';
        document.getElementById('profileEditModal')?.classList.add('open');
    }

    function closeEditProfile() {
        document.getElementById('profileEditModal')?.classList.remove('open');
    }

    async function saveProfile() {
        const user = EventQRApi.getUser();
        const userId = EventQRApi.getUserId(user);
        if (!userId) return;

        const name = document.getElementById('editUserName')?.value.trim() || '';
        const phone = document.getElementById('editUserPhone')?.value.trim() || '';
        const currentPassword = document.getElementById('editUserCurrentPassword')?.value || '';
        const newPassword = document.getElementById('editUserNewPassword')?.value || '';

        if (!name) {
            EventQRApi.showToast('Họ và tên không được để trống', 'error');
            return;
        }

        try {
            const res = await EventQRApi.put(`/auth/profile/${userId}`, {
                name,
                phone,
                currentPassword: currentPassword || null,
                newPassword: newPassword || null
            });

            const updatedUser = EventQRApi.setSession(res);
            populateProfileInfo(updatedUser);
            if (typeof window.initAuth === 'function') {
                window.initAuth();
            }
            closeEditProfile();
            EventQRApi.showToast('Cập nhật hồ sơ cá nhân thành công!', 'success');
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể cập nhật hồ sơ', 'error');
        }
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    global.openEditProfile = openEditProfile;
    global.closeEditProfile = closeEditProfile;
    global.saveProfile = saveProfile;
})(typeof window !== 'undefined' ? window : globalThis);
