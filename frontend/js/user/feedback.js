/**
 * EventQR User Event Feedback Controller
 */
(function () {
    'use strict';

    const feelMap = {
        0: 'Chọn mức đánh giá từ 1 đến 5 sao',
        1: '1 sao — Rất không hài lòng',
        2: '2 sao — Cần cải thiện nhiều',
        3: '3 sao — Tạm ổn',
        4: '4 sao — Hài lòng',
        5: '5 sao — Tuyệt vời!'
    };

    let selectedRating = 0;
    let selectedEventId = null;
    let completedEvents = [];

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth();
        if (!userData) return;

        const root = document.getElementById('feedback-section');
        if (!root) return;

        setupStars();
        document.getElementById('eventSelectFeedback')?.addEventListener('change', onSelectEvent);
        document.getElementById('submitBtn')?.addEventListener('click', submitUserFeedback);

        const userId = EventQRApi.getUserId(userData);
        if (userId) {
            loadCompletedEvents(userId);
            loadUserFeedbacks(userId);
        }
    });

    function setupStars() {
        const starsWrap = document.getElementById('stars');
        if (!starsWrap) return;

        starsWrap.addEventListener('mouseover', (e) => {
            const star = e.target.closest('.fa-star');
            if (!star) return;
            renderStars(Number(star.dataset.value || 0));
        });

        starsWrap.addEventListener('mouseout', () => {
            renderStars(selectedRating);
        });

        starsWrap.addEventListener('click', (e) => {
            const star = e.target.closest('.fa-star');
            if (!star) return;
            selectedRating = Number(star.dataset.value || 0);
            renderStars(selectedRating);
        });

        renderStars(0);
    }

    function renderStars(val) {
        const starsWrap = document.getElementById('stars');
        const rateText = document.getElementById('rate-text');
        if (!starsWrap) return;

        starsWrap.querySelectorAll('.fa-star').forEach((el) => {
            const v = Number(el.dataset.value || 0);
            const filled = v <= val;
            el.classList.toggle('fa-solid', filled);
            el.classList.toggle('fa-regular', !filled);
            el.classList.toggle('is-filled', filled);
        });

        if (rateText) {
            rateText.textContent = feelMap[val] || feelMap[0];
        }
    }

    async function loadCompletedEvents(userId) {
        const select = document.getElementById('eventSelectFeedback');
        const noEventsMsg = document.getElementById('noEventsMessage');
        if (!select) return;

        try {
            const list = await EventQRApi.get(`/feedback/completed-events/${userId}`);
            completedEvents = Array.isArray(list) ? list : [];

            if (!completedEvents.length) {
                select.parentElement.style.display = 'none';
                if (noEventsMsg) noEventsMsg.style.display = 'block';
                return;
            }

            select.parentElement.style.display = 'block';
            if (noEventsMsg) noEventsMsg.style.display = 'none';

            select.innerHTML =
                '<option value="">-- Chọn sự kiện --</option>' +
                completedEvents
                    .map((ev) => {
                        const tag = ev.hasFeedback ? ' (Đã đánh giá - có thể cập nhật trong 24h)' : '';
                        return `<option value="${ev.eventId}">${EventQRApi.escapeHtml(ev.title)}${tag}</option>`;
                    })
                    .join('');
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể tải danh sách sự kiện đã kết thúc', 'error');
        }
    }

    function onSelectEvent(e) {
        const val = e.target.value;
        const question = document.getElementById('eventQuestion');
        const stars = document.getElementById('stars');
        const rateText = document.getElementById('rate-text');
        const form = document.getElementById('feedbackForm');
        const titleEl = document.getElementById('selectedEventTitle');

        if (!val) {
            selectedEventId = null;
            if (question) question.style.display = 'none';
            if (stars) stars.style.display = 'none';
            if (rateText) rateText.style.display = 'none';
            if (form) form.style.display = 'none';
            return;
        }

        selectedEventId = Number(val);
        const ev = completedEvents.find((item) => Number(item.eventId) === selectedEventId);
        if (titleEl) titleEl.textContent = ev ? ev.title : '';
        if (question) question.style.display = 'block';
        if (stars) stars.style.display = 'flex';
        if (rateText) rateText.style.display = 'block';
        if (form) form.style.display = 'block';
    }

    async function submitUserFeedback() {
        const userId = EventQRApi.getUserId();
        if (!userId || !selectedEventId) {
            EventQRApi.showToast('Vui lòng chọn sự kiện cần đánh giá', 'warning');
            return;
        }
        if (selectedRating < 1 || selectedRating > 5) {
            EventQRApi.showToast('Vui lòng chọn mức sao từ 1 đến 5', 'warning');
            return;
        }

        const comment = document.getElementById('idea')?.value.trim() || '';

        try {
            await EventQRApi.post('/feedback', {
                eventId: selectedEventId,
                userId,
                rating: selectedRating,
                comment
            });

            EventQRApi.showToast('Cảm ơn bạn đã gửi đánh giá!', 'success');
            document.getElementById('idea').value = '';
            selectedRating = 0;
            renderStars(0);

            await Promise.all([loadCompletedEvents(userId), loadUserFeedbacks(userId)]);
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể gửi đánh giá', 'error');
        }
    }

    async function loadUserFeedbacks(userId) {
        const listEl = document.getElementById('userFeedbacksList');
        const emptyEl = document.getElementById('noFeedbacksMessage');
        if (!listEl) return;

        try {
            const list = await EventQRApi.get(`/feedback/user/${userId}`);
            const feedbacks = Array.isArray(list) ? list : [];

            if (!feedbacks.length) {
                listEl.innerHTML = '';
                if (emptyEl) emptyEl.style.display = 'block';
                return;
            }

            if (emptyEl) emptyEl.style.display = 'none';
            listEl.innerHTML = feedbacks
                .map((fb) => {
                    const stars = '★'.repeat(fb.rating || 0) + '☆'.repeat(5 - (fb.rating || 0));
                    const replyBlock = fb.organizerReply
                        ? `
                            <div style="margin-top: 10px; padding: 10px 12px; background: var(--eqr-primary-soft); border-left: 3px solid var(--eqr-primary); border-radius: 6px; font-size: 13px;">
                                <div style="font-weight: 600; color: var(--eqr-primary); margin-bottom: 3px;">
                                    <i class="fas fa-reply"></i> Phản hồi từ Ban tổ chức:
                                </div>
                                <div>${EventQRApi.escapeHtml(fb.organizerReply)}</div>
                            </div>
                        `
                        : '';

                    return `
                        <div style="padding: 14px; border: 1px solid var(--eqr-border); border-radius: 10px; margin-bottom: 12px; background: #fff;">
                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                <strong style="font-size: 14px;">${EventQRApi.escapeHtml(fb.eventTitle || 'Sự kiện')}</strong>
                                <span style="color: #f59e0b; font-size: 13.5px;">${stars}</span>
                            </div>
                            <p style="font-size: 13.5px; color: var(--eqr-text-secondary); margin: 4px 0;">
                                ${EventQRApi.escapeHtml(fb.comment || '(Không có nhận xét chi tiết)')}
                            </p>
                            <div style="font-size: 12px; color: var(--eqr-text-muted); margin-top: 6px;">
                                ${EventQRApi.formatDateTime(fb.createdAt)}
                            </div>
                            ${replyBlock}
                        </div>
                    `;
                })
                .join('');
        } catch (err) {
            listEl.innerHTML = `<div class="eqr-empty-box"><p>Không thể tải lịch sử đánh giá.</p></div>`;
        }
    }
})();
