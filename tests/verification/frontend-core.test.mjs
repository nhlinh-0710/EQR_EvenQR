import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const API_JS_PATH = path.join(REPO_ROOT, 'frontend', 'js', 'core', 'api.js');
const FRONTEND_JS_DIR = path.join(REPO_ROOT, 'frontend', 'js');

function escapeHtmlBasic(str) {
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

class MockFormData {
    constructor() {
        this._entries = [];
    }
    append(k, v) {
        this._entries.push([k, v]);
    }
}

function createBrowserSandbox({ fetchImpl, redirectToHome, apiOrigin } = {}) {
    const store = new Map();
    const localStorage = {
        getItem: (k) => (store.has(k) ? store.get(k) : null),
        setItem: (k, v) => { store.set(k, String(v)); },
        removeItem: (k) => { store.delete(k); },
        clear: () => { store.clear(); },
    };

    const document = {
        body: {
            children: [],
            appendChild(el) { this.children.push(el); return el; },
        },
        getElementById() { return null; },
        createElement(tag) {
            let _innerHTML = '';
            return {
                tagName: tag.toUpperCase(),
                className: '',
                id: '',
                set textContent(val) { _innerHTML = escapeHtmlBasic(val); },
                get innerHTML() { return _innerHTML; },
                set innerHTML(val) { _innerHTML = String(val); },
                querySelector() { return { addEventListener() {} }; },
                classList: { add() {}, remove() {} },
                remove() {},
                appendChild() {},
            };
        },
    };

    const sandbox = {
        localStorage,
        document,
        FormData: MockFormData,
        fetch: fetchImpl || (async () => { throw new Error('Unexpected fetch call'); }),
        setTimeout: () => 0,
        clearTimeout: () => {},
        console,
        Date,
        JSON,
        Error,
        String,
        Number,
        Boolean,
        Object,
        Array,
        Math,
        Promise,
    };
    if (apiOrigin) sandbox.EVENTQR_API_ORIGIN = apiOrigin;
    if (redirectToHome) sandbox.redirectToHome = redirectToHome;
    sandbox.window = sandbox;
    sandbox.globalThis = sandbox;

    const code = fs.readFileSync(API_JS_PATH, 'utf8');
    vm.runInNewContext(code, sandbox, { filename: API_JS_PATH });
    return { api: sandbox.EventQRApi, localStorage, sandbox, store };
}

function walkFiles(dir, ext) {
    const results = [];
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
            results.push(...walkFiles(full, ext));
        } else if (entry.name.endsWith(ext)) {
            results.push(full);
        }
    }
    return results;
}

