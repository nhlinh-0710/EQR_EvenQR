/**
 * EventQR Landing Page & Authentication Modal Controller
 */
const AUTH_API_BASE =
    (window.EventQRApi ? window.EventQRApi.API_BASE : 'http://localhost:8080/api') + '/auth';

function getModal(modalId) {
    return document.getElementById(modalId);
}

function hasOpenModal() {
    return Array.from(document.querySelectorAll('.modal')).some(
        (modal) => modal.style.display === 'block'
    );
}

function openModal(modalId) {
    const modal = getModal(modalId);
    if (!modal) return;
    modal.style.display = 'block';
    document.body.style.overflow = 'hidden';
}

function closeModal(modalId) {
    const modal = getModal(modalId);
    if (!modal) return;
    modal.style.display = 'none';
    if (!hasOpenModal()) {
        document.body.style.overflow = 'auto';
    }
}

function closeAllModals() {
    document.querySelectorAll('.modal').forEach((modal) => {
        modal.style.display = 'none';
    });
    document.body.style.overflow = 'auto';
}

function openLoginModal() {
    closeAllModals();
    openModal('loginModal');
}

function openRegisterModal() {
    closeAllModals();
    openModal('registerModal');
}

function openForgotPasswordModal() {
    closeAllModals();
    openModal('forgotPasswordModal');
}

function switchToRegister() {
    closeModal('loginModal');
    openModal('registerModal');
}

function switchToLogin() {
    closeModal('registerModal');
    closeModal('forgotPasswordModal');
    openModal('loginModal');
}

