/**
 * Admin Notifications Compatibility Shim
 * Delegates to unified js/core/notifications.js if already loaded, or loads it dynamically.
 */
(function () {
    if (window.__eqrNotificationsLoaded) return;
    const script = document.createElement('script');
    const currentSrc = (document.currentScript && document.currentScript.src) || '';
    script.src = currentSrc
        ? currentSrc.replace(/\/js\/admin\/notifications\.js.*$/, '/js/core/notifications.js')
        : '../../js/core/notifications.js';
    document.head.appendChild(script);
})();