describe('Frontend Core: EventQRApi (frontend/js/core/api.js)', () => {
    let env;

    beforeEach(() => {
        env = createBrowserSandbox();
    });

    describe('Session management', () => {
        it('stores and retrieves normalized user, userId, and token via setSession', () => {
            const saved = env.api.setSession({
                token: 'jwt-abc-123',
                role: 'ORGANIZER',
                account: { id: 42, name: 'Org User', email: 'org@eventqr.vn' },
            });

            assert.equal(saved.user_id, 42);
            assert.equal(saved.role, 'organizer');
            assert.equal(env.api.getToken(), 'jwt-abc-123');
            assert.equal(env.api.getUserId(), 42);
            assert.equal(env.api.getUser().email, 'org@eventqr.vn');
        });

        it('falls back to token inside currentUser when eventqr_token key is absent', () => {
            env.localStorage.setItem('currentUser', JSON.stringify({ id: 7, token: 'nested-jwt' }));
            assert.equal(env.api.getToken(), 'nested-jwt');
            assert.equal(env.api.getUser().user_id, 7);
            assert.equal(env.api.getUserId(), 7);
        });

        it('cleans up corrupted JSON in localStorage and returns null', () => {
            env.localStorage.setItem('currentUser', '{not-valid-json');
            assert.equal(env.api.getUser(), null);
            assert.equal(env.localStorage.getItem('currentUser'), null);
        });

        it('clears both user and token on clearSession', () => {
            env.api.setSession({ token: 'tok', account: { id: 9, role: 'user' } });
            env.api.clearSession();
            assert.equal(env.api.getUser(), null);
            assert.equal(env.api.getToken(), null);
            assert.equal(env.api.getUserId(), null);
        });
    });

    describe('resolveImageUrl', () => {
        it('resolves relative filenames to API_ORIGIN/images/<file>', () => {
            assert.equal(env.api.resolveImageUrl('banner.png'), 'http://localhost:8080/images/banner.png');
        });

        it('resolves leading-slash paths against API_ORIGIN', () => {
            assert.equal(env.api.resolveImageUrl('/api/images/view?path=x.png'), 'http://localhost:8080/api/images/view?path=x.png');
        });

        it('preserves absolute http, https, and data URLs', () => {
            assert.equal(env.api.resolveImageUrl('http://cdn.example.com/a.jpg'), 'http://cdn.example.com/a.jpg');
            assert.equal(env.api.resolveImageUrl('https://cdn.example.com/b.jpg'), 'https://cdn.example.com/b.jpg');
            assert.equal(env.api.resolveImageUrl('data:image/png;base64,AAAA'), 'data:image/png;base64,AAAA');
        });

        it('returns fallback for null, undefined, or blank strings', () => {
            assert.equal(env.api.resolveImageUrl(''), env.api.DEFAULT_EVENT_IMAGE);
            assert.equal(env.api.resolveImageUrl('   '), env.api.DEFAULT_EVENT_IMAGE);
            assert.equal(env.api.resolveImageUrl(null, '/fallback.png'), '/fallback.png');
            assert.equal(env.api.resolveImageUrl(undefined, '/fallback.png'), '/fallback.png');
        });
    });

    describe('escapeHtml', () => {
        it('neutralizes XSS vectors and HTML special characters', () => {
            const escaped = env.api.escapeHtml('<script>alert("xss" & \'1\')</script>');
            assert.ok(!escaped.includes('<script>'));
            assert.ok(escaped.includes('&lt;script&gt;'));
            assert.ok(escaped.includes('&amp;'));
            assert.ok(escaped.includes('&quot;'));
        });

        it('returns empty string for null and undefined', () => {
            assert.equal(env.api.escapeHtml(null), '');
            assert.equal(env.api.escapeHtml(undefined), '');
        });
    });

    describe('statusMeta', () => {
        it('returns explicit CANCELLED and DRAFT even when dates are present', () => {
            const now = Date.now();
            const past = new Date(now - 3600_000).toISOString();
            const future = new Date(now + 3600_000).toISOString();

            assert.equal(env.api.statusMeta('CANCELLED', past, future).code, 'CANCELLED');
            assert.equal(env.api.statusMeta('DRAFT', past, future).code, 'DRAFT');
        });

        it('computes UPCOMING, ONGOING, and COMPLETED from start/end date ranges', () => {
            const now = Date.now();
            const pastStart = new Date(now - 7200_000).toISOString();
            const pastEnd = new Date(now - 3600_000).toISOString();
            const futureStart = new Date(now + 3600_000).toISOString();
            const futureEnd = new Date(now + 7200_000).toISOString();

            assert.equal(env.api.statusMeta('PUBLISHED', pastStart, pastEnd).code, 'COMPLETED');
            assert.equal(env.api.statusMeta('PUBLISHED', futureStart, futureEnd).code, 'UPCOMING');
            assert.equal(env.api.statusMeta('PUBLISHED', pastStart, futureEnd).code, 'ONGOING');
        });

        it('maps raw statuses when no date range is provided', () => {
            assert.equal(env.api.statusMeta('UPCOMING').code, 'UPCOMING');
            assert.equal(env.api.statusMeta('ONGOING').code, 'ONGOING');
            assert.equal(env.api.statusMeta('COMPLETED').code, 'COMPLETED');
            assert.equal(env.api.statusMeta('ENDED').code, 'COMPLETED');
            assert.equal(env.api.statusMeta('').code, 'DRAFT');
        });
    });

    describe('request()', () => {
        it('attaches Authorization Bearer and X-Organizer-Id for organizer/admin, but NOT X-Organizer-Id for user', async () => {
            const calls = [];
            const mockFetch = async (url, opts) => {
                calls.push({ url, opts });
                return {
                    ok: true,
                    status: 200,
                    headers: { get: () => 'application/json' },
                    json: async () => ({ ok: true }),
                };
            };

            const box = createBrowserSandbox({ fetchImpl: mockFetch });
            box.api.setSession({ token: 'org-jwt', account: { id: 10, role: 'organizer' } });
            await box.api.get('/events');

            assert.equal(calls[0].url, 'http://localhost:8080/api/events');
            assert.equal(calls[0].opts.headers['Authorization'], 'Bearer org-jwt');
            assert.equal(calls[0].opts.headers['X-Organizer-Id'], '10');
            assert.equal(calls[0].opts.headers['Content-Type'], 'application/json');

            box.api.setSession({ token: 'admin-jwt', account: { id: 1, role: 'admin' } });
            await box.api.get('/events');
            assert.equal(calls[1].opts.headers['X-Organizer-Id'], '1');

            box.api.setSession({ token: 'user-jwt', account: { id: 25, role: 'user' } });
            await box.api.get('/events');
            assert.equal(calls[2].opts.headers['Authorization'], 'Bearer user-jwt');
            assert.equal(calls[2].opts.headers['X-Organizer-Id'], undefined);
        });

        it('clears session and invokes redirectToHome on 401 for non-login endpoints', async () => {
            let redirected = false;
            const box = createBrowserSandbox({
                redirectToHome: () => { redirected = true; },
                fetchImpl: async () => ({
                    ok: false,
                    status: 401,
                    headers: { get: () => 'application/json' },
                    json: async () => ({ message: 'Unauthorized' }),
                }),
            });

            box.api.setSession({ token: 'expired', account: { id: 5, role: 'user' } });
            await assert.rejects(() => box.api.get('/auth/me'), /hết hạn/i);
            assert.equal(box.api.getToken(), null);
            assert.equal(box.api.getUser(), null);
            assert.equal(redirected, true);
        });

        it('does NOT clear session or redirect on 401 from /auth/login', async () => {
            let redirected = false;
            const box = createBrowserSandbox({
                redirectToHome: () => { redirected = true; },
                fetchImpl: async () => ({
                    ok: false,
                    status: 401,
                    headers: { get: () => 'application/json' },
                    json: async () => ({ message: 'Sai mật khẩu' }),
                }),
            });

            await assert.rejects(
                () => box.api.post('/auth/login', { email: 'a@b.com', password: 'wrong' }),
                (err) => err.message === 'Sai mật khẩu' && err.status === 401
            );
            assert.equal(redirected, false);
        });

        it('extracts error messages from JSON and plain text responses on non-OK status', async () => {
            const boxJson = createBrowserSandbox({
                fetchImpl: async () => ({
                    ok: false,
                    status: 400,
                    headers: { get: () => 'application/json' },
                    json: async () => ({ message: 'Sự kiện đã đủ số lượng' }),
                }),
            });
            await assert.rejects(
                () => boxJson.api.post('/tickets/register', { eventId: 1 }),
                (err) => err.message === 'Sự kiện đã đủ số lượng' && err.status === 400
            );

            const boxText = createBrowserSandbox({
                fetchImpl: async () => ({
                    ok: false,
                    status: 500,
                    headers: { get: () => 'text/plain' },
                    text: async () => 'Internal error details',
                }),
            });
            await assert.rejects(
                () => boxText.api.get('/events'),
                (err) => err.message === 'Internal error details' && err.status === 500
            );
        });

        it('omits Content-Type and avoids JSON.stringify when body is FormData', async () => {
            let capturedOpts = null;
            const box = createBrowserSandbox({
                fetchImpl: async (_url, opts) => {
                    capturedOpts = opts;
                    return {
                        ok: true,
                        status: 200,
                        headers: { get: () => 'application/json' },
                        json: async () => ({ success: true }),
                    };
                },
            });

            const fd = new box.sandbox.FormData();
            fd.append('title', 'Tech Summit');
            await box.api.post('/events', fd);

            assert.equal(capturedOpts.headers['Content-Type'], undefined);
            assert.equal(capturedOpts.body, fd);
        });
    });
});