function scrollToFeatures() {
    const features = document.getElementById('features');
    if (features) {
        features.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
}

function isValidEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

function showNotification(message, type = 'info') {
    if (window.EventQRApi && typeof window.EventQRApi.showToast === 'function') {
        window.EventQRApi.showToast(message, type);
        return;
    }
    alert(message);
}

function redirectBasedOnRole(role) {
    const normalized = (role || 'user').toLowerCase();
    if (normalized === 'organizer' || normalized === 'admin') {
        window.location.href = 'pages/admin/index.html';
        return;
    }
    window.location.href = 'pages/user/index.html';
}

function checkAuthStatus() {
    const user = window.EventQRApi ? window.EventQRApi.getUser() : null;
    if (!user) return;

    const navButtons = document.getElementById('navAuthButtons');
    if (navButtons) {
        const dashHref =
            user.role === 'organizer' || user.role === 'admin'
                ? 'pages/admin/index.html'
                : 'pages/user/index.html';
        const safeName = window.EventQRApi ? window.EventQRApi.escapeHtml(user.name || 'Tài khoản') : 'Tài khoản';
        navButtons.innerHTML = `
            <a href="${dashHref}" class="btn btn-primary">
                <i class="fas fa-th-large"></i> Vào Dashboard (${safeName})
            </a>
        `;
    }
}

async function handleLogin() {
    const email = document.getElementById('loginEmail')?.value.trim() || '';
    const password = document.getElementById('loginPassword')?.value.trim() || '';

    if (!email || !password) {
        showNotification('Vui lòng điền đầy đủ email và mật khẩu', 'error');
        return;
    }

    if (!isValidEmail(email)) {
        showNotification('Định dạng email không hợp lệ', 'error');
        return;
    }

    try {
        const response = await fetch(`${AUTH_API_BASE}/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, password })
        });

        const data = await response.json().catch(() => null);
        if (!response.ok || !data || !data.success) {
            showNotification((data && data.message) || 'Sai email hoặc mật khẩu', 'error');
            return;
        }

        if (window.EventQRApi) {
            window.EventQRApi.setSession(data);
        } else {
            const role = (data.role || (data.account && data.account.role) || 'user').toLowerCase();
            localStorage.setItem('currentUser', JSON.stringify({ ...data.account, role }));
        }

        showNotification('Đăng nhập thành công!', 'success');
        closeModal('loginModal');
        const resolvedRole = data.role || (data.account && data.account.role) || 'user';
        setTimeout(() => redirectBasedOnRole(resolvedRole), 500);
    } catch (error) {
        showNotification('Không thể kết nối đến máy chủ. Vui lòng kiểm tra Backend.', 'error');
    }
}

async function handleRegister() {
    const name = document.getElementById('registerName')?.value.trim() || '';
    const email = document.getElementById('registerEmail')?.value.trim() || '';
    const phone = document.getElementById('registerPhone')?.value.trim() || '';
    const password = document.getElementById('registerPassword')?.value.trim() || '';
    const confirmPassword = document.getElementById('confirmPassword')?.value.trim() || '';
    const role = document.querySelector('input[name="role"]:checked')?.value;

    if (!name || !email || !password || !confirmPassword) {
        showNotification('Vui lòng điền đầy đủ thông tin bắt buộc', 'error');
        return;
    }

    if (!role) {
        showNotification('Vui lòng chọn vai trò tài khoản', 'error');
        return;
    }

    if (!isValidEmail(email)) {
        showNotification('Định dạng email không hợp lệ', 'error');
        return;
    }

    if (password.length < 6) {
        showNotification('Mật khẩu phải có ít nhất 6 ký tự', 'error');
        return;
    }

    if (password !== confirmPassword) {
        showNotification('Mật khẩu xác nhận không khớp', 'error');
        return;
    }

    try {
        const response = await fetch(`${AUTH_API_BASE}/register`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ name, email, phone: phone || null, password, role })
        });

        const data = await response.json().catch(() => null);
        if (!response.ok || !data || !data.success) {
            showNotification((data && data.message) || 'Đăng ký thất bại', 'error');
            return;
        }

        if (window.EventQRApi) {
            window.EventQRApi.setSession(data);
        } else {
            localStorage.setItem('currentUser', JSON.stringify({ ...data.account, role: data.role }));
        }

        showNotification('Đăng ký tài khoản thành công!', 'success');
        closeModal('registerModal');
        setTimeout(() => redirectBasedOnRole(data.role), 500);
    } catch (error) {
        showNotification('Không thể kết nối đến máy chủ. Vui lòng kiểm tra Backend.', 'error');
    }
}

async function handleForgotPassword() {
    const email = document.getElementById('forgotEmail')?.value.trim() || '';

    if (!email || !isValidEmail(email)) {
        showNotification('Vui lòng nhập địa chỉ email hợp lệ', 'error');
        return;
    }

    try {
        const response = await fetch(`${AUTH_API_BASE}/forgot`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email })
        });

        const data = await response.json().catch(() => null);
        if (!response.ok || !data || !data.success) {
            showNotification((data && data.message) || 'Không thể xử lý yêu cầu', 'error');
            return;
        }

        showNotification(data.message || 'Yêu cầu đã được ghi nhận.', 'success');
        closeModal('forgotPasswordModal');
    } catch (error) {
        showNotification('Không thể kết nối đến máy chủ', 'error');
    }
}

function initForms() {
    document.getElementById('loginForm')?.addEventListener('submit', (event) => {
        event.preventDefault();
        handleLogin();
    });

    document.getElementById('registerForm')?.addEventListener('submit', (event) => {
        event.preventDefault();
        handleRegister();
    });

    document.getElementById('forgotPasswordForm')?.addEventListener('submit', (event) => {
        event.preventDefault();
        handleForgotPassword();
    });
}

function initNavigation() {
    const hamburger = document.querySelector('.hamburger');
    const navMenu = document.querySelector('.nav-menu');

    if (hamburger && navMenu) {
        hamburger.addEventListener('click', () => {
            navMenu.classList.toggle('active');
            hamburger.classList.toggle('active');
        });
    }

    document.querySelectorAll('.nav-link').forEach((link) => {
        link.addEventListener('click', (event) => {
            const href = link.getAttribute('href') || '';
            if (!href.startsWith('#')) return;
            event.preventDefault();
            const target = document.getElementById(href.slice(1));
            if (target) {
                target.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
            navMenu?.classList.remove('active');
            hamburger?.classList.remove('active');
        });
    });
}

window.addEventListener('click', (event) => {
    if (event.target.classList.contains('modal')) {
        closeAllModals();
    }
});

document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
        closeAllModals();
    }
});

document.addEventListener('DOMContentLoaded', () => {
    initForms();
    initNavigation();
    checkAuthStatus();
});
