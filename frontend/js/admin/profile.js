/**
 * EventQR Organizer Account Profile Controller (Synced with MySQL Backend)
 */
(function (global) {
    'use strict';

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        renderOrganizerProfile(userData);
        renderRecentEvents(EventQRApi.getUserId(userData));

        document.getElementById('btnOpenEditOrgProfile')?.addEventListener('click', openEditProfile);
        document.getElementById('orgProfileForm')?.addEventListener('submit', (e) => {
            e.preventDefault();
            saveProfile();
        });
    });

    function renderOrganizerProfile(user) {
        if (!user) return;
        const name = user.name || 'Ban tổ chức';
        setText('orgProfileName', name);
        setText('orgProfileRole', user.role === 'admin' ? 'Quản Trị Viên Hệ Thống' : 'Ban Tổ Chức Sự Kiện');
        setText('orgProfileEmail', user.email || '-');
        setText('orgProfilePhone', user.phone || 'Chưa cập nhật');

        const avatar = document.getElementById('organizerAvatarImg');
        if (avatar) {
            avatar.src = `https://ui-avatars.com/api/?name=${encodeURIComponent(name)}&background=4f46e5&color=fff&size=200`;
        }
    }

    function openEditProfile() {
        const user = EventQRApi.getUser();
        if (!user) return;
        document.getElementById('editOrgName').value = user.name || '';
        document.getElementById('editOrgPhone').value = user.phone || '';
        document.getElementById('editOrgCurrentPassword').value = '';
        document.getElementById('editOrgNewPassword').value = '';
        document.getElementById('profileEditModal')?.classList.add('open');
    }

    function closeEditProfile() {
        document.getElementById('profileEditModal')?.classList.remove('open');
    }

    async function saveProfile() {
        const user = EventQRApi.getUser();
        const userId = EventQRApi.getUserId(user);
        if (!userId) return;

        const name = document.getElementById('editOrgName')?.value.trim() || '';
        const phone = document.getElementById('editOrgPhone')?.value.trim() || '';
        const currentPassword = document.getElementById('editOrgCurrentPassword')?.value || '';
        const newPassword = document.getElementById('editOrgNewPassword')?.value || '';

        if (!name) {
            EventQRApi.showToast('Tên hiển thị không được để trống', 'error');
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
            renderOrganizerProfile(updatedUser);
            if (typeof window.initAuth === 'function') {
                window.initAuth('organizer');
            }
            closeEditProfile();
            EventQRApi.showToast('Cập nhật hồ sơ thành công!', 'success');
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể cập nhật hồ sơ', 'error');
        }
    }

    async function renderRecentEvents(organizerId) {
        const grid = document.getElementById('organizerRecentGrid') || document.querySelector('.ap-grid');
        if (!grid || !organizerId) return;

        try {
            const events = await EventQRApi.get(`/events/my-events?organizerId=${organizerId}`);
            if (!Array.isArray(events) || events.length === 0) {
                grid.innerHTML = `
                    <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                        <i class="fas fa-calendar-plus"></i>
                        <p>Chưa có sự kiện nào được tạo.</p>
                    </div>
                `;
                return;
            }

            grid.innerHTML = events
                .slice(0, 6)
                .map((ev) => {
                    const img = EventQRApi.resolveImageUrl(ev.imageUrl);
                    const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);
                    return `
                        <article class="ap-card">
                            <div class="ap-card-cover">
                                <img loading="lazy" src="${EventQRApi.escapeHtml(img)}" alt="${EventQRApi.escapeHtml(ev.title)}">
                            </div>
                            <div class="ap-meta">
                                <h3>${EventQRApi.escapeHtml(ev.title || 'Chưa đặt tên')}</h3>
                                <p class="meta-line">
                                    <i class="fas fa-calendar-alt"></i> ${EventQRApi.formatDateTime(ev.startTime)}
                                </p>
                                <p class="meta-line">
                                    <i class="fas fa-map-marker-alt"></i> ${EventQRApi.escapeHtml(ev.location || 'Chưa cập nhật')}
                                </p>
                                <div class="ap-tags" style="margin-top: 10px;">
                                    <span class="eqr-badge ${meta.badgeClass}">${meta.label}</span>
                                </div>
                            </div>
                        </article>
                    `;
                })
                .join('');
        } catch (err) {
            grid.innerHTML = `<div class="eqr-empty-box" style="grid-column: 1 / -1;"><p>Không thể tải danh sách sự kiện.</p></div>`;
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
