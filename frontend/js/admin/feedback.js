/**
 * EventQR Organizer Feedback Management Controller
 */
(function (global) {
    'use strict';

    let allFeedbacks = [];
    let currentSelectedFeedback = null;
    let currentOrganizerId = null;

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        currentOrganizerId = EventQRApi.getUserId(userData);
        if (!currentOrganizerId || !document.getElementById('af-feedback-groups')) return;

        document.getElementById('afEventFilter')?.addEventListener('change', applyFilters);
        document.getElementById('afRatingFilter')?.addEventListener('change', applyFilters);
        document.getElementById('afSearchInput')?.addEventListener('input', applyFilters);
        document.getElementById('exportAllBtn')?.addEventListener('click', () => exportFeedbacksCsv(allFeedbacks, 'all_feedbacks'));
        document.getElementById('exportSingleBtn')?.addEventListener('click', () => {
            if (!currentSelectedFeedback) return;
            const sameEvent = allFeedbacks.filter((f) => f.eventId === currentSelectedFeedback.eventId);
            exportFeedbacksCsv(sameEvent, `feedback_event_${currentSelectedFeedback.eventId}`);
        });

        loadFeedbacks();
    });

    async function loadFeedbacks() {
        const container = document.getElementById('af-feedback-groups');
        const emptyState = document.getElementById('af-empty-state');
        if (!container) return;

        container.innerHTML = `
            <div class="eqr-empty-box">
                <i class="fas fa-spinner fa-spin"></i>
                <p>Đang tải danh sách đánh giá...</p>
            </div>
        `;

        try {
            const data = await EventQRApi.get(`/feedback/organizer/${currentOrganizerId}`);
            allFeedbacks = Array.isArray(data) ? data : (data?.feedbacks || []);
            populateEventFilter(allFeedbacks);
            updateSummaryCards(allFeedbacks);

            if (!allFeedbacks.length) {
                container.style.display = 'none';
                if (emptyState) emptyState.style.display = 'block';
                return;
            }

            container.style.display = 'block';
            if (emptyState) emptyState.style.display = 'none';
            renderFeedbackGroups(allFeedbacks);
        } catch (err) {
            container.innerHTML = `
                <div class="eqr-empty-box">
                    <i class="fas fa-exclamation-triangle"></i>
                    <p>${EventQRApi.escapeHtml(err.message || 'Không thể tải danh sách đánh giá')}</p>
                </div>
            `;
        }
    }

    function populateEventFilter(feedbacks) {
        const select = document.getElementById('afEventFilter');
        if (!select) return;
        const currentVal = select.value;
        const eventMap = new Map();
        feedbacks.forEach((f) => {
            if (f.eventId && !eventMap.has(String(f.eventId))) {
                eventMap.set(String(f.eventId), f.eventTitle || `Sự kiện #${f.eventId}`);
            }
        });
        select.innerHTML =
            '<option value="">Tất cả sự kiện</option>' +
            Array.from(eventMap.entries())
                .map(([id, title]) => `<option value="${id}">${EventQRApi.escapeHtml(title)}</option>`)
                .join('');
        select.value = currentVal;
    }

    function updateSummaryCards(feedbacks) {
        const total = feedbacks.length;
        const sum = feedbacks.reduce((acc, f) => acc + (Number(f.rating) || 0), 0);
        const avg = total > 0 ? (sum / total).toFixed(1) : '0.0';
        const fiveStars = feedbacks.filter((f) => Number(f.rating) === 5).length;
        const fiveStarPct = total > 0 ? Math.round((fiveStars / total) * 100) : 0;
        const repliedCount = feedbacks.filter((f) => f.organizerReply && f.organizerReply.trim()).length;

        const now = new Date();
        const todayCount = feedbacks.filter((f) => {
            const d = new Date(f.createdAt);
            return (
                !isNaN(d.getTime()) &&
                d.getFullYear() === now.getFullYear() &&
                d.getMonth() === now.getMonth() &&
                d.getDate() === now.getDate()
            );
        }).length;

        setText('afAvgRating', avg);
        setText('afTotalCount', `Trên ${total} đánh giá`);
        setText('afTodayCount', String(todayCount));
        setText('afRepliedCount', `Đã phản hồi: ${repliedCount}/${total}`);
        setText('afFiveStarRate', `${fiveStarPct}%`);
        setText('afFiveStarCount', `${fiveStars} đánh giá 5 sao`);
    }

    function applyFilters() {
        const eventIdVal = document.getElementById('afEventFilter')?.value || '';
        const ratingVal = document.getElementById('afRatingFilter')?.value || '';
        const keyword = (document.getElementById('afSearchInput')?.value || '').trim().toLowerCase();

        const filtered = allFeedbacks.filter((f) => {
            if (eventIdVal && String(f.eventId) !== eventIdVal) return false;
            const r = Number(f.rating) || 0;
            if (ratingVal === '5' && r !== 5) return false;
            if (ratingVal === '4' && r !== 4) return false;
            if (ratingVal === '3' && r !== 3) return false;
            if (ratingVal === '1-2' && r > 2) return false;
            if (keyword) {
                const hay = `${f.userName || ''} ${f.comment || ''} ${f.eventTitle || ''}`.toLowerCase();
                if (!hay.includes(keyword)) return false;
            }
            return true;
        });

        const container = document.getElementById('af-feedback-groups');
        const emptyState = document.getElementById('af-empty-state');
        if (!filtered.length) {
            if (container) container.style.display = 'none';
            if (emptyState) emptyState.style.display = 'block';
            return;
        }
        if (container) container.style.display = 'block';
        if (emptyState) emptyState.style.display = 'none';
        renderFeedbackGroups(filtered);
    }

    function renderFeedbackGroups(feedbacks) {
        const container = document.getElementById('af-feedback-groups');
        if (!container) return;

        const grouped = new Map();
        feedbacks.forEach((f) => {
            const key = f.eventId || 0;
            if (!grouped.has(key)) {
                grouped.set(key, {
                    eventId: key,
                    eventTitle: f.eventTitle || `Sự kiện #${key}`,
                    items: []
                });
            }
            grouped.get(key).items.push(f);
        });

        container.innerHTML = Array.from(grouped.values())
            .map((group) => {
                const groupAvg = (
                    group.items.reduce((s, x) => s + (Number(x.rating) || 0), 0) / group.items.length
                ).toFixed(1);

                return `
                    <div class="af-event-group" style="margin-bottom: 18px; border: 1px solid var(--eqr-border); border-radius: 12px; overflow: hidden; background: #fff;">
                        <div style="padding: 13px 16px; background: var(--eqr-surface-subtle); display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid var(--eqr-border);">
                            <strong>${EventQRApi.escapeHtml(group.eventTitle)}</strong>
                            <span class="eqr-badge eqr-badge-info">★ ${groupAvg} (${group.items.length})</span>
                        </div>
                        <div>
                            ${group.items
                                .map((item) => {
                                    const stars = '★'.repeat(item.rating || 0) + '☆'.repeat(5 - (item.rating || 0));
                                    const hasReply = Boolean(item.organizerReply && item.organizerReply.trim());
                                    const isSelected =
                                        currentSelectedFeedback &&
                                        currentSelectedFeedback.feedbackId === item.feedbackId;
                                    return `
                                        <div class="af-row ${isSelected ? 'selected' : ''}"
                                             style="padding: 14px 16px; border-bottom: 1px solid var(--eqr-border); cursor: pointer; transition: background 0.15s;"
                                             onclick="selectFeedbackItem(${item.feedbackId})">
                                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                                                <span style="font-weight: 600;">${EventQRApi.escapeHtml(item.userName || 'Người tham dự')}</span>
                                                <span style="color: #f59e0b; font-size: 13.5px;">${stars}</span>
                                            </div>
                                            <p style="font-size: 13.5px; color: var(--eqr-text-secondary); margin: 4px 0 6px;">
                                                ${EventQRApi.escapeHtml(item.comment || '(Không có bình luận)')}
                                            </p>
                                            <div style="display: flex; justify-content: space-between; align-items: center; font-size: 12px; color: var(--eqr-text-muted);">
                                                <span>${EventQRApi.formatDateTime(item.createdAt)}</span>
                                                ${
                                                    hasReply
                                                        ? '<span class="eqr-badge eqr-badge-success">Đã phản hồi</span>'
                                                        : '<span class="eqr-badge eqr-badge-warning">Chưa phản hồi</span>'
                                                }
                                            </div>
                                        </div>
                                    `;
                                })
                                .join('')}
                        </div>
                    </div>
                `;
            })
            .join('');
    }

    function selectFeedbackItem(feedbackId) {
        const fb = allFeedbacks.find((f) => Number(f.feedbackId) === Number(feedbackId));
        if (!fb) return;
        currentSelectedFeedback = fb;

        document.getElementById('af-side-content').style.display = 'none';
        document.getElementById('af-side-details').style.display = 'block';

        setText('side-event-name', fb.eventTitle || `Sự kiện #${fb.eventId}`);
        setText('side-user-name', fb.userName || 'Người tham dự');
        setText('side-rating', `${fb.rating || 0}/5 ★`);
        setText('side-time', EventQRApi.formatDateTime(fb.createdAt));
        setText('side-content', fb.comment || '(Không có nội dung nhận xét)');

        const replyDisplay = document.getElementById('af-reply-display');
        const replyForm = document.getElementById('af-reply-form');
        const replyInput = document.getElementById('af-reply-input');
        const cancelBtn = document.getElementById('af-reply-cancel');

        if (fb.organizerReply && fb.organizerReply.trim()) {
            replyDisplay.style.display = 'block';
            replyForm.style.display = 'none';
            setText('af-reply-text', fb.organizerReply);
            setText(
                'af-reply-time',
                fb.organizerReplyAt ? `Phản hồi lúc: ${EventQRApi.formatDateTime(fb.organizerReplyAt)}` : ''
            );
        } else {
            replyDisplay.style.display = 'none';
            replyForm.style.display = 'block';
            if (replyInput) replyInput.value = '';
            if (cancelBtn) cancelBtn.style.display = 'none';
        }
    }

    function editReply() {
        if (!currentSelectedFeedback) return;
        document.getElementById('af-reply-display').style.display = 'none';
        document.getElementById('af-reply-form').style.display = 'block';
        document.getElementById('af-reply-input').value = currentSelectedFeedback.organizerReply || '';
        document.getElementById('af-reply-cancel').style.display = 'inline-flex';
    }

    function cancelReply() {
        if (currentSelectedFeedback) {
            selectFeedbackItem(currentSelectedFeedback.feedbackId);
        }
    }

    async function submitReply() {
        if (!currentSelectedFeedback) return;
        const replyText = document.getElementById('af-reply-input')?.value.trim() || '';
        if (!replyText) {
            EventQRApi.showToast('Vui lòng nhập nội dung phản hồi', 'warning');
            return;
        }

        try {
            const res = await EventQRApi.post(`/feedback/${currentSelectedFeedback.feedbackId}/reply`, {
                organizerId: currentOrganizerId,
                reply: replyText
            });
            const updated = res?.feedback || {};
            currentSelectedFeedback.organizerReply = updated.organizerReply || replyText;
            currentSelectedFeedback.organizerReplyAt = updated.organizerReplyAt || new Date().toISOString();

            EventQRApi.showToast('Đã gửi phản hồi thành công!', 'success');
            updateSummaryCards(allFeedbacks);
            applyFilters();
            selectFeedbackItem(currentSelectedFeedback.feedbackId);
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể gửi phản hồi', 'error');
        }
    }

    async function exportEventFeedbackPdf() {
        if (!currentSelectedFeedback || !currentSelectedFeedback.eventId) {
            EventQRApi.showToast('Vui lòng chọn một đánh giá thuộc sự kiện cần xuất PDF', 'warning');
            return;
        }
        try {
            const eventId = currentSelectedFeedback.eventId;
            const blob = await EventQRApi.request(`/feedback/admin/event/${eventId}/export-pdf`, {
                method: 'GET',
                responseType: 'blob'
            });
            const link = document.createElement('a');
            link.href = URL.createObjectURL(blob);
            link.download = `feedback_event_${eventId}.pdf`;
            link.click();
            URL.revokeObjectURL(link.href);
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể xuất file PDF', 'error');
        }
    }

    function exportFeedbacksCsv(list, filenamePrefix) {
        if (!list || !list.length) {
            EventQRApi.showToast('Không có dữ liệu đánh giá để xuất CSV', 'warning');
            return;
        }
        const headers = ['Feedback ID', 'Su Kien', 'Nguoi Dung', 'So Sao', 'Noi Dung', 'Phan Hoi BTC', 'Thoi Gian'];
        const rows = list.map((f) => [
            f.feedbackId || '',
            f.eventTitle || '',
            f.userName || '',
            f.rating || '',
            f.comment || '',
            f.organizerReply || '',
            f.createdAt || ''
        ]);
        const csv =
            '\uFEFF' +
            [headers, ...rows]
                .map((r) => r.map((v) => `"${String(v ?? '').replace(/"/g, '""')}"`).join(','))
                .join('\n');
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        link.href = URL.createObjectURL(blob);
        link.download = `${filenamePrefix}_${new Date().toISOString().slice(0, 10)}.csv`;
        link.click();
        URL.revokeObjectURL(link.href);
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    }

    global.loadFeedbacks = loadFeedbacks;
    global.selectFeedbackItem = selectFeedbackItem;
    global.editReply = editReply;
    global.cancelReply = cancelReply;
    global.submitReply = submitReply;
    global.exportEventFeedbackPdf = exportEventFeedbackPdf;
})(typeof window !== 'undefined' ? window : globalThis);
