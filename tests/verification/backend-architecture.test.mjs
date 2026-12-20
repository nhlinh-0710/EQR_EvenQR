import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const MAIN_JAVA_DIR = path.join(REPO_ROOT, 'backend', 'src', 'main', 'java');
const TEST_JAVA_DIR = path.join(REPO_ROOT, 'backend', 'src', 'test', 'java');
const CONTROLLER_DIR = path.join(MAIN_JAVA_DIR, 'com', 'eventqr', 'controller');

function walkFiles(dir, ext) {
    if (!fs.existsSync(dir)) return [];
    const results = [];
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) results.push(...walkFiles(full, ext));
        else if (entry.name.endsWith(ext)) results.push(full);
    }
    return results;
}

function stripJavaStringsAndComments(source) {
    let out = '';
    let i = 0;
    const n = source.length;
    while (i < n) {
        const ch = source[i];
        const next = source[i + 1];
        // Line comment
        if (ch === '/' && next === '/') {
            while (i < n && source[i] !== '\n') i++;
            continue;
        }
        // Block comment
        if (ch === '/' && next === '*') {
            i += 2;
            while (i < n - 1 && !(source[i] === '*' && source[i + 1] === '/')) i++;
            i += 2;
            continue;
        }
        // Text block """..."""
        if (ch === '"' && next === '"' && source[i + 2] === '"') {
            i += 3;
            while (i < n - 2 && !(source[i] === '"' && source[i + 1] === '"' && source[i + 2] === '"')) {
                if (source[i] === '\\') i += 2;
                else i++;
            }
            i += 3;
            continue;
        }
        // String literal
        if (ch === '"') {
            i++;
            while (i < n && source[i] !== '"') {
                if (source[i] === '\\') i += 2;
                else i++;
            }
            i++;
            continue;
        }
        // Char literal
        if (ch === '\'') {
            i++;
            while (i < n && source[i] !== '\'') {
                if (source[i] === '\\') i += 2;
                else i++;
            }
            i++;
            continue;
        }
        out += ch;
        i++;
    }
    return out;
}

function checkBalancedBraces(source) {
    const stripped = stripJavaStringsAndComments(source);
    let depth = 0;
    let sawBrace = false;
    for (const ch of stripped) {
        if (ch === '{') {
            depth++;
            sawBrace = true;
        } else if (ch === '}') {
            depth--;
            if (depth < 0) return { ok: false, reason: 'closing brace before matching opening brace' };
        }
    }
    if (!sawBrace) return { ok: false, reason: 'no class/interface braces found' };
    if (depth !== 0) return { ok: false, reason: `unclosed braces remaining: ${depth}` };
    return { ok: true };
}

