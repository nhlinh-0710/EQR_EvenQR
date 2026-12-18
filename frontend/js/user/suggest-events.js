/**
 * EventQR User Event Discovery & Registration Controller
 */
(function (global) {
    'use strict';

    let events = [];
    let currentPage = 1;
    let searchTerm = '';
    let tabFilter = 'all';
    let onlyRecent = false;
    let selectedTicketType = 'REGULAR';
    let selectedEventId = null;
    const PAGE_SIZE = 6;

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth();
        if (!userData) return;

        const eventGrid = document.getElementById('eventGrid');
        if (!eventGrid) return;

        document.querySelector('.search-input')?.addEventListener('input', (e) => {
            searchTerm = e.target.value.trim();
            currentPage = 1;
            renderEvents();
        });

        document.getElementById('filterRecent')?.addEventListener('change', (e) => {
            onlyRecent = e.target.checked;
            currentPage = 1;
            renderEvents();
        });

        const tabMap = ['all', 'upcoming', 'ongoing', 'ended'];
        document.querySelectorAll('.tabs .tab').forEach((tab, idx) => {
            tab.addEventListener('click', () => {
                document.querySelectorAll('.tabs .tab').forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                tabFilter = tab.dataset.tab || tabMap[idx] || 'all';
                currentPage = 1;
                renderEvents();
            });
        });

        document.getElementById('seeTop')?.addEventListener('click', () => {
            document.getElementById('top20Modal')?.classList.add('show');
        });
        document.getElementById('closeTop20')?.addEventListener('click', () => {
            document.getElementById('top20Modal')?.classList.remove('show');
        });

        loadEvents();
    });

    async function loadEvents() {
        const eventGrid = document.getElementById('eventGrid');
        if (!eventGrid) return;

        try {
            const data = await EventQRApi.get('/events');
            events = (Array.isArray(data) ? data : []).map((ev) => ({
                id: ev.eventId,
                title: ev.title || 'Sự kiện chưa đặt tên',
                description: ev.description || '',
                location: ev.location || 'Chưa cập nhật địa điểm',
                category: ev.category || 'Sự kiện',
                image: EventQRApi.resolveImageUrl(ev.imageUrl),
                startTime: ev.startTime,
                endTime: ev.endTime,
                maxParticipants: ev.maxParticipants,
                status: ev.status || 'UPCOMING'
            }));

            renderEvents();
            renderSideHotList();
        } catch (err) {
            eventGrid.innerHTML = `
                <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                    <i class="fas fa-exclamation-triangle"></i>
                    <p>${EventQRApi.escapeHtml(err.message || 'Không thể tải danh sách sự kiện.')}</p>
                </div>
            `;
        }
    }

    function getFilteredEvents() {
        return events.filter((ev) => {
            const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);
            if (meta.key === 'cancelled' || meta.key === 'draft') {
                return false;
            }
            if (tabFilter !== 'all' && meta.key !== tabFilter) {
                return false;
            }
            if (searchTerm) {
                const q = searchTerm.toLowerCase();
                const match =
                    ev.title.toLowerCase().includes(q) ||
                    ev.location.toLowerCase().includes(q) ||
                    ev.category.toLowerCase().includes(q);
                if (!match) return false;
            }
            if (onlyRecent) {
                if (!ev.startTime) return false;
                const diffDays = (new Date(ev.startTime) - new Date()) / (1000 * 60 * 60 * 24);
                if (diffDays < 0 || diffDays > 7) return false;
            }
            return true;
        });
    }

    function renderEvents() {
        const eventGrid = document.getElementById('eventGrid');
        if (!eventGrid) return;

        const filtered = getFilteredEvents();
        renderPagination(filtered.length);

        if (!filtered.length) {
            eventGrid.innerHTML = `
                <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                    <i class="fas fa-calendar-xmark"></i>
                    <p>Không tìm thấy sự kiện nào phù hợp với bộ lọc hiện tại.</p>
                </div>
            `;
            return;
        }

        const startIdx = (currentPage - 1) * PAGE_SIZE;
        const pageItems = filtered.slice(startIdx, startIdx + PAGE_SIZE);

        eventGrid.innerHTML = pageItems
            .map((ev) => {
                const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);
                const canRegister = meta.key === 'upcoming' || meta.key === 'ongoing';

                return `
                    <article class="card">
                        <div class="thumb" style="position: relative;">
                            <img src="${EventQRApi.escapeHtml(ev.image)}"
                                 alt="${EventQRApi.escapeHtml(ev.title)}"
                                 onerror="this.src='${EventQRApi.DEFAULT_EVENT_IMAGE}'">
                            <span class="eqr-badge ${meta.badgeClass}" style="position: absolute; top: 10px; right: 10px;">
                                ${meta.label}
                            </span>
                        </div>
                        <div class="card-body" style="padding: 16px;">
                            <span style="font-size: 12px; font-weight: 600; color: var(--eqr-primary); text-transform: uppercase;">
                                ${EventQRApi.escapeHtml(ev.category)}
                            </span>
                            <h4 style="margin: 6px 0 10px; font-size: 16.5px; line-height: 1.4;">
                                ${EventQRApi.escapeHtml(ev.title)}
                            </h4>
                            <p style="font-size: 13px; color: var(--eqr-text-secondary); margin-bottom: 6px;">
                                <i class="fas fa-clock" style="width: 16px;"></i>
                                ${EventQRApi.formatDateRange(ev.startTime, ev.endTime)}
                            </p>
                            <p style="font-size: 13px; color: var(--eqr-text-secondary); margin-bottom: 14px;">
                                <i class="fas fa-map-marker-alt" style="width: 16px;"></i>
                                ${EventQRApi.escapeHtml(ev.location)}
                            </p>
                            <button type="button"
                                    class="btn ${canRegister ? 'btn-primary' : 'btn-outline'} btn-full"
                                    ${canRegister ? `onclick="openEventRegisterModal(${ev.id})"` : 'disabled'}
                                    style="padding: 10px 14px;">
                                <i class="fas ${canRegister ? 'fa-ticket-alt' : 'fa-lock'}"></i>
                                ${canRegister ? 'Đăng Ký Tham Gia' : 'Đã Đóng Đăng Ký'}
                            </button>
                        </div>
                    </article>
                `;
            })
            .join('');
    }

    function renderPagination(totalItems) {
        const paginationEl = document.querySelector('.pagination');
        if (!paginationEl) return;
        paginationEl.innerHTML = '';
        const totalPages = Math.ceil(totalItems / PAGE_SIZE);
        if (totalPages <= 1) return;

        for (let i = 1; i <= totalPages; i++) {
            const btn = document.createElement('button');
            btn.className = `page-btn ${i === currentPage ? 'active' : ''}`;
            btn.textContent = String(i);
            btn.addEventListener('click', () => {
                currentPage = i;
                renderEvents();
            });
            paginationEl.appendChild(btn);
        }
    }

    function renderSideHotList() {
        const hotList = document.getElementById('hotList');
        const top20List = document.getElementById('top20List');
        const activeEvents = events.filter((ev) => {
            const key = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime).key;
            return key === 'upcoming' || key === 'ongoing';
        });

        const renderItems = (list, limit) =>
            list
                .slice(0, limit)
                .map(
                    (ev) => `
                    <li style="padding: 8px 0; border-bottom: 1px solid var(--eqr-border); cursor: pointer;"
                        onclick="openEventRegisterModal(${ev.id})">
                        <div style="font-weight: 600; font-size: 13.5px;">${EventQRApi.escapeHtml(ev.title)}</div>
                        <div style="font-size: 12px; color: var(--eqr-text-secondary);">
                            ${EventQRApi.formatDateTime(ev.startTime)} · ${EventQRApi.escapeHtml(ev.location)}
                        </div>
                    </li>`
                )
                .join('') || '<li style="color: var(--eqr-text-secondary); font-size: 13px;">Chưa có sự kiện sắp diễn ra</li>';

        if (hotList) hotList.innerHTML = renderItems(activeEvents, 5);
        if (top20List) top20List.innerHTML = renderItems(activeEvents, 20);
    }

    function openEventRegisterModal(eventId) {
        const ev = events.find((e) => Number(e.id) === Number(eventId));
        if (!ev) return;

        selectedEventId = ev.id;
        selectedTicketType = 'REGULAR';

        const modal = document.getElementById('registerModal');
        const form = document.getElementById('registerForm');
        const successMsg = document.getElementById('successMessage');
        const footer = document.getElementById('modalFooter');

        if (form) form.style.display = 'block';
        if (successMsg) successMsg.style.display = 'none';
        if (footer) footer.style.display = 'flex';

        document.getElementById('modalEventImage').src = ev.image;
        document.getElementById('modalEventTitle').textContent = ev.title;
        document.getElementById('modalEventLocation').textContent = ev.location;
        document.getElementById('modalEventDate').textContent = EventQRApi.formatDateRange(ev.startTime, ev.endTime);
        document.getElementById('modalEventCategory').textContent = ev.category;

        // Pre-fill authenticated user details
        const user = EventQRApi.getUser();
        if (user) {
            const fullNameEl = document.getElementById('fullName');
            const emailEl = document.getElementById('email');
            const phoneEl = document.getElementById('phone');
            if (fullNameEl && !fullNameEl.value) fullNameEl.value = user.name || '';
            if (emailEl && !emailEl.value) emailEl.value = user.email || '';
            if (phoneEl && !phoneEl.value) phoneEl.value = user.phone || '';
        }

        document.querySelectorAll('.ticket-option').forEach((opt) => {
            opt.classList.toggle('selected', opt.dataset.type === 'REGULAR');
        });

        modal?.classList.add('active');
        if (modal) modal.style.display = 'flex';
    }

    function closeRegisterModal() {
        const modal = document.getElementById('registerModal');
        modal?.classList.remove('active');
        if (modal) modal.style.display = 'none';
        document.getElementById('top20Modal')?.classList.remove('show');
    }

    function selectTicket(el, type) {
        selectedTicketType = (type || 'REGULAR').toUpperCase();
        document.querySelectorAll('.ticket-option').forEach((opt) => opt.classList.remove('selected'));
        el?.classList.add('selected');
    }

    async function submitRegisterForm() {
        const user = EventQRApi.getUser();
        const userId = EventQRApi.getUserId(user);
        if (!userId || !selectedEventId) {
            EventQRApi.showToast('Vui lòng đăng nhập để đăng ký sự kiện', 'error');
            return;
        }

        const name = document.getElementById('fullName')?.value.trim() || '';
        const email = document.getElementById('email')?.value.trim() || '';
        const phone = document.getElementById('phone')?.value.trim() || '';
        const occupation = document.getElementById('occupation')?.value || '';
        const note = document.getElementById('notes')?.value.trim() || '';

        if (!name || !email || !phone) {
            EventQRApi.showToast('Vui lòng điền đầy đủ Họ tên, Email và Số điện thoại', 'warning');
            return;
        }

        try {
            await EventQRApi.post('/events/register', {
                eventId: selectedEventId,
                userId,
                name,
                email,
                phone,
                occupation,
                ticketType: selectedTicketType,
                note
            });

            document.getElementById('registerForm').style.display = 'none';
            document.getElementById('modalFooter').style.display = 'none';
            document.getElementById('successMessage').style.display = 'block';
            EventQRApi.showToast('Đăng ký sự kiện thành công!', 'success');
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể đăng ký sự kiện', 'error');
        }
    }

    global.openEventRegisterModal = openEventRegisterModal;
    global.closeRegisterModal = closeRegisterModal;
    global.selectTicket = selectTicket;
    global.submitRegisterForm = submitRegisterForm;
})(typeof window !== 'undefined' ? window : globalThis);
