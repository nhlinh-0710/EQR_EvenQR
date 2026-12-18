/**
 * EventQR Organizer QR Check-in Controller
 */
(function (global) {
    'use strict';

    let qrScannerInterval = null;
    let checkinHistoryCache = [];

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        setupTabs();
        loadOrganizerEvents();
        loadCheckinHistory();

        const manualInput = document.getElementById('manualQRCode');
        if (manualInput) {
            manualInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    processManualQRCode();
                }
            });
        }
    });

    function setupTabs() {
        const tabs = document.querySelectorAll('.qr-tab');
        const contents = document.querySelectorAll('.qr-tab-content');
        tabs.forEach((tab) => {
            tab.addEventListener('click', () => {
                const name = tab.dataset.tab;
                tabs.forEach((t) => t.classList.remove('active'));
                contents.forEach((c) => c.classList.remove('active'));
                tab.classList.add('active');
                document.getElementById(`${name}-tab`)?.classList.add('active');
                if (name !== 'scan') stopQRScanner();
                if (name === 'history') loadCheckinHistory();
            });
        });
    }

    async function startQRScanner() {
        const video = document.getElementById('qrVideo');
        const startBtn = document.getElementById('startScanBtn');
        const stopBtn = document.getElementById('stopScanBtn');
        if (!video || !startBtn || !stopBtn) return;

        try {
            const stream = await navigator.mediaDevices.getUserMedia({
                video: { facingMode: 'environment' }
            });
            video.srcObject = stream;
            await video.play();
            video.style.display = 'block';
            startBtn.style.display = 'none';
            stopBtn.style.display = 'inline-flex';
            scanVideoLoop(video);
            EventQRApi.showToast('Camera quét mã QR đã sẵn sàng', 'info');
        } catch (err) {
            EventQRApi.showToast('Không thể truy cập camera trên thiết bị này', 'error');
        }
    }

    function stopQRScanner() {
        const video = document.getElementById('qrVideo');
        const startBtn = document.getElementById('startScanBtn');
        const stopBtn = document.getElementById('stopScanBtn');
        if (video && video.srcObject) {
            video.srcObject.getTracks().forEach((t) => t.stop());
            video.srcObject = null;
        }
        if (video) video.style.display = 'none';
        if (startBtn) startBtn.style.display = 'inline-flex';
        if (stopBtn) stopBtn.style.display = 'none';
        if (qrScannerInterval) {
            clearInterval(qrScannerInterval);
            qrScannerInterval = null;
        }
    }

    function scanVideoLoop(video) {
        const canvas = document.createElement('canvas');
        const ctx = canvas.getContext('2d', { willReadFrequently: true });

        qrScannerInterval = setInterval(() => {
            if (!video.srcObject || video.videoWidth === 0) return;
            canvas.width = video.videoWidth;
            canvas.height = video.videoHeight;
            ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
            const img = ctx.getImageData(0, 0, canvas.width, canvas.height);
            if (typeof jsQR === 'function') {
                const qr = jsQR(img.data, img.width, img.height);
                if (qr && qr.data) {
                    stopQRScanner();
                    onQRDetected(qr.data.trim());
                }
            }
        }, 250);
    }

    async function onQRDetected(qrData) {
        // Support both signed Base64 JSON payload and #ticketId-EeventId-UuserId(-SIG) manual code
        if (qrData.includes('-E') && qrData.includes('-U')) {
            await checkInWithCode(qrData);
            return;
        }
        try {
            const data = await EventQRApi.post('/checkin', { payload: qrData });
            displayCheckinSuccess(data);
        } catch (err) {
            displayCheckinError(err.message || 'Mã QR không hợp lệ hoặc đã được sử dụng');
        }
    }

    async function processManualQRCode() {
        const input = document.getElementById('manualQRCode');
        const code = input?.value.trim() || '';
        if (!code) {
            EventQRApi.showToast('Vui lòng nhập mã vé để check-in', 'warning');
            return;
        }
        await checkInWithCode(code);
    }

    async function checkInWithCode(code) {
        try {
            const data = await EventQRApi.post('/checkin-by-code', { code });
            const input = document.getElementById('manualQRCode');
            if (input) input.value = '';
            displayCheckinSuccess(data);
        } catch (err) {
            displayCheckinError(err.message || 'Không thể check-in với mã vé này');
        }
    }

    function displayCheckinSuccess(data) {
        EventQRApi.showToast('Check-in thành công!', 'success');

        const scanResult = document.getElementById('qrScanResult');
        if (scanResult) {
            scanResult.style.display = 'block';
            scanResult.innerHTML = `
                <div style="padding: 16px; border-radius: 12px; background: var(--eqr-success-soft); border: 1px solid #a7f3d0; text-align: center;">
                    <i class="fas fa-check-circle" style="color: var(--eqr-success); font-size: 28px; margin-bottom: 8px;"></i>
                    <p style="font-weight: 700; color: #065f46; margin-bottom: 4px;">Xác thực vé hợp lệ</p>
                    <p style="font-size: 13.5px; color: #047857;">Vé #${data.ticket?.ticketId || ''} · ${EventQRApi.escapeHtml(data.event?.title || '')}</p>
                </div>
            `;
        }

        const form = document.getElementById('checkinForm');
        if (form) {
            form.style.display = 'block';
            setVal('participantName', data.ticket?.name || data.user?.name || '');
            setVal('participantEmail', data.ticket?.email || data.user?.email || '');
            setVal('participantPhone', data.phone || data.ticket?.phone || data.user?.phone || '');
            setText('checkinEventName', data.event?.title || '');
            setText('checkinTime', new Date().toLocaleString('vi-VN'));
        }

        loadCheckinHistory();
    }

    function displayCheckinError(msg) {
        EventQRApi.showToast(msg, 'error');
        const scanResult = document.getElementById('qrScanResult');
        if (scanResult) {
            scanResult.style.display = 'block';
            scanResult.innerHTML = `
                <div style="padding: 16px; border-radius: 12px; background: var(--eqr-danger-soft); border: 1px solid #fecaca; text-align: center;">
                    <i class="fas fa-times-circle" style="color: var(--eqr-danger); font-size: 28px; margin-bottom: 8px;"></i>
                    <p style="font-weight: 700; color: #991b1b;">${EventQRApi.escapeHtml(msg)}</p>
                </div>
            `;
        }
    }

    function resetCheckinView() {
        const form = document.getElementById('checkinForm');
        const scanResult = document.getElementById('qrScanResult');
        if (form) form.style.display = 'none';
        if (scanResult) scanResult.style.display = 'none';
    }

    async function loadOrganizerEvents() {
        const select = document.getElementById('historyEventFilter');
        const organizerId = EventQRApi.getUserId();
        if (!select || !organizerId) return;

        try {
            const events = await EventQRApi.get(`/events/my-events?organizerId=${organizerId}`);
            if (!Array.isArray(events)) return;
            select.innerHTML =
                '<option value="">Tất cả sự kiện</option>' +
                events
                    .map((ev) => `<option value="${ev.eventId}">${EventQRApi.escapeHtml(ev.title)}</option>`)
                    .join('');
        } catch (_) {}
    }

    async function loadCheckinHistory() {
        const organizerId = EventQRApi.getUserId();
        if (!organizerId) return;

        const selectedEventId = document.getElementById('historyEventFilter')?.value || '';
        const query = selectedEventId
            ? `/checkin-history?organizerId=${organizerId}&eventId=${selectedEventId}`
            : `/checkin-history?organizerId=${organizerId}`;

        try {
            const list = await EventQRApi.get(query);
            checkinHistoryCache = Array.isArray(list) ? list : [];
            renderHistoryTable(applyDateFilterLocal(checkinHistoryCache));
            updateStatsFromHistory(checkinHistoryCache);
        } catch (err) {
            const tbody = document.getElementById('checkinTableBody');
            if (tbody) {
                tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding: 24px;">Không thể tải lịch sử check-in</td></tr>`;
            }
        }
    }

    function applyDateFilterLocal(items) {
        const selectedDate = document.getElementById('historyDateFilter')?.value;
        if (!selectedDate) return items;
        return items.filter((item) => {
            const raw = item.checkedAt || item.checkinTime;
            if (!raw) return false;
            const d = new Date(raw);
            if (isNaN(d.getTime())) return false;
            const yyyy = d.getFullYear();
            const mm = String(d.getMonth() + 1).padStart(2, '0');
            const dd = String(d.getDate()).padStart(2, '0');
            return `${yyyy}-${mm}-${dd}` === selectedDate;
        });
    }

    function renderHistoryTable(items) {
        const tbody = document.getElementById('checkinTableBody');
        if (!tbody) return;

        if (!items.length) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align: center; padding: 28px; color: var(--eqr-text-secondary);">
                        Chưa có dữ liệu check-in nào phù hợp.
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = items
            .map((item) => {
                const timeStr = EventQRApi.formatDateTime(item.checkedAt || item.checkinTime);
                return `
                    <tr>
                        <td><strong>#${item.ticketId || '-'}</strong></td>
                        <td>${EventQRApi.escapeHtml(item.userName || '-')}</td>
                        <td>${EventQRApi.escapeHtml(item.userEmail || '-')}</td>
                        <td>${EventQRApi.escapeHtml(item.eventTitle || '-')}</td>
                        <td>${timeStr}</td>
                        <td><span class="eqr-badge eqr-badge-success">Đã check-in</span></td>
                    </tr>
                `;
            })
            .join('');
    }

    function updateStatsFromHistory(items) {
        setText('totalCheckins', String(items.length));

        const now = new Date();
        const todayCount = items.filter((item) => {
            const d = new Date(item.checkedAt || item.checkinTime);
            return (
                !isNaN(d.getTime()) &&
                d.getFullYear() === now.getFullYear() &&
                d.getMonth() === now.getMonth() &&
                d.getDate() === now.getDate()
            );
        }).length;
        setText('todayCheckins', String(todayCount));

        const distinctEvents = new Set(items.map((i) => i.eventId).filter(Boolean));
        setText('activeEvents', String(distinctEvents.size));
    }

    function filterCheckinHistory() {
        loadCheckinHistory();
    }

    function resetFilters() {
        const evFilter = document.getElementById('historyEventFilter');
        const dateFilter = document.getElementById('historyDateFilter');
        if (evFilter) evFilter.value = '';
        if (dateFilter) dateFilter.value = '';
        loadCheckinHistory();
    }

    function setVal(id, val) {
        const el = document.getElementById(id);
        if (el) el.value = val;
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    global.startQRScanner = startQRScanner;
    global.stopQRScanner = stopQRScanner;
    global.processManualQRCode = processManualQRCode;
    global.resetCheckinView = resetCheckinView;
    global.confirmCheckin = resetCheckinView;
    global.cancelCheckin = resetCheckinView;
    global.filterCheckinHistory = filterCheckinHistory;
    global.resetFilters = resetFilters;
})(typeof window !== 'undefined' ? window : globalThis);
