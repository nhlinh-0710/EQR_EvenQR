/**
 * EventQR Shared UI Shell Enhancement
 * - Synchronizes mobile sidebar backdrop & collapsed desktop body class
 * - Provides Escape-to-close and backdrop-click-to-close for modals & popovers
 * - Keeps ARIA expanded states synchronized without conflicting with core/auth.js
 */
(function (global) {
    'use strict';

    if (global.__eqrUiShellLoaded) return;
    global.__eqrUiShellLoaded = true;

    function initUiShell() {
        const sidebar = document.querySelector('.sidebar');
        const mobileMenuBtn = document.getElementById('mobileMenuBtn');
        const sidebarToggle = document.getElementById('sidebarToggle');

        let backdrop = null;
        if (sidebar) {
            backdrop = document.createElement('div');
            backdrop.className = 'sidebar-backdrop';
            backdrop.setAttribute('aria-hidden', 'true');
            document.body.appendChild(backdrop);

            const syncSidebarState = () => {
                const isOpen = sidebar.classList.contains('active');
                const isCollapsed = sidebar.classList.contains('collapsed');

                backdrop.classList.toggle('active', isOpen);
                document.body.classList.toggle('sidebar-collapsed', isCollapsed);

                if (mobileMenuBtn) {
                    mobileMenuBtn.setAttribute('aria-expanded', String(isOpen));
                }
                if (sidebarToggle) {
                    sidebarToggle.setAttribute('aria-expanded', String(!isCollapsed));
                }
            };

            const observer = new MutationObserver(syncSidebarState);
            observer.observe(sidebar, { attributes: true, attributeFilter: ['class'] });
            syncSidebarState();

            backdrop.addEventListener('click', () => {
                sidebar.classList.remove('active');
            });

            sidebar.querySelectorAll('.menu-link').forEach((link) => {
                link.addEventListener('click', () => {
                    if (window.innerWidth <= 992) {
                        sidebar.classList.remove('active');
                    }
                });
            });
        }

        // Sync notification button aria-expanded
        const notifPanel = document.getElementById('notificationPanel');
        const notifBtn = document.getElementById('notificationBtn');
        if (notifPanel && notifBtn) {
            const syncNotifAria = () => {
                const open = notifPanel.classList.contains('active') || notifPanel.classList.contains('show');
                notifBtn.setAttribute('aria-expanded', String(open));
            };
            const notifObserver = new MutationObserver(syncNotifAria);
            notifObserver.observe(notifPanel, { attributes: true, attributeFilter: ['class'] });
            syncNotifAria();
        }

        // Click backdrop to close unified modals
        document.querySelectorAll('.eqr-modal-backdrop').forEach((modalEl) => {
            modalEl.addEventListener('click', (e) => {
                if (e.target === modalEl) {
                    modalEl.classList.remove('open');
                }
            });
        });

        const top20Modal = document.getElementById('top20Modal');
        if (top20Modal) {
            top20Modal.addEventListener('click', (e) => {
                if (e.target === top20Modal) {
                    top20Modal.classList.remove('show', 'active');
                }
            });
        }

        const registerOverlay = document.getElementById('registerModal');
        if (registerOverlay && registerOverlay.classList.contains('modal-overlay')) {
            registerOverlay.addEventListener('click', (e) => {
                if (e.target === registerOverlay) {
                    if (typeof global.closeRegisterModal === 'function') {
                        global.closeRegisterModal();
                    } else {
                        registerOverlay.classList.remove('active');
                        registerOverlay.style.display = 'none';
                    }
                }
            });
        }

        // Global Escape key handler for all drawers, popovers, and modals
        document.addEventListener('keydown', (e) => {
            if (e.key !== 'Escape') return;

            // 1. Unified modals
            document.querySelectorAll('.eqr-modal-backdrop.open').forEach((m) => {
                m.classList.remove('open');
            });

            // 2. Checkbox modals (admin/events.html)
            ['global-detail-modal', 'global-edit-modal'].forEach((id) => {
                const toggle = document.getElementById(id);
                if (toggle && toggle.checked) toggle.checked = false;
            });

            // 3. User event registration & top20 modals
            if (registerOverlay && registerOverlay.classList.contains('active')) {
                if (typeof global.closeRegisterModal === 'function') {
                    global.closeRegisterModal();
                } else {
                    registerOverlay.classList.remove('active');
                    registerOverlay.style.display = 'none';
                }
            }
            if (top20Modal && (top20Modal.classList.contains('show') || top20Modal.classList.contains('active'))) {
                top20Modal.classList.remove('show', 'active');
            }

            // 4. Ticket detail modal
            const ticketModal = document.getElementById('ticketDetailModal');
            if (ticketModal && (ticketModal.classList.contains('active') || ticketModal.classList.contains('show'))) {
                if (typeof global.closeTicketDetail === 'function') {
                    global.closeTicketDetail();
                } else {
                    ticketModal.classList.remove('active', 'show');
                    ticketModal.style.display = 'none';
                }
            }

            // 5. Notification panel
            if (notifPanel && (notifPanel.classList.contains('active') || notifPanel.classList.contains('show'))) {
                notifPanel.classList.remove('active', 'show');
            }

            // 6. Mobile sidebar drawer
            if (sidebar && sidebar.classList.contains('active')) {
                sidebar.classList.remove('active');
            }

            // 7. Chatbot window
            const chatbotWindow = document.getElementById('chatbotWindow');
            if (chatbotWindow && chatbotWindow.classList.contains('active')) {
                chatbotWindow.classList.remove('active');
            }
        });
    }

    document.addEventListener('DOMContentLoaded', initUiShell);
})(typeof window !== 'undefined' ? window : globalThis);
