import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const FRONTEND_DIR = path.join(REPO_ROOT, 'frontend');
const CSS_DIR = path.join(FRONTEND_DIR, 'css');

const LANDING_PAGE = path.join(FRONTEND_DIR, 'index.html');
const ADMIN_PAGES = [
    'index.html',
    'create_event.html',
    'events.html',
    'feedback.html',
    'profile.html',
    'qr.html',
    'static.html',
].map((f) => path.join(FRONTEND_DIR, 'pages', 'admin', f));

const USER_PAGES = [
    'index.html',
    'tickets.html',
    'feedback.html',
    'profile.html',
].map((f) => path.join(FRONTEND_DIR, 'pages', 'user', f));

const APP_PAGES = [...ADMIN_PAGES, ...USER_PAGES];
const ALL_HTML_PAGES = [LANDING_PAGE, ...APP_PAGES];

const PAGE_JS_PAIRS = [
    ['frontend/index.html', 'frontend/js/core/main.js'],
    ['frontend/pages/admin/index.html', 'frontend/js/admin/dashboard.js'],
    ['frontend/pages/admin/create_event.html', 'frontend/js/admin/create-event.js'],
    ['frontend/pages/admin/events.html', 'frontend/js/admin/events.js'],
    ['frontend/pages/admin/feedback.html', 'frontend/js/admin/feedback.js'],
    ['frontend/pages/admin/profile.html', 'frontend/js/admin/profile.js'],
    ['frontend/pages/admin/qr.html', 'frontend/js/admin/qr-checkin.js'],
    ['frontend/pages/admin/static.html', 'frontend/js/admin/statistics.js'],
    ['frontend/pages/user/index.html', 'frontend/js/user/suggest-events.js'],
    ['frontend/pages/user/tickets.html', 'frontend/js/user/my-tickets.js'],
    ['frontend/pages/user/feedback.html', 'frontend/js/user/feedback.js'],
    ['frontend/pages/user/profile.html', 'frontend/js/user/profile.js'],
];

function walkFiles(dir, ext) {
    const out = [];
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) out.push(...walkFiles(full, ext));
        else if (entry.name.endsWith(ext)) out.push(full);
    }
    return out;
}