describe('Backend Controller Architecture & Security Contracts', () => {
    const controllerFiles = walkFiles(CONTROLLER_DIR, '.java');

    it('discovers Java controller files', () => {
        assert.ok(controllerFiles.length >= 10, `Expected >= 10 controllers, found ${controllerFiles.length}`);
    });

    it('contains ZERO hardcoded EventQR_TicketSignatureSecret or EventQR_SuperSecretKey strings in controllers', () => {
        const violations = [];
        for (const file of controllerFiles) {
            const src = fs.readFileSync(file, 'utf8');
            if (/EventQR_TicketSignatureSecret|EventQR_SuperSecretKey/.test(src)) {
                violations.push(path.basename(file));
            }
        }
        assert.deepEqual(
            violations,
            [],
            `Hardcoded secrets found in controller(s): ${violations.join(', ')}`
        );
    });

    it('contains ZERO com.eventqr.repository.* imports in controllers (Controller -> Service -> Repository layering)', () => {
        const violations = [];
        for (const file of controllerFiles) {
            const src = fs.readFileSync(file, 'utf8');
            const matches = src.match(/import\s+com\.eventqr\.repository\.[A-Za-z0-9_*]+;/g);
            if (matches) {
                violations.push(`${path.basename(file)}: ${matches.join(', ')}`);
            }
        }
        assert.deepEqual(
            violations,
            [],
            `Controllers importing repositories directly:\n${violations.join('\n')}`
        );
    });

    it('contains ZERO field-injected @Autowired private fields in controllers (constructor injection only)', () => {
        const violations = [];
        for (const file of controllerFiles) {
            const src = fs.readFileSync(file, 'utf8');
            // Match @Autowired followed by private field declaration (ending with ; rather than constructor '(')
            const fieldInjectionRe = /@Autowired\s+(?:@[A-Za-z0-9_]+(?:\([^)]*\))?\s+)*private\s+[^;{(]+;/g;
            const matches = src.match(fieldInjectionRe);
            if (matches) {
                violations.push(`${path.basename(file)}: ${matches.map((m) => m.replace(/\s+/g, ' ')).join(' | ')}`);
            }
        }
        assert.deepEqual(
            violations,
            [],
            `Field-injected @Autowired fields found in controller(s):\n${violations.join('\n')}`
        );
    });

    it('ImageController blocks .svg inline serving and normalizes/validates paths against base dir', () => {
        const imgCtrlPath = path.join(CONTROLLER_DIR, 'ImageController.java');
        const src = fs.readFileSync(imgCtrlPath, 'utf8');
        const stripped = stripJavaStringsAndComments(src);

        assert.ok(!/"\.svg"/i.test(src), 'ImageController must not allow .svg in allowed extensions');
        assert.ok(!/image\/svg\+xml/i.test(src), 'ImageController must not serve image/svg+xml inline');
        assert.ok(/\.normalize\s*\(/.test(stripped), 'ImageController must normalize file paths');
        assert.ok(/\.startsWith\s*\(/.test(stripped), 'ImageController must validate normalized path startsWith base dir');
    });

    it('AuthController does NOT bind @RequestBody Account directly on /register or /login', () => {
        const authCtrlPath = path.join(CONTROLLER_DIR, 'AuthController.java');
        const src = fs.readFileSync(authCtrlPath, 'utf8');

        assert.ok(
            !/@PostMapping\s*\(\s*"\/register"\s*\)[\s\S]{0,250}@RequestBody\s+Account\b/.test(src),
            'AuthController /register must bind a dedicated DTO (RegisterRequest), not @RequestBody Account'
        );
        assert.ok(
            !/@PostMapping\s*\(\s*"\/login"\s*\)[\s\S]{0,250}@RequestBody\s+Account\b/.test(src),
            'AuthController /login must bind a dedicated DTO (LoginRequest), not @RequestBody Account'
        );
    });

    it('SecurityConfig does NOT expose /api/auth/** wildcard in permitAll (protects /api/auth/profile/** and /api/auth/me)', () => {
        const secPath = path.join(MAIN_JAVA_DIR, 'com', 'eventqr', 'config', 'SecurityConfig.java');
        const src = fs.readFileSync(secPath, 'utf8');
        assert.ok(
            !/requestMatchers\([^)]*"\/api\/auth\/\*\*"[^)]*\)\.permitAll\(\)/.test(src),
            'SecurityConfig must not permitAll() on /api/auth/** wildcard; only public auth endpoints (/login, /register, /forgot, /health, /test) should be permitAll()'
        );
    });
});

describe('Backend Controller Test Suite Alignment Contracts', () => {
    const controllerTestDir = path.join(TEST_JAVA_DIR, 'com', 'eventqr', 'controller');
    const controllerTests = walkFiles(controllerTestDir, 'Test.java');

    it('contains ZERO com.eventqr.repository.* imports in controller unit tests', () => {
        const violations = [];
        for (const file of controllerTests) {
            const src = fs.readFileSync(file, 'utf8');
            const matches = src.match(/import\s+com\.eventqr\.repository\.[A-Za-z0-9_*]+;/g);
            if (matches) violations.push(`${path.basename(file)}: ${matches.join(', ')}`);
        }
        assert.deepEqual(
            violations,
            [],
            `Controller tests still importing repositories directly:\n${violations.join('\n')}`
        );
    });

    it('contains ZERO removed constructors or static BASE_DIR reflection in tests', () => {
        const allTests = walkFiles(TEST_JAVA_DIR, '.java');
        const violations = [];
        for (const file of allTests) {
            const src = fs.readFileSync(file, 'utf8');
            if (/new\s+ImageController\s*\(\s*\)/.test(src)) {
                violations.push(`${path.basename(file)}: calls removed 0-arg new ImageController()`);
            }
            if (/"BASE_DIR"/.test(src)) {
                violations.push(`${path.basename(file)}: reflects removed ImageController.BASE_DIR field`);
            }
            if (/controller\.deleteEvent\s*\(\s*\d+L\s*\)/.test(src)) {
                violations.push(`${path.basename(file)}: calls removed 1-arg AdminEventController.deleteEvent(Long)`);
            }
        }
        assert.deepEqual(violations, [], `Stale removed signatures in backend tests:\n${violations.join('\n')}`);
    });
});

describe('Backend Java Structural Sanity (balanced braces & matching package declarations)', () => {
    const allMainJava = walkFiles(MAIN_JAVA_DIR, '.java').map((f) => ({ file: f, root: MAIN_JAVA_DIR }));
    const allTestJava = walkFiles(TEST_JAVA_DIR, '.java').map((f) => ({ file: f, root: TEST_JAVA_DIR }));
    const allJava = [...allMainJava, ...allTestJava];

    it('finds main and test Java files to validate', () => {
        assert.ok(allMainJava.length >= 40, `Expected >= 40 main Java files, found ${allMainJava.length}`);
        assert.ok(allTestJava.length >= 20, `Expected >= 20 test Java files, found ${allTestJava.length}`);
    });

    for (const { file, root } of allJava) {
        const rel = path.relative(REPO_ROOT, file);
        it(`has balanced braces and valid package declaration: ${rel}`, () => {
            const src = fs.readFileSync(file, 'utf8');
            const braceCheck = checkBalancedBraces(src);
            assert.ok(braceCheck.ok, `${rel}: ${braceCheck.reason}`);

            const expectedPkg = path.dirname(path.relative(root, file)).split(path.sep).join('.');
            const pkgMatch = src.match(/^\s*package\s+([a-zA-Z0-9_.]+)\s*;/m);
            assert.ok(pkgMatch, `${rel}: missing package declaration`);
            assert.equal(pkgMatch[1], expectedPkg, `${rel}: package '${pkgMatch[1]}' does not match folder '${expectedPkg}'`);
        });
    }
});
