/**
 * EventQR Organizer Dashboard Controller
 */
(function () {
    'use strict';

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        // Only load overview widgets when on the Organizer Dashboard page
        if (document.getElementById('recentEventsList')) {
            const organizerId = EventQRApi.getUserId(userData);
            loadDashboardStatistics(organizerId);
            loadRecentEvents(organizerId);
        }
    });

    async function loadDashboardStatistics(organizerId) {
        if (!organizerId) return;
        try {
            const stats = await EventQRApi.get(`/dashboard/statistics?organizerId=${organizerId}`);
            if (!stats) return;

            const activeEvents = Number(stats.activeEvents || 0);
            const ticketsIssued = Number(stats.totalTicketsSold || 0);
            const checkedIn = Number(stats.totalAttendees || 0);
            const rate = ticketsIssued > 0 ? Math.round((checkedIn / ticketsIssued) * 100) : 0;

            setText('statActiveEvents', activeEvents.toLocaleString('vi-VN'));
            setText('statTicketsIssued', ticketsIssued.toLocaleString('vi-VN'));
            setText('statCheckedIn', checkedIn.toLocaleString('vi-VN'));
            setText('statCheckinRate', `${rate}%`);

            // Backward compatibility for any stat-card h3 selectors in older markup/tests
            const legacyCards = document.querySelectorAll('.dashboard-stats .stat-card .stat-info h3');
            if (legacyCards.length >= 4 && !document.getElementById('statActiveEvents')) {
                legacyCards[0].textContent = activeEvents.toLocaleString('vi-VN');
                legacyCards[1].textContent = checkedIn.toLocaleString('vi-VN');
                legacyCards[2].textContent = ticketsIssued.toLocaleString('vi-VN');
                legacyCards[3].textContent = `${rate}%`;
            }
        } catch (err) {
            console.error('Failed to load dashboard statistics:', err);
        }
    }

    async function loadRecentEvents(organizerId) {
        const listEl = document.getElementById('recentEventsList') || document.querySelector('.recent-events .events-list');
        if (!listEl || !organizerId) return;

        try {
            const events = await EventQRApi.get(`/dashboard/recent-events?organizerId=${organizerId}&limit=5`);
            if (!Array.isArray(events) || events.length === 0) {
                listEl.innerHTML = `
                    <div class="eqr-empty-box">
                        <i class="fas fa-calendar-plus"></i>
                        <p style="margin-bottom: 12px;">Bạn chưa tạo sự kiện nào.</p>
                        <a href="create_event.html" class="btn btn-primary" style="text-decoration: none;">
                            <i class="fas fa-plus"></i> Tạo sự kiện đầu tiên
                        </a>
                    </div>
                `;
                return;
            }

            const monthNames = ['Th1', 'Th2', 'Th3', 'Th4', 'Th5', 'Th6', 'Th7', 'Th8', 'Th9', 'Th10', 'Th11', 'Th12'];
            listEl.innerHTML = events
                .map((ev) => {
                    const d = ev.startTime ? new Date(ev.startTime) : null;
                    const day = d && !isNaN(d.getTime()) ? String(d.getDate()).padStart(2, '0') : '--';
                    const month = d && !isNaN(d.getTime()) ? monthNames[d.getMonth()] : '--';
                    const meta = EventQRApi.statusMeta(ev.status, ev.startTime, ev.endTime);

                    return `
                        <div class="event-item">
                            <div class="event-date">
                                <span class="day">${day}</span>
                                <span class="month">${month}</span>
                            </div>
                            <div class="event-info">
                                <h4>${EventQRApi.escapeHtml(ev.title || 'Sự kiện chưa đặt tên')}</h4>
                                <p><i class="fas fa-map-marker-alt"></i> ${EventQRApi.escapeHtml(ev.location || 'Chưa cập nhật địa điểm')}</p>
                                <p><i class="fas fa-users"></i> Tối đa ${ev.maxParticipants ? ev.maxParticipants + ' người' : 'Không giới hạn'}</p>
                            </div>
                            <div class="event-status">
                                <span class="eqr-badge ${meta.badgeClass}">${meta.label}</span>
                            </div>
                        </div>
                    `;
                })
                .join('');
        } catch (err) {
            listEl.innerHTML = `
                <div class="eqr-empty-box">
                    <i class="fas fa-exclamation-circle"></i>
                    <p>Không thể tải danh sách sự kiện gần đây.</p>
                </div>
            `;
        }
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    window.loadDashboardStatistics = loadDashboardStatistics;
    window.loadRecentEvents = loadRecentEvents;
})();
