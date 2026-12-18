/**
 * EventQR Authentication & App Shell Hydration
 */
function getCurrentUser() {
    if (window.EventQRApi) {
        return window.EventQRApi.getUser();
    }
    const raw = localStorage.getItem('currentUser');
    if (!raw) return null;
    try {
        return JSON.parse(raw);
    } catch (e) {
        localStorage.removeItem('currentUser');
        return null;
    }
}

function redirectToHome() {
    const currentPath = window.location.pathname;
    if (currentPath.includes('/pages/admin/') || currentPath.includes('/pages/user/')) {
        window.location.href = '../../index.html';
    } else if (currentPath.includes('/pages/')) {
        window.location.href = '../index.html';
    } else if (currentPath.includes('/frontend/')) {
        const parts = currentPath.split('/');
        const idx = parts.indexOf('frontend');
        window.location.href = parts.slice(0, idx + 1).join('/') + '/index.html';
    } else {
        window.location.href = 'index.html';
    }
}

function redirectToDashboard(role) {
    const normalized = (role || 'user').toLowerCase();
    const isOrganizer = normalized === 'organizer' || normalized === 'admin';
    const currentPath = window.location.pathname;

    if (isOrganizer) {
        if (currentPath.includes('/pages/user/')) {
            window.location.href = '../admin/index.html';
        } else if (currentPath.includes('/pages/admin/')) {
            window.location.href = 'index.html';
        } else {
            window.location.href = 'pages/admin/index.html';
        }
    } else {
        if (currentPath.includes('/pages/admin/')) {
            window.location.href = '../user/index.html';
        } else if (currentPath.includes('/pages/user/')) {
            window.location.href = 'index.html';
        } else {
            window.location.href = 'pages/user/index.html';
        }
    }
}

function checkAuth(requiredRole = null) {
    const userData = getCurrentUser();
    if (!userData) {
        redirectToHome();
        return null;
    }

    const userRole = (userData.role || 'user').toLowerCase();
    if (requiredRole) {
        const req = requiredRole.toLowerCase();
        const roleMatches =
            userRole === req ||
            (req === 'organizer' && userRole === 'admin');
        if (!roleMatches) {
            redirectToDashboard(userRole);
            return null;
        }
    }

    return userData;
}

function logout() {
    if (window.EventQRApi) {
        window.EventQRApi.clearSession();
    } else {
        localStorage.removeItem('currentUser');
        localStorage.removeItem('eventqr_token');
    }
    redirectToHome();
}

function handleLogout() {
    logout();
}

function hasRole(role) {
    const userData = getCurrentUser();
    return Boolean(userData && (userData.role || '').toLowerCase() === (role || '').toLowerCase());
}

function hydrateShellUserInfo(userData) {
    if (!userData) return;
    const displayName = userData.name || userData.fullName || userData.email || 'Người dùng';
    const userNameEl = document.getElementById('userName');
    if (userNameEl) {
        userNameEl.textContent = displayName;
    }
    const userAvatarEl = document.getElementById('userAvatar');
    if (userAvatarEl) {
        userAvatarEl.textContent = displayName.trim().charAt(0).toUpperCase() || 'U';
    }
}

function setupShellNavigation() {
    if (window.__eqrShellInitialized) return;
    window.__eqrShellInitialized = true;

    const sidebar = document.querySelector('.sidebar');
    const mobileMenuBtn = document.getElementById('mobileMenuBtn');
    const sidebarToggle = document.getElementById('sidebarToggle');

    if (mobileMenuBtn && sidebar) {
        mobileMenuBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            sidebar.classList.toggle('active');
        });
    }

    if (sidebarToggle && sidebar) {
        sidebarToggle.addEventListener('click', () => {
            sidebar.classList.toggle('collapsed');
        });
    }

    document.addEventListener('click', (e) => {
        if (window.innerWidth <= 992 && sidebar && sidebar.classList.contains('active')) {
            if (!sidebar.contains(e.target) && (!mobileMenuBtn || !mobileMenuBtn.contains(e.target))) {
                sidebar.classList.remove('active');
            }
        }
    });
}

function initAuth(requiredRole = null) {
    const userData = checkAuth(requiredRole);
    if (!userData) return false;
    hydrateShellUserInfo(userData);
    setupShellNavigation();
    return userData;
}

document.addEventListener('DOMContentLoaded', () => {
    const userData = getCurrentUser();
    if (userData) {
        hydrateShellUserInfo(userData);
    }
    setupShellNavigation();
});

if (typeof window !== 'undefined') {
    window.handleLogout = handleLogout;
    window.logout = logout;
    window.initAuth = initAuth;
    window.checkAuth = checkAuth;
    window.getCurrentUser = getCurrentUser;
    window.redirectToHome = redirectToHome;
    window.redirectToDashboard = redirectToDashboard;
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = {
        checkAuth,
        redirectToHome,
        redirectToDashboard,
        getCurrentUser,
        logout,
        handleLogout,
        hasRole,
        initAuth
    };
}
