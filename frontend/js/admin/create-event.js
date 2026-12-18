/**
 * EventQR Create Event Controller
 */
(function () {
    'use strict';

    let selectedFile = null;

    document.addEventListener('DOMContentLoaded', () => {
        const userData = initAuth('organizer');
        if (!userData) return;

        const form = document.getElementById('createEventForm');
        const btnDraft = document.getElementById('btnSaveDraft');
        const fileUpload = document.querySelector('.file-upload');
        const fileInput = document.getElementById('eventImage');

        if (form) {
            form.addEventListener('submit', (e) => {
                e.preventDefault();
                submitEvent(false);
            });
        }

        if (btnDraft) {
            btnDraft.addEventListener('click', () => submitEvent(true));
        }

        if (fileUpload && fileInput) {
            fileUpload.addEventListener('click', () => fileInput.click());
            fileInput.addEventListener('change', (e) => {
                if (e.target.files && e.target.files[0]) {
                    previewSelectedFile(e.target.files[0]);
                }
            });
            fileUpload.addEventListener('dragover', (e) => {
                e.preventDefault();
                fileUpload.style.borderColor = 'var(--eqr-primary)';
            });
            fileUpload.addEventListener('dragleave', () => {
                fileUpload.style.borderColor = '';
            });
            fileUpload.addEventListener('drop', (e) => {
                e.preventDefault();
                fileUpload.style.borderColor = '';
                const dropped = e.dataTransfer?.files?.[0];
                if (dropped && dropped.type.startsWith('image/')) {
                    previewSelectedFile(dropped);
                }
            });
        }
    });

    function previewSelectedFile(file) {
        if (file.size > 10 * 1024 * 1024) {
            EventQRApi.showToast('Kích thước ảnh không được vượt quá 10MB', 'error');
            return;
        }
        selectedFile = file;
        const area = document.querySelector('.file-upload-area');
        if (!area) return;

        const reader = new FileReader();
        reader.onload = (e) => {
            area.innerHTML = `
                <img src="${e.target.result}" alt="Preview" style="max-height: 160px; border-radius: 10px; margin-bottom: 8px;">
                <p style="font-weight: 600; color: var(--eqr-text);">${EventQRApi.escapeHtml(file.name)}</p>
                <p style="font-size: 12px; color: var(--eqr-text-secondary);">Nhấp để thay đổi ảnh khác</p>
            `;
        };
        reader.readAsDataURL(file);
    }

    async function submitEvent(isDraft) {
        const organizerId = EventQRApi.getUserId();
        if (!organizerId) {
            EventQRApi.showToast('Vui lòng đăng nhập lại để tạo sự kiện', 'error');
            return;
        }

        const title = document.getElementById('eventTitle')?.value.trim() || '';
        const category = document.getElementById('eventCategory')?.value || '';
        const eventDate = document.getElementById('eventDate')?.value || '';
        const duration = document.getElementById('eventDuration')?.value || '2';
        const location = document.getElementById('eventLocation')?.value.trim() || '';
        const maxParticipants = document.getElementById('maxParticipants')?.value || '100';
        const description = document.getElementById('eventDescription')?.value.trim() || '';

        if (!title || !eventDate || !location) {
            EventQRApi.showToast('Vui lòng điền đầy đủ Tên sự kiện, Thời gian và Địa điểm', 'error');
            return;
        }

        const formData = new FormData();
        formData.append('title', title);
        formData.append('category', category);
        formData.append('eventDate', eventDate);
        formData.append('duration', duration);
        formData.append('location', location);
        formData.append('maxParticipants', maxParticipants);
        formData.append('description', description);
        formData.append('organizerId', String(organizerId));
        if (isDraft) {
            formData.append('status', 'DRAFT');
        }

        const fileToUpload = selectedFile || document.getElementById('eventImage')?.files?.[0];
        if (fileToUpload) {
            formData.append('eventImage', fileToUpload);
        }

        try {
            await EventQRApi.post('/events', formData);
            EventQRApi.showToast(
                isDraft ? 'Đã lưu sự kiện dưới dạng Bản nháp!' : 'Tạo và công bố sự kiện thành công!',
                'success'
            );
            setTimeout(() => {
                window.location.href = './events.html';
            }, 600);
        } catch (err) {
            EventQRApi.showToast(err.message || 'Không thể tạo sự kiện', 'error');
        }
    }
})();
