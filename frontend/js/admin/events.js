/**
 * EventQR Organizer Events Management & Attendee List Controller
 */
(function (global) {
    'use strict';

    let allEventsData = [];
    let currentAttendeesList = [];
    let currentAttendeesEventTitle = '';

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        if (document.getElementById('events-grid-container')) {
            fetchEvents();
        }
    });

    async function fetchEvents() {
        const container = document.getElementById('events-grid-container');
        if (!container) return;

        const organizerId = EventQRApi.getUserId();
        if (!organizerId) return;

        container.innerHTML = `
            <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                <i class="fas fa-spinner fa-spin"></i>
                <p>Đang tải danh sách sự kiện...</p>
            </div>
        `;

        try {
            const events = await EventQRApi.get(`/events/my-events?organizerId=${organizerId}`);
            allEventsData = Array.isArray(events) ? events : [];

            if (allEventsData.length === 0) {
                container.innerHTML = `
                    <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                        <i class="fas fa-calendar-plus"></i>
                        <h3 style="margin-bottom: 8px; color: var(--eqr-text);">Chưa có sự kiện nào</h3>
                        <p style="margin-bottom: 16px;">Bắt đầu bằng cách tạo sự kiện đầu tiên của bạn.</p>
                        <a href="create_event.html" class="btn btn-primary" style="text-decoration: none;">
                            <i class="fas fa-plus"></i> Tạo Sự Kiện Mới
                        </a>
                    </div>
                `;
                return;
            }

            renderEvents(allEventsData);
        } catch (err) {
            container.innerHTML = `
                <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                    <i class="fas fa-exclamation-triangle"></i>
                    <p>${EventQRApi.escapeHtml(err.message || 'Không thể tải danh sách sự kiện.')}</p>
                </div>
            `;
        }
    }

    function renderEvents(events) {
        const container = document.getElementById('events-grid-container');
        if (!container) return;

        container.innerHTML = events
            .map((ev) => {
                const img = EventQRApi.resolveImageUrl(ev.imageUrl);
                const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);
                const startStr = EventQRApi.formatDateTime(ev.startTime);

                return `
                    <article class="event-card">
                        <div class="event-media" style="position: relative;">
                            <img src="${EventQRApi.escapeHtml(img)}"
                                 alt="${EventQRApi.escapeHtml(ev.title)}"
                                 onerror="this.src='${EventQRApi.DEFAULT_EVENT_IMAGE}'">
                            <span class="eqr-badge ${meta.badgeClass}" style="position: absolute; top: 12px; right: 12px;">
                                ${meta.label}
                            </span>
                        </div>
                        <div class="event-body" style="padding: 18px;">
                            <h3 class="event-title" style="font-size: 17px; font-weight: 700; margin-bottom: 10px;">
                                ${EventQRApi.escapeHtml(ev.title || 'Chưa đặt tên')}
                            </h3>
                            <p style="font-size: 13.5px; color: var(--eqr-text-secondary); margin-bottom: 6px;">
                                <i class="fas fa-calendar-alt" style="width: 18px; color: var(--eqr-primary);"></i>
                                ${startStr}
                            </p>
                            <p style="font-size: 13.5px; color: var(--eqr-text-secondary); margin-bottom: 6px;">
                                <i class="fas fa-map-marker-alt" style="width: 18px; color: var(--eqr-primary);"></i>
                                ${EventQRApi.escapeHtml(ev.location || 'Chưa cập nhật')}
                            </p>
                            <p style="font-size: 13.5px; color: var(--eqr-text-secondary); margin-bottom: 14px;">
                                <i class="fas fa-users" style="width: 18px; color: var(--eqr-primary);"></i>
                                Tối đa: ${ev.maxParticipants ? ev.maxParticipants + ' người' : 'Không giới hạn'}
                            </p>
                            <div style="display: flex; flex-wrap: wrap; gap: 8px; border-top: 1px solid var(--eqr-border); padding-top: 14px;">
                                <button type="button" class="btn btn-outline" style="padding: 7px 12px; font-size: 12.5px;"
                                        onclick="openDetailModal(${ev.eventId})">
                                    <i class="fas fa-eye"></i> Chi tiết
                                </button>
                                <button type="button" class="btn btn-outline" style="padding: 7px 12px; font-size: 12.5px;"
                                        onclick="openAttendeesModal(${ev.eventId})">
                                    <i class="fas fa-user-friends"></i> Người tham dự
                                </button>
                                <button type="button" class="btn btn-primary" style="padding: 7px 12px; font-size: 12.5px;"
                                        onclick="openEditModal(${ev.eventId})">
                                    <i class="fas fa-pen"></i> Sửa
                                </button>
                                <button type="button" class="btn btn-outline" style="padding: 7px 12px; font-size: 12.5px; color: var(--eqr-danger); border-color: #fecaca;"
                                        onclick="confirmDeleteEvent(${ev.eventId})">
                                    <i class="fas fa-trash-alt"></i> Xóa
                                </button>
                            </div>
                        </div>
                    </article>
                `;
            })
            .join('');
    }

    function findEvent(eventId) {
        return allEventsData.find((e) => Number(e.eventId) === Number(eventId));
    }

    function openDetailModal(eventId) {
        const ev = findEvent(eventId);
        if (!ev) return;

        const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);
        document.getElementById('modal-detail-title').textContent = ev.title || 'Chi tiết sự kiện';
        const imgEl = document.getElementById('modal-detail-img');
        if (imgEl) imgEl.src = EventQRApi.resolveImageUrl(ev.imageUrl);
        document.getElementById('modal-detail-status').textContent = meta.label;
        document.getElementById('modal-detail-start').textContent = EventQRApi.formatDateTime(ev.startTime);
        document.getElementById('modal-detail-end').textContent = EventQRApi.formatDateTime(ev.endTime);
        document.getElementById('modal-detail-location').textContent = ev.location || 'Chưa cập nhật';
        document.getElementById('modal-detail-participants').textContent = ev.maxParticipants
            ? `${ev.maxParticipants} người`
            : 'Không giới hạn';
        document.getElementById('modal-detail-desc').textContent = ev.description || 'Không có mô tả.';

        const toggle = document.getElementById('global-detail-modal');
        if (toggle) toggle.checked = true;
    }

    function toDateTimeLocalValue(iso) {
        if (!iso) return '';
        const d = new Date(iso);
        if (isNaN(d.getTime())) return '';
        const pad = (n) => String(n).padStart(2, '0');
        return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
    }

    function openEditModal(eventId) {
        const ev = findEvent(eventId);
        if (!ev) return;

        document.getElementById('edit-event-id').value = ev.eventId;
        document.getElementById('modal-edit-subtitle').textContent = `Mã sự kiện: #${ev.eventId}`;
        document.getElementById('edit-title').value = ev.title || '';
        document.getElementById('edit-location').value = ev.location || '';
        document.getElementById('edit-start').value = toDateTimeLocalValue(ev.startTime);
        document.getElementById('edit-end').value = toDateTimeLocalValue(ev.endTime);
        document.getElementById('edit-max-participants').value = ev.maxParticipants || '';
        document.getElementById('edit-image-url').value =
            ev.imageUrl && ev.imageUrl.startsWith('http') ? ev.imageUrl : '';
        const fileInput = document.getElementById('edit-image-file');
        if (fileInput) fileInput.value = '';
        document.getElementById('edit-status').value = (ev.status || 'UPCOMING').toUpperCase();
        document.getElementById('edit-desc').value = ev.description || '';

        const toggle = document.getElementById('global-edit-modal');
        if (toggle) toggle.checked = true;
    }

    async function saveEventChanges() {
        const eventId = document.getElementById('edit-event-id')?.value;
        if (!eventId) return;

        const title = document.getElementById('edit-title')?.value.trim();
        const location = document.getElementById('edit-location')?.value.trim();
        if (!title || !location) {
            EventQRApi.showToast('Vui lòng nhập tiêu đề và địa điểm sự kiện', 'error');
            return;
        }

        const formData = new FormData();
        formData.append('title', title);
        formData.append('location', location);

        const startVal = document.getElementById('edit-start')?.value;
        const endVal = document.getElementById('edit-end')?.value;
        if (startVal) formData.append('eventDate', startVal);
        if (endVal) formData.append('endTime', endVal);

        const maxP = document.getElementById('edit-max-participants')?.value;
        if (maxP) formData.append('maxParticipants', maxP);

        const imgUrl = document.getElementById('edit-image-url')?.value.trim();
        if (imgUrl) formData.append('imageUrl', imgUrl);

        const imgFile = document.getElementById('edit-image-file')?.files?.[0];
        if (imgFile) formData.append('eventImage', imgFile);

        const statusVal = document.getElementById('edit-status')?.value;
        if (statusVal) formData.append('status', statusVal);

        formData.append('description', document.getElementById('edit-desc')?.value || '');

        try {
            await EventQRApi.put(`/events/${eventId}`, formData);
            EventQRApi.showToast('Cập nhật sự kiện thành công!', 'success');
            const toggle = document.getElementById('global-edit-modal');
            if (toggle) toggle.checked = false;
            await fetchEvents();
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể cập nhật sự kiện', 'error');
        }
    }

    async function confirmDeleteEvent(eventId) {
        const ev = findEvent(eventId);
        const name = ev ? `"${ev.title}"` : `#${eventId}`;
        if (!window.confirm(`Bạn có chắc chắn muốn xóa sự kiện ${name} và toàn bộ vé/dữ liệu liên quan?`)) {
            return;
        }

        try {
            await EventQRApi.del(`/admin/events/${eventId}`);
            EventQRApi.showToast('Đã xóa sự kiện thành công', 'success');
            await fetchEvents();
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể xóa sự kiện', 'error');
        }
    }

    async function openAttendeesModal(eventId) {
        const modal = document.getElementById('attendeesModal');
        const body = document.getElementById('attendeesModalBody');
        const summary = document.getElementById('attendeesModalSummary');
        const titleEl = document.getElementById('attendeesModalTitle');
        if (!modal || !body) return;

        const ev = findEvent(eventId);
        currentAttendeesEventTitle = ev ? ev.title : `Event_${eventId}`;
        if (titleEl) titleEl.textContent = `Người tham dự: ${currentAttendeesEventTitle}`;
        if (summary) summary.textContent = 'Đang tải thống kê...';
        body.innerHTML = `
            <div class="eqr-empty-box">
                <i class="fas fa-spinner fa-spin"></i>
                <p>Đang tải danh sách người tham dự...</p>
            </div>
        `;
        modal.classList.add('open');

        try {
            const organizerId = EventQRApi.getUserId();
            const [attendees, stats] = await Promise.all([
                EventQRApi.get(`/events/${eventId}/attendees?organizerId=${organizerId}`),
                EventQRApi.get(`/events/${eventId}/attendees/statistics?organizerId=${organizerId}`).catch(() => null)
            ]);

            currentAttendeesList = Array.isArray(attendees) ? attendees : [];

            if (summary && stats) {
                summary.textContent =
                    `Đã đăng ký: ${stats.totalRegistered} · Đã check-in: ${stats.totalCheckedIn} · Chưa check-in: ${stats.totalPending} · Đã hủy: ${stats.totalCancelled}`;
            } else if (summary) {
                summary.textContent = `Tổng số bản ghi: ${currentAttendeesList.length}`;
            }

            if (currentAttendeesList.length === 0) {
                body.innerHTML = `
                    <div class="eqr-empty-box">
                        <i class="fas fa-user-slash"></i>
                        <p>Chưa có người dùng nào đăng ký sự kiện này.</p>
                    </div>
                `;
                return;
            }

            body.innerHTML = `
                <table class="eqr-table">
                    <thead>
                        <tr>
                            <th>Mã vé</th>
                            <th>Họ và tên</th>
                            <th>Email / SĐT</th>
                            <th>Loại vé</th>
                            <th>Trạng thái</th>
                            <th>Thời gian Check-in</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${currentAttendeesList
                            .map((a) => {
                                let badge = '<span class="eqr-badge eqr-badge-info">Đã đăng ký</span>';
                                if (a.status === 'CHECKED_IN') {
                                    badge = '<span class="eqr-badge eqr-badge-success">Đã check-in</span>';
                                } else if (a.status === 'CANCELLED') {
                                    badge = '<span class="eqr-badge eqr-badge-danger">Đã hủy</span>';
                                }
                                return `
                                    <tr>
                                        <td><strong>#${a.ticketId}</strong></td>
                                        <td>${EventQRApi.escapeHtml(a.name || '-')}</td>
                                        <td>
                                            <div>${EventQRApi.escapeHtml(a.email || '-')}</div>
                                            <div style="font-size: 12px; color: var(--eqr-text-secondary);">${EventQRApi.escapeHtml(a.phone || '')}</div>
                                        </td>
                                        <td>${EventQRApi.escapeHtml(a.ticketType || 'REGULAR')}</td>
                                        <td>${badge}</td>
                                        <td>${a.checkedInAt ? EventQRApi.formatDateTime(a.checkedInAt) : '—'}</td>
                                    </tr>
                                `;
                            })
                            .join('')}
                    </tbody>
                </table>
            `;
        } catch (err) {
            body.innerHTML = `
                <div class="eqr-empty-box">
                    <i class="fas fa-exclamation-triangle"></i>
                    <p>${EventQRApi.escapeHtml(err.message || 'Không thể tải danh sách người tham dự')}</p>
                </div>
            `;
        }
    }

    function closeAttendeesModal() {
        document.getElementById('attendeesModal')?.classList.remove('open');
    }

    function exportCurrentAttendeesCsv() {
        if (!currentAttendeesList.length) {
            EventQRApi.showToast('Không có dữ liệu người tham dự để xuất', 'warning');
            return;
        }
        const headers = ['Ticket ID', 'Ho Ten', 'Email', 'So Dien Thoai', 'Loai Ve', 'Trang Thai', 'Dang Ky Luc', 'Check-in Luc'];
        const rows = currentAttendeesList.map((a) => [
            a.ticketId,
            a.name || '',
            a.email || '',
            a.phone || '',
            a.ticketType || '',
            a.status || '',
            a.registeredAt || '',
            a.checkedInAt || ''
        ]);

        const csvContent =
            '\uFEFF' +
            [headers, ...rows]
                .map((row) => row.map((v) => `"${String(v ?? '').replace(/"/g, '""')}"`).join(','))
                .join('\n');

        const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        link.href = URL.createObjectURL(blob);
        const safeSlug = currentAttendeesEventTitle.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 40) || 'attendees';
        link.download = `attendees_${safeSlug}.csv`;
        link.click();
        URL.revokeObjectURL(link.href);
    }

    global.fetchEvents = fetchEvents;
    global.openDetailModal = openDetailModal;
    global.openEditModal = openEditModal;
    global.saveEventChanges = saveEventChanges;
    global.confirmDeleteEvent = confirmDeleteEvent;
    global.openAttendeesModal = openAttendeesModal;
    global.closeAttendeesModal = closeAttendeesModal;
    global.exportCurrentAttendeesCsv = exportCurrentAttendeesCsv;
})(typeof window !== 'undefined' ? window : globalThis);
