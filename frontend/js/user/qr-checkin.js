/**
 * Legacy path forwarder to js/admin/qr-checkin.js
 */
(function () {
    const script = document.createElement('script');
    const currentSrc = (document.currentScript && document.currentScript.src) || '';
    script.src = currentSrc
        ? currentSrc.replace(/\/js\/user\/qr-checkin\.js.*$/, '/js/admin/qr-checkin.js')
        : '../../js/admin/qr-checkin.js';
    document.head.appendChild(script);
})();