describe('Frontend JS Syntax Check (all frontend/js/**/*.js)', () => {
    const jsFiles = walkFiles(FRONTEND_JS_DIR, '.js');

    it('finds frontend JS files to validate', () => {
        assert.ok(jsFiles.length >= 15, `Expected at least 15 JS files, found ${jsFiles.length}`);
    });

    for (const filePath of jsFiles) {
        const rel = path.relative(REPO_ROOT, filePath);
        it(`parses cleanly without syntax errors: ${rel}`, () => {
            const source = fs.readFileSync(filePath, 'utf8');
            assert.doesNotThrow(() => {
                new vm.Script(source, { filename: rel });
            });
        });
    }
});

describe('Frontend Core: UI Shell (frontend/js/core/ui-shell.js)', () => {
    const UI_SHELL_PATH = path.join(REPO_ROOT, 'frontend', 'js', 'core', 'ui-shell.js');

    function createUiShellSandbox() {
        const listeners = new Map();
        const attrs = new Map();
        const observers = [];

        function makeClassList(initial = []) {
            const set = new Set(initial);
            return {
                contains: (c) => set.has(c),
                add: (...cs) => cs.forEach((c) => set.add(c)),
                remove: (...cs) => cs.forEach((c) => set.delete(c)),
                toggle: (c, force) => {
                    if (force === undefined) {
                        if (set.has(c)) { set.delete(c); return false; }
                        set.add(c); return true;
                    }
                    if (force) set.add(c); else set.delete(c);
                    return Boolean(force);
                },
            };
        }

        function makeEl(id, classes = []) {
            const elListeners = new Map();
            const elAttrs = new Map();
            return {
                id,
                className: classes.join(' '),
                classList: makeClassList(classes),
                style: {},
                checked: false,
                setAttribute: (k, v) => elAttrs.set(k, String(v)),
                getAttribute: (k) => elAttrs.get(k) ?? null,
                addEventListener: (ev, fn) => {
                    if (!elListeners.has(ev)) elListeners.set(ev, []);
                    elListeners.get(ev).push(fn);
                },
                dispatch: (ev, eventObj = {}) => {
                    for (const fn of elListeners.get(ev) || []) fn(eventObj);
                },
                querySelectorAll: () => [],
            };
        }

        const sidebar = makeEl('sidebar', ['sidebar']);
        const mobileMenuBtn = makeEl('mobileMenuBtn', ['mobile-menu-btn']);
        const sidebarToggle = makeEl('sidebarToggle', ['sidebar-toggle']);
        const notifPanel = makeEl('notificationPanel', ['notification-panel', 'active']);
        const notifBtn = makeEl('notificationBtn', ['notification-btn']);
        const unifiedModal = makeEl('attendeesModal', ['eqr-modal-backdrop', 'open']);
        const detailToggle = makeEl('global-detail-modal');
        detailToggle.checked = true;
        const chatbotWindow = makeEl('chatbotWindow', ['active']);

        const byId = new Map([
            ['mobileMenuBtn', mobileMenuBtn],
            ['sidebarToggle', sidebarToggle],
            ['notificationPanel', notifPanel],
            ['notificationBtn', notifBtn],
            ['global-detail-modal', detailToggle],
            ['chatbotWindow', chatbotWindow],
        ]);

        const body = makeEl('body');
        const createdBackdrops = [];
        body.appendChild = (el) => { createdBackdrops.push(el); return el; };

        const document = {
            body,
            getElementById: (id) => byId.get(id) || null,
            querySelector: (sel) => (sel === '.sidebar' ? sidebar : null),
            querySelectorAll: (sel) => {
                if (sel === '.eqr-modal-backdrop' || sel === '.eqr-modal-backdrop.open') {
                    return unifiedModal.classList.contains('open') ? [unifiedModal] : [];
                }
                return [];
            },
            createElement: () => makeEl('backdrop'),
            addEventListener: (ev, fn) => {
                if (!listeners.has(ev)) listeners.set(ev, []);
                listeners.get(ev).push(fn);
            },
        };

        class MockMutationObserver {
            constructor(cb) { this.cb = cb; observers.push(this); }
            observe() {}
            trigger() { this.cb(); }
        }

        const sandbox = {
            document,
            MutationObserver: MockMutationObserver,
            innerWidth: 1280,
            console,
            String,
            Boolean,
        };
        sandbox.window = sandbox;
        sandbox.globalThis = sandbox;

        const code = fs.readFileSync(UI_SHELL_PATH, 'utf8');
        vm.runInNewContext(code, sandbox, { filename: UI_SHELL_PATH });

        for (const fn of listeners.get('DOMContentLoaded') || []) fn();

        return {
            sandbox,
            listeners,
            observers,
            sidebar,
            mobileMenuBtn,
            sidebarToggle,
            notifPanel,
            notifBtn,
            unifiedModal,
            detailToggle,
            chatbotWindow,
            createdBackdrops,
            body,
            triggerEscape: () => {
                for (const fn of listeners.get('keydown') || []) fn({ key: 'Escape' });
            },
        };
    }

    it('creates sidebar backdrop, syncs ARIA expanded states, and handles Escape across modals/drawers', () => {
        const ui = createUiShellSandbox();
        assert.equal(ui.createdBackdrops.length, 1);
        assert.equal(ui.mobileMenuBtn.getAttribute('aria-expanded'), 'false');
        assert.equal(ui.sidebarToggle.getAttribute('aria-expanded'), 'true');
        assert.equal(ui.notifBtn.getAttribute('aria-expanded'), 'true');

        // Simulate sidebar opening & collapsing via MutationObserver
        ui.sidebar.classList.add('active', 'collapsed');
        ui.observers[0].trigger();
        assert.equal(ui.mobileMenuBtn.getAttribute('aria-expanded'), 'true');
        assert.equal(ui.sidebarToggle.getAttribute('aria-expanded'), 'false');
        assert.equal(ui.body.classList.contains('sidebar-collapsed'), true);
        assert.equal(ui.createdBackdrops[0].classList.contains('active'), true);

        // Escape closes unified modal, checkbox modal, notification panel, sidebar drawer, and chatbot
        ui.triggerEscape();
        assert.equal(ui.unifiedModal.classList.contains('open'), false);
        assert.equal(ui.detailToggle.checked, false);
        assert.equal(ui.notifPanel.classList.contains('active'), false);
        assert.equal(ui.sidebar.classList.contains('active'), false);
        assert.equal(ui.chatbotWindow.classList.contains('active'), false);
    });

    it('guards against duplicate initialization when loaded twice', () => {
        const ui = createUiShellSandbox();
        const code = fs.readFileSync(UI_SHELL_PATH, 'utf8');
        vm.runInNewContext(code, ui.sandbox, { filename: UI_SHELL_PATH });
        assert.equal(ui.sandbox.__eqrUiShellLoaded, true);
        assert.equal(ui.createdBackdrops.length, 1);
    });
});