function isExternalUrl(ref) {
    return /^(https?:|\/\/|data:|mailto:|tel:|#)/i.test(ref.trim());
}

function stripQueryAndHash(ref) {
    return ref.split(/[?#]/)[0];
}

function extractAttrValues(html, tagName, attrName) {
    const tagRe = new RegExp(`<${tagName}\\b[^>]*>`, 'gi');
    const attrRe = new RegExp(`\\b${attrName}\\s*=\\s*["']([^"']+)["']`, 'i');
    const values = [];
    for (const match of html.matchAll(tagRe)) {
        const attrMatch = match[0].match(attrRe);
        if (attrMatch) values.push(attrMatch[1]);
    }
    return values;
}

describe('Frontend HTML Asset & Stylesheet Contracts (all 12 pages)', () => {
    for (const htmlPath of ALL_HTML_PAGES) {
        const rel = path.relative(REPO_ROOT, htmlPath);

        it(`resolves all local <link href> and <script src> assets on disk: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            const dir = path.dirname(htmlPath);
            const missing = [];

            for (const href of extractAttrValues(html, 'link', 'href')) {
                if (isExternalUrl(href)) continue;
                const resolved = path.resolve(dir, stripQueryAndHash(href));
                if (!fs.existsSync(resolved)) missing.push(`link:${href}`);
            }

            for (const src of extractAttrValues(html, 'script', 'src')) {
                if (isExternalUrl(src)) continue;
                const resolved = path.resolve(dir, stripQueryAndHash(src));
                if (!fs.existsSync(resolved)) missing.push(`script:${src}`);
            }

            assert.deepEqual(missing, [], `Broken local assets in ${rel}: ${missing.join(', ')}`);
        });

        it(`loads design-system.css: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            const hrefs = extractAttrValues(html, 'link', 'href');
            assert.ok(
                hrefs.some((h) => stripQueryAndHash(h).endsWith('design-system.css')),
                `${rel} must load design-system.css`
            );
        });
    }

    for (const htmlPath of APP_PAGES) {
        const rel = path.relative(REPO_ROOT, htmlPath);
        it(`loads shared layout.css on app page: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            const hrefs = extractAttrValues(html, 'link', 'href');
            assert.ok(
                hrefs.some((h) => stripQueryAndHash(h).endsWith('layout.css')),
                `${rel} must load layout.css`
            );
        });
    }

    for (const htmlPath of USER_PAGES) {
        const rel = path.relative(REPO_ROOT, htmlPath);
        it(`does NOT import admin/dashboard.css on user page: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            const hrefs = extractAttrValues(html, 'link', 'href');
            const adminImport = hrefs.find((h) => h.includes('admin/dashboard.css'));
            assert.equal(adminImport, undefined, `${rel} must not import admin/dashboard.css`);
        });
    }
});

describe('Frontend Design System & CSS Hygiene', () => {
    it('contains ZERO generic purple AI gradient tokens (#667eea, #764ba2) in frontend/css/**', () => {
        const cssFiles = walkFiles(CSS_DIR, '.css');
        const violations = [];
        for (const file of cssFiles) {
            const content = fs.readFileSync(file, 'utf8');
            const matches = content.match(/#(?:667eea|764ba2)/gi);
            if (matches) {
                violations.push(`${path.relative(REPO_ROOT, file)} (${matches.length} occurrence(s))`);
            }
        }
        assert.deepEqual(violations, [], `Found forbidden purple gradient colors:\n${violations.join('\n')}`);
    });

    it('defines prefers-reduced-motion and :focus-visible in frontend/css/design-system.css', () => {
        const dsPath = path.join(CSS_DIR, 'design-system.css');
        const css = fs.readFileSync(dsPath, 'utf8');
        assert.ok(/prefers-reduced-motion/.test(css), 'design-system.css must define @media (prefers-reduced-motion: reduce)');
        assert.ok(/:focus-visible/.test(css), 'design-system.css must define :focus-visible styles');
    });
});

describe('Frontend Accessibility Basics', () => {
    for (const htmlPath of ALL_HTML_PAGES) {
        const rel = path.relative(REPO_ROOT, htmlPath);
        it(`declares lang="vi" and viewport meta tag: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(/<html\b[^>]*\blang\s*=\s*["']vi["']/i.test(html), `${rel} missing <html lang="vi">`);
            assert.ok(/<meta\b[^>]*\bname\s*=\s*["']viewport["']/i.test(html), `${rel} missing viewport meta tag`);
        });
    }

    for (const htmlPath of APP_PAGES) {
        const rel = path.relative(REPO_ROOT, htmlPath);
        it(`contains semantic <main> landmark and aria-label on icon-only toggle/notification buttons: ${rel}`, () => {
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(/<main\b/i.test(html), `${rel} missing semantic <main> landmark`);

            const iconButtonRe = /<button\b([^>]*class\s*=\s*["'][^"']*(?:sidebar-toggle|mobile-menu-btn|notification-btn)[^"']*["'][^>]*)>/gi;
            const missingAria = [];
            for (const m of html.matchAll(iconButtonRe)) {
                if (!/\baria-label\s*=\s*["'][^"']+["']/i.test(m[1])) {
                    missingAria.push(m[0].trim());
                }
            }
            assert.deepEqual(
                missingAria,
                [],
                `${rel} has toggle/notification button(s) missing aria-label:\n${missingAria.join('\n')}`
            );
        });
    }
});

describe('Frontend HTML <-> JS DOM ID Parity', () => {
    for (const [htmlRel, jsRel] of PAGE_JS_PAIRS) {
        it(`matches all static getElementById(...) targets: ${jsRel} -> ${htmlRel}`, () => {
            const html = fs.readFileSync(path.join(REPO_ROOT, htmlRel), 'utf8');
            const js = fs.readFileSync(path.join(REPO_ROOT, jsRel), 'utf8');

            // Strip single-line and multi-line comments from JS before scanning
            const jsNoComments = js
                .replace(/\/\*[\s\S]*?\*\//g, '')
                .replace(/(^|[^:\\])\/\/.*$/gm, '$1');

            const htmlIds = new Set(
                [...html.matchAll(/\bid\s*=\s*["']([^"']+)["']/gi)].map((m) => m[1])
            );

            // IDs dynamically created inside the JS file itself (e.g., template strings or el.id = '...')
            const jsDynamicIds = new Set([
                ...[...jsNoComments.matchAll(/\bid\s*=\s*["']([^"']+)["']/gi)].map((m) => m[1]),
                ...[...jsNoComments.matchAll(/\.id\s*=\s*["']([^"']+)["']/gi)].map((m) => m[1]),
            ]);

            const missing = [];
            for (const m of jsNoComments.matchAll(/getElementById\(\s*["']([^"']+)["']\s*\)/g)) {
                const id = m[1];
                if (!htmlIds.has(id) && !jsDynamicIds.has(id)) {
                    missing.push(id);
                }
            }

            const uniqueMissing = [...new Set(missing)];
            assert.deepEqual(
                uniqueMissing,
                [],
                `${jsRel} references DOM IDs not present in ${htmlRel}: ${uniqueMissing.join(', ')}`
            );
        });
    }
});
