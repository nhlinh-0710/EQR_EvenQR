/**
 * EventQR WebSocket Client (SockJS + STOMP v6/v7 compatible)
 */
(function (global) {
    'use strict';

    if (global.__eqrWebsocketLoaded) return;
    global.__eqrWebsocketLoaded = true;

    let stompClient = null;
    let isConnected = false;
    const activeTopics = new Set();

    function getWsEndpoint() {
        const origin = (global.EventQRApi && global.EventQRApi.API_ORIGIN) || 'http://localhost:8080';
        return `${origin}/ws`;
    }

    function connectWebSocket(userId, role, onNotification) {
        if (!userId || typeof SockJS === 'undefined') return;

        const StompLib = global.StompJs || global.Stomp;
        if (!StompLib) return;

        const topic =
            role === 'organizer' || role === 'admin'
                ? `/topic/organizer/${userId}`
                : `/topic/user/${userId}`;

        if (isConnected && stompClient) {
            subscribeTopic(topic, onNotification);
            return;
        }

        const ClientCtor = StompLib.Client || (StompLib.StompClient && StompLib.StompClient.Client);
        if (ClientCtor) {
            stompClient = new ClientCtor({
                webSocketFactory: () => new SockJS(getWsEndpoint()),
                reconnectDelay: 5000,
                heartbeatIncoming: 10000,
                heartbeatOutgoing: 10000,
                debug: () => {}
            });

            stompClient.onConnect = () => {
                isConnected = true;
                activeTopics.clear();
                subscribeTopic(topic, onNotification);
            };

            stompClient.onWebSocketClose = () => {
                isConnected = false;
            };

            stompClient.activate();
        } else if (typeof StompLib.over === 'undefined') {
            return;
        } else {
            const socket = new SockJS(getWsEndpoint());
            stompClient = StompLib.over(socket);
            stompClient.debug = () => {};
            stompClient.connect(
                {},
                () => {
                    isConnected = true;
                    activeTopics.clear();
                    subscribeTopic(topic, onNotification);
                },
                () => {
                    isConnected = false;
                }
            );
        }
    }

    function subscribeTopic(topic, callback) {
        if (!stompClient || !isConnected || activeTopics.has(topic)) return;
        activeTopics.add(topic);
        stompClient.subscribe(topic, (frame) => {
            try {
                const payload = JSON.parse(frame.body);
                handleIncomingNotification(payload);
                if (typeof callback === 'function') callback(payload);
            } catch (_) {
                // Ignore malformed payload
            }
        });
    }

    function handleIncomingNotification(payload) {
        if (typeof global.addNotificationToPanel === 'function') {
            global.addNotificationToPanel(payload);
        } else if (typeof global.updateNotificationBadge === 'function' && payload.userId) {
            global.updateNotificationBadge(payload.userId);
        }

        const msg = payload.message || payload.title || 'Bạn có thông báo mới';
        if (global.EventQRApi && typeof global.EventQRApi.showToast === 'function') {
            global.EventQRApi.showToast(msg, 'info');
        } else if (typeof global.showNotification === 'function') {
            global.showNotification(msg, 'info');
        }
    }

    function initWebSocket() {
        let user = null;
        if (global.EventQRApi) {
            user = global.EventQRApi.getUser();
        } else {
            try {
                user = JSON.parse(localStorage.getItem('currentUser'));
            } catch (_) {}
        }
        if (!user) return;
        const uid = user.user_id ?? user.userId ?? user.id;
        if (!uid) return;
        connectWebSocket(uid, (user.role || 'user').toLowerCase());
    }

    document.addEventListener('DOMContentLoaded', () => {
        setTimeout(initWebSocket, 150);
    });

    global.connectWebSocket = connectWebSocket;
    global.initWebSocket = initWebSocket;
})(typeof window !== 'undefined' ? window : globalThis);
