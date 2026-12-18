/**
 * EventQR User My Tickets & Signed QR Code Controller
 */
(function (global) {
    'use strict';

    let allTickets = [];
    let currentFilter = 'all';
    let searchKeyword = '';
    let currentSort = 'date_desc';
    let activeModalTicket = null;

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth();
        if (!userData) return;

        if (!document.getElementById('tickets-grid')) return;

        document.querySelectorAll('.tickets-toolbar .tab').forEach((tab) => {
            tab.addEventListener('click', () => {
                document.querySelectorAll('.tickets-toolbar .tab').forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                currentFilter = tab.dataset.filter || 'all';
                renderTickets();
            });
        });

        document.getElementById('tk-search')?.addEventListener('input', (e) => {
            searchKeyword = e.target.value.trim().toLowerCase();
            renderTickets();
        });

        document.getElementById('tk-sort')?.addEventListener('change', (e) => {
            currentSort = e.target.value;
            renderTickets();
        });

        loadMyTickets();
    });

    async function loadMyTickets() {
        const grid = document.getElementById('tickets-grid');
        const userId = EventQRApi.getUserId();
        if (!grid || !userId) return;

        try {
            const list = await EventQRApi.get(`/user/${userId}/tickets`);
            allTickets = Array.isArray(list) ? list : [];
            updateHeroStats();
            renderTickets();
        } catch (err) {
            grid.innerHTML = `
                <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                    <i class="fas fa-exclamation-triangle"></i>
                    <h3>Không thể tải danh sách vé</h3>
                    <p>${EventQRApi.escapeHtml(err.message || 'Vui lòng thử lại sau.')}</p>
                </div>
            `;
        }
    }

    function resolveTicketCategory(ticket) {
        if (ticket.cancelled || (ticket.eventStatus || '').toUpperCase() === 'CANCELLED') {
            return 'cancelled';
        }
        return EventQRApi.statusMeta(ticket.eventStatus, ticket.startTime, ticket.endTime).key;
    }

    function updateHeroStats() {
        let upcoming = 0;
        let ongoing = 0;
        let ended = 0;
        let cancelled = 0;

        allTickets.forEach((t) => {
            const cat = resolveTicketCategory(t);
            if (cat === 'cancelled') cancelled++;
            else if (cat === 'upcoming') upcoming++;
            else if (cat === 'ongoing') ongoing++;
            else if (cat === 'ended') ended++;
        });

        setText('stat-upcoming', String(upcoming));
        setText('stat-ongoing', String(ongoing));
        setText('stat-ended', String(ended));
        setText('stat-canceled', String(cancelled));
    }

    function renderTickets() {
        const grid = document.getElementById('tickets-grid');
        if (!grid) return;

        let filtered = allTickets.filter((t) => {
            const cat = resolveTicketCategory(t);
            if (currentFilter !== 'all' && cat !== currentFilter) return false;
            if (searchKeyword) {
                const code = t.ticketCode || `#${t.ticketId}`;
                const hay = `${t.eventTitle || ''} ${t.location || ''} ${code}`.toLowerCase();
                if (!hay.includes(searchKeyword)) return false;
            }
            return true;
        });

        filtered.sort((a, b) => {
            if (currentSort === 'name_asc') return (a.eventTitle || '').localeCompare(b.eventTitle || '');
            if (currentSort === 'name_desc') return (b.eventTitle || '').localeCompare(a.eventTitle || '');
            const ta = new Date(a.registeredAt || a.startTime || 0).getTime();
            const tb = new Date(b.registeredAt || b.startTime || 0).getTime();
            return currentSort === 'date_asc' ? ta - tb : tb - ta;
        });

        if (!filtered.length) {
            grid.innerHTML = `
                <div class="eqr-empty-box" style="grid-column: 1 / -1;">
                    <i class="fas fa-ticket-alt"></i>
                    <h3 style="color: var(--eqr-text); margin-bottom: 6px;">Chưa có vé nào</h3>
                    <p style="margin-bottom: 14px;">Khám phá các sự kiện đang mở để nhận vé điện tử QR miễn phí.</p>
                    <a href="index.html" class="btn btn-primary" style="text-decoration: none;">
                        <i class="fas fa-compass"></i> Khám Phá Sự Kiện
                    </a>
                </div>
            `;
            return;
        }

        grid.innerHTML = filtered
            .map((t) => {
                const cat = resolveTicketCategory(t);
                const img = EventQRApi.resolveImageUrl(t.imageUrl);
                const codeDisplay = t.ticketCode || `#${t.ticketId}-E${t.eventId}`;

                let badgeHtml = '<span class="eqr-badge eqr-badge-info">Sắp diễn ra</span>';
                if (cat === 'cancelled') badgeHtml = '<span class="eqr-badge eqr-badge-danger">Đã hủy</span>';
                else if (t.checkedIn) badgeHtml = '<span class="eqr-badge eqr-badge-success"><i class="fas fa-check"></i> Đã Check-in</span>';
                else if (cat === 'ongoing') badgeHtml = '<span class="eqr-badge eqr-badge-success">Đang diễn ra</span>';
                else if (cat === 'ended') badgeHtml = '<span class="eqr-badge eqr-badge-muted">Đã kết thúc</span>';

                const canCancel = !t.cancelled && !t.checkedIn && (cat === 'upcoming' || cat === 'ongoing');

                return `
                    <article class="ticket-card">
                        <div class="ticket-media" style="position: relative;">
                            <img src="${EventQRApi.escapeHtml(img)}"
                                 alt="${EventQRApi.escapeHtml(t.eventTitle)}"
                                 onerror="this.src='${EventQRApi.DEFAULT_EVENT_IMAGE}'">
                            <div style="position: absolute; top: 12px; right: 12px;">${badgeHtml}</div>
                        </div>
                        <div class="ticket-body">
                            <h3 class="title">${EventQRApi.escapeHtml(t.eventTitle || 'Sự kiện')}</h3>
                            <p class="sub"><i class="fas fa-calendar"></i> ${EventQRApi.formatDateRange(t.startTime, t.endTime)}</p>
                            <p class="sub"><i class="fas fa-location-dot"></i> ${EventQRApi.escapeHtml(t.location || 'Chưa cập nhật')}</p>
                            <div class="meta" style="margin-top: 10px;">
                                <span class="code">${EventQRApi.escapeHtml(codeDisplay)}</span>
                                <span class="seat">${EventQRApi.escapeHtml(t.ticketType || 'REGULAR')}</span>
                            </div>
                        </div>
                        <div class="ticket-actions" style="display: flex; gap: 8px; padding: 12px 16px; border-top: 1px solid var(--eqr-border);">
                            <button type="button" class="btn btn-primary" style="flex: 1; justify-content: center; padding: 9px 12px;"
                                    onclick="openTicketModal(${t.ticketId})" ${cat === 'cancelled' ? 'disabled' : ''}>
                                <i class="fas fa-qrcode"></i> Vé & Mã QR
                            </button>
                            ${
                                canCancel
                                    ? `<button type="button" class="btn btn-outline" style="padding: 9px 12px; color: var(--eqr-danger); border-color: #fecaca;"
                                               onclick="cancelUserTicket(${t.ticketId})">
                                           <i class="fas fa-ban"></i> Hủy vé
                                       </button>`
                                    : ''
                            }
                        </div>
                    </article>
                `;
            })
            .join('');
    }

    function buildFallbackQrPayload(ticket) {
        const user = EventQRApi.getUser();
        const uid = EventQRApi.getUserId(user);
        const raw = JSON.stringify({
            ticket_id: ticket.ticketId,
            event_id: ticket.eventId,
            user_id: uid
        });
        return btoa(raw);
    }

    function openTicketModal(ticketId) {
        const ticket = allTickets.find((t) => Number(t.ticketId) === Number(ticketId));
        if (!ticket) return;
        activeModalTicket = ticket;

        const user = EventQRApi.getUser() || {};
        const codeDisplay = ticket.ticketCode || `#${ticket.ticketId}-E${ticket.eventId}-U${EventQRApi.getUserId(user)}`;

        setText('modal-event-name', ticket.eventTitle || 'Chi tiết vé');
        setText('modal-ticket-code', codeDisplay);
        setText('modal-order-id', `#${ticket.ticketId}`);
        setText('modal-seat', ticket.ticketType || 'REGULAR');
        setText('modal-checkin-state', ticket.checkedIn ? 'Đã Check-in' : 'Chưa Check-in');
        setText('modal-ticket-status', ticket.cancelled ? 'Đã hủy' : 'Hợp lệ');
        setText('modal-datetime', EventQRApi.formatDateRange(ticket.startTime, ticket.endTime));
        setText('modal-venue', ticket.location || 'Chưa cập nhật');
        setText('modal-attendee', ticket.attendeeName || user.name || '-');
        setText('modal-email', ticket.attendeeEmail || user.email || '-');
        setText('modal-phone', ticket.phone || user.phone || '—');

        const qrContainer = document.getElementById('modal-qrcode');
        if (qrContainer) {
            qrContainer.innerHTML = '';
            const qrPayload = ticket.qrToken || buildFallbackQrPayload(ticket);
            if (typeof QRCode !== 'undefined') {
                new QRCode(qrContainer, {
                    text: qrPayload,
                    width: 200,
                    height: 200,
                    correctLevel: QRCode.CorrectLevel.M
                });
            }
        }

        const modal = document.getElementById('ticketDetailModal');
        modal?.classList.add('active', 'show');
        if (modal) modal.style.display = 'flex';
    }

    function closeTicketDetail() {
        const modal = document.getElementById('ticketDetailModal');
        modal?.classList.remove('active', 'show');
        if (modal) modal.style.display = 'none';
    }

    async function cancelUserTicket(ticketId) {
        if (!window.confirm('Bạn có chắc chắn muốn hủy vé sự kiện này?')) return;
        const userId = EventQRApi.getUserId();
        if (!userId) return;

        try {
            await EventQRApi.del(`/user/${userId}/tickets/${ticketId}`);
            EventQRApi.showToast('Đã hủy vé thành công', 'success');
            await loadMyTickets();
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể hủy vé', 'error');
        }
    }

    function getQrDataUrl() {
        const canvas = document.querySelector('#modal-qrcode canvas');
        if (canvas) return canvas.toDataURL('image/png');
        const img = document.querySelector('#modal-qrcode img');
        return img ? img.src : null;
    }

    function downloadModalQR() {
        const dataUrl = getQrDataUrl();
        if (!dataUrl || !activeModalTicket) {
            EventQRApi.showToast('Không tìm thấy ảnh mã QR để tải', 'error');
            return;
        }
        const link = document.createElement('a');
        link.href = dataUrl;
        link.download = `EventQR_Ticket_${activeModalTicket.ticketId}.png`;
        link.click();
    }

    function printModalQR() {
        const dataUrl = getQrDataUrl();
        if (!dataUrl || !activeModalTicket) return;
        const win = window.open('', '_blank');
        if (!win) return;
        win.document.write(`
            <html>
                <head><title>In Vé EventQR #${activeModalTicket.ticketId}</title></head>
                <body style="font-family: sans-serif; text-align: center; padding: 40px;">
                    <h2>${EventQRApi.escapeHtml(activeModalTicket.eventTitle || 'EventQR Ticket')}</h2>
                    <img src="${dataUrl}" style="width: 240px; height: 240px; margin: 16px 0;" />
                    <p style="font-weight: bold; font-size: 16px;">${EventQRApi.escapeHtml(activeModalTicket.ticketCode || '#' + activeModalTicket.ticketId)}</p>
                    <p>${EventQRApi.escapeHtml(activeModalTicket.location || '')}</p>
                </body>
            </html>
        `);
        win.document.close();
        win.focus();
        win.print();
    }

    function downloadTicketPDF() {
        if (!activeModalTicket || !global.jspdf) {
            downloadModalQR();
            return;
        }
        const { jsPDF } = global.jspdf;
        const doc = new jsPDF();
        doc.setFontSize(18);
        doc.text('EVENTQR E-TICKET', 105, 22, { align: 'center' });
        doc.setFontSize(12);
        doc.text(`Ticket ID: #${activeModalTicket.ticketId}`, 20, 40);
        doc.text(`Code: ${activeModalTicket.ticketCode || ''}`, 20, 50);
        doc.text(`Type: ${activeModalTicket.ticketType || 'REGULAR'}`, 20, 60);
        doc.text(`Time: ${EventQRApi.formatDateRange(activeModalTicket.startTime, activeModalTicket.endTime)}`, 20, 70);

        const qrDataUrl = getQrDataUrl();
        if (qrDataUrl) {
            doc.addImage(qrDataUrl, 'PNG', 65, 85, 80, 80);
        }
        doc.save(`EventQR_Ticket_${activeModalTicket.ticketId}.pdf`);
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    global.openTicketModal = openTicketModal;
    global.viewTicketDetails = openTicketModal;
    global.showTicketQR = openTicketModal;
    global.closeTicketDetail = closeTicketDetail;
    global.cancelUserTicket = cancelUserTicket;
    global.downloadModalQR = downloadModalQR;
    global.printModalQR = printModalQR;
    global.downloadTicketPDF = downloadTicketPDF;
})(typeof window !== 'undefined' ? window : globalThis);
