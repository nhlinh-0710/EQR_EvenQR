/**
 * EventQR Organizer Statistics & Chart.js Controller
 */
(function (global) {
    'use strict';

    let mainChartInstance = null;
    let rawStatisticsData = null;

    document.addEventListener('DOMContentLoaded', async () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        const organizerId = EventQRApi.getUserId(userData);
        if (organizerId) {
            await loadStatistics(organizerId);
        }
    });

    async function loadStatistics(organizerId) {
        const loadingEl = document.getElementById('loading-state');
        const emptyEl = document.getElementById('empty-state');
        const chartSection = document.getElementById('main-chart-section');
        const tableSection = document.getElementById('event-table-section');
        const kpiRow = document.getElementById('stats-kpi-row');

        try {
            const [stats, attendeeOverview] = await Promise.all([
                EventQRApi.get(`/statistics/organizer/${organizerId}`),
                EventQRApi.get(`/organizer/${organizerId}/attendees/statistics`).catch(() => null)
            ]);

            if (loadingEl) loadingEl.style.display = 'none';

            if (!stats || !stats.totalEvents) {
                if (emptyEl) emptyEl.style.display = 'block';
                return;
            }

            rawStatisticsData = stats;

            if (kpiRow) {
                kpiRow.style.display = 'grid';
                setText('kpiTotalEvents', String(stats.totalEvents || 0));
                setText('kpiTotalRegistrations', String(stats.totalRegistrations || 0));
                setText(
                    'kpiTotalCheckedIn',
                    String(attendeeOverview ? attendeeOverview.totalCheckedIn || 0 : 0)
                );
            }

            if (chartSection) chartSection.style.display = 'block';
            if (tableSection) tableSection.style.display = 'block';

            renderTimeSeriesChart(stats.timeSeriesStats || []);
            renderEventStatsTable(stats.eventStats || []);
        } catch (err) {
            if (loadingEl) loadingEl.style.display = 'none';
            EventQRApi.showToast(err.message || 'Không thể tải dữ liệu thống kê', 'error');
        }
    }

    function renderTimeSeriesChart(series) {
        const canvas = document.getElementById('mainChart');
        if (!canvas || typeof Chart === 'undefined') return;

        if (mainChartInstance) {
            mainChartInstance.destroy();
        }

        const labels = series.map((item) => item.period || item.date || '');
        const values = series.map((item) => item.registrations ?? item.count ?? 0);

        mainChartInstance = new Chart(canvas.getContext('2d'), {
            type: 'line',
            data: {
                labels,
                datasets: [
                    {
                        label: 'Số lượt đăng ký theo tháng',
                        data: values,
                        fill: true,
                        backgroundColor: 'rgba(79, 70, 229, 0.12)',
                        borderColor: '#4f46e5',
                        borderWidth: 2.5,
                        tension: 0.35,
                        pointBackgroundColor: '#ffffff',
                        pointBorderColor: '#4f46e5',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: true }
                },
                scales: {
                    y: {
                        beginAtZero: true,
                        ticks: { precision: 0 }
                    }
                }
            }
        });
    }

    function renderEventStatsTable(eventStats) {
        const tbody = document.getElementById('event-stats-tbody');
        if (!tbody) return;

        if (!eventStats.length) {
            tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;">Không có dữ liệu</td></tr>';
            return;
        }

        tbody.innerHTML = eventStats
            .map((ev) => {
                const meta = EventQRApi.statusMeta(ev.status);
                const regCount = ev.registrationCount ?? ev.registrations ?? 0;
                return `
                    <tr>
                        <td><strong>${EventQRApi.escapeHtml(ev.eventTitle || ev.title || '')}</strong></td>
                        <td>${EventQRApi.escapeHtml(ev.eventDate || 'Chưa xác định')}</td>
                        <td><span class="eqr-badge ${meta.badgeClass}">${meta.label}</span></td>
                        <td><strong>${regCount}</strong> vé</td>
                    </tr>
                `;
            })
            .join('');
    }

    function applyDateFilter() {
        if (!rawStatisticsData) return;
        const startStr = document.getElementById('startDate')?.value;
        const endStr = document.getElementById('endDate')?.value;

        let filteredSeries = rawStatisticsData.timeSeriesStats || [];
        if (startStr) {
            const startMonth = startStr.slice(0, 7);
            filteredSeries = filteredSeries.filter((s) => (s.period || s.date || '') >= startMonth);
        }
        if (endStr) {
            const endMonth = endStr.slice(0, 7);
            filteredSeries = filteredSeries.filter((s) => (s.period || s.date || '') <= endMonth);
        }
        renderTimeSeriesChart(filteredSeries);
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    global.applyDateFilter = applyDateFilter;
})(typeof window !== 'undefined' ? window : globalThis);
