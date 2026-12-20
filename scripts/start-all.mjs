#!/usr/bin/env node
/**
 * EventQR Unified Project Launcher (Zero-dependency Node.js Orchestrator)
 * Starts both Spring Boot Backend (port 8080) and Static Frontend Server (port 5500)
 * with automatic config bootstrap, readiness health-check, and clean process-tree shutdown.
 */

import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import net from 'node:net';
import { spawn, execSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const ROOT_DIR = path.resolve(path.dirname(__filename), '..');
const FRONTEND_DIR = path.join(ROOT_DIR, 'frontend');
const BACKEND_DIR = path.join(ROOT_DIR, 'backend');
const BACKEND_POM = path.join(BACKEND_DIR, 'pom.xml');
const MVNW_CMD = path.join(BACKEND_DIR, process.platform === 'win32' ? 'mvnw.cmd' : 'mvnw');
const APP_PROPS = path.join(BACKEND_DIR, 'src', 'main', 'resources', 'application.properties');
const APP_PROPS_EXAMPLE = path.join(BACKEND_DIR, 'src', 'main', 'resources', 'application.properties.example');

const args = new Set(process.argv.slice(2));
const FRONTEND_PORT = Number(process.env.FRONTEND_PORT || 5500);
const BACKEND_PORT = Number(process.env.BACKEND_PORT || 8080);
const KILL_PORTS = args.has('--kill-ports');
const NO_OPEN = args.has('--no-open') || process.env.CI === 'true';
const FRONTEND_ONLY = args.has('--frontend-only');

const COLORS = {
    reset: '\x1b[0m',
    bold: '\x1b[1m',
    cyan: '\x1b[36m',
    green: '\x1b[32m',
    yellow: '\x1b[33m',
    red: '\x1b[31m',
    magenta: '\x1b[35m',
    gray: '\x1b[90m'
};

const MIME_TYPES = {
    '.html': 'text/html; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.js': 'application/javascript; charset=utf-8',
    '.mjs': 'application/javascript; charset=utf-8',
    '.json': 'application/json; charset=utf-8',
    '.png': 'image/png',
    '.jpg': 'image/jpeg',
    '.jpeg': 'image/jpeg',
    '.gif': 'image/gif',
    '.webp': 'image/webp',
    '.svg': 'image/svg+xml',
    '.ico': 'image/x-icon',
    '.woff': 'font/woff',
    '.woff2': 'font/woff2',
    '.ttf': 'font/ttf'
};

function log(tag, color, message) {
    const prefix = `${color}${COLORS.bold}[${tag}]${COLORS.reset}`;
    console.log(`${prefix} ${message}`);
}

function ensureBackendProperties() {
    if (FRONTEND_ONLY) return;
    if (!fs.existsSync(APP_PROPS) && fs.existsSync(APP_PROPS_EXAMPLE)) {
        fs.copyFileSync(APP_PROPS_EXAMPLE, APP_PROPS);
        log(
            'SETUP',
            COLORS.yellow,
            'Đã tự động khởi tạo backend/src/main/resources/application.properties từ file mẫu. Hãy kiểm tra user/password MySQL nếu cần.'
        );
    }
}

function freePortWindows(port) {
    try {
        const output = execSync(`netstat -ano | findstr :${port}`, { stdio: ['ignore', 'pipe', 'ignore'] }).toString();
        const pids = new Set();
        for (const line of output.split(/\r?\n/)) {
            if (!line.includes('LISTENING')) continue;
            const parts = line.trim().split(/\s+/);
            const pid = parts[parts.length - 1];
            if (pid && /^\d+$/.test(pid) && pid !== '0' && Number(pid) !== process.pid) {
                pids.add(pid);
            }
        }
        for (const pid of pids) {
            log('CLEAN', COLORS.yellow, `Đang giải phóng cổng ${port} (PID ${pid})...`);
            execSync(`taskkill /PID ${pid} /T /F`, { stdio: 'ignore' });
        }
    } catch (_) {
        // Port is already free
    }
}

function freePortUnix(port) {
    try {
        const output = execSync(`lsof -ti tcp:${port}`, { stdio: ['ignore', 'pipe', 'ignore'] }).toString();
        for (const pid of output.split(/\r?\n/).filter(Boolean)) {
            if (Number(pid) !== process.pid) {
                log('CLEAN', COLORS.yellow, `Đang giải phóng cổng ${port} (PID ${pid})...`);
                process.kill(Number(pid), 'SIGKILL');
            }
        }
    } catch (_) {
        // Port is already free
    }
}

function checkPortFree(port) {
    return new Promise((resolve) => {
        const tester = net
            .createServer()
            .once('error', () => resolve(false))
            .once('listening', () => tester.once('close', () => resolve(true)).close())
            .listen(port, '127.0.0.1');
    });
}

async function preparePorts() {
    const ports = FRONTEND_ONLY ? [FRONTEND_PORT] : [FRONTEND_PORT, BACKEND_PORT];
    if (KILL_PORTS) {
        for (const p of ports) {
            if (process.platform === 'win32') freePortWindows(p);
            else freePortUnix(p);
        }
        await new Promise((r) => setTimeout(r, 400));
    }

    for (const p of ports) {
        const isFree = await checkPortFree(p);
        if (!isFree) {
            log(
                'ERROR',
                COLORS.red,
                `Cổng ${p} đang được sử dụng. Hãy chạy lệnh "npm run dev" để tự động giải phóng cổng và khởi động lại.`
            );
            process.exit(1);
        }
    }
}

function startFrontendServer() {
    const server = http.createServer((req, res) => {
        try {
            const parsedUrl = new URL(req.url || '/', `http://localhost:${FRONTEND_PORT}`);
            let pathname = decodeURIComponent(parsedUrl.pathname);
            if (pathname === '/') pathname = '/index.html';

            const safeTarget = path.normalize(path.join(FRONTEND_DIR, pathname));
            if (!safeTarget.startsWith(FRONTEND_DIR)) {
                res.writeHead(403, { 'Content-Type': 'text/plain; charset=utf-8' });
                res.end('403 Forbidden');
                return;
            }

            let filePath = safeTarget;
            if (fs.existsSync(filePath) && fs.statSync(filePath).isDirectory()) {
                filePath = path.join(filePath, 'index.html');
            }

            if (!fs.existsSync(filePath) || !fs.statSync(filePath).isFile()) {
                res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
                res.end('404 Not Found');
                return;
            }

            const ext = path.extname(filePath).toLowerCase();
            const contentType = MIME_TYPES[ext] || 'application/octet-stream';
            res.writeHead(200, {
                'Content-Type': contentType,
                'Cache-Control': 'no-cache'
            });
            fs.createReadStream(filePath).pipe(res);
        } catch (err) {
            res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
            res.end('500 Internal Server Error');
        }
    });

    return new Promise((resolve, reject) => {
        server.once('error', reject);
        server.listen(FRONTEND_PORT, () => {
            log('FRONTEND', COLORS.cyan, `Web UI sẵn sàng tại http://localhost:${FRONTEND_PORT}`);
            resolve(server);
        });
    });
}

function resolveMavenCommand() {
    const isWin = process.platform === 'win32';
    try {
        execSync(isWin ? 'where mvn' : 'command -v mvn', { stdio: 'ignore' });
        return { bin: 'mvn', label: 'mvn (system)' };
    } catch (_) {
        if (fs.existsSync(MVNW_CMD)) {
            return { bin: MVNW_CMD, label: 'backend/mvnw (Maven Wrapper)' };
        }
        return null;
    }
}

function checkTcpOpen(host, port, timeoutMs = 1500) {
    return new Promise((resolve) => {
        const socket = new net.Socket();
        const done = (ok) => {
            socket.destroy();
            resolve(ok);
        };
        socket.setTimeout(timeoutMs);
        socket.once('connect', () => done(true));
        socket.once('timeout', () => done(false));
        socket.once('error', () => done(false));
        socket.connect(port, host);
    });
}

function startBackendProcess() {
    const isWin = process.platform === 'win32';
    const maven = resolveMavenCommand();
    if (!maven) {
        log('ERROR', COLORS.red, 'Không tìm thấy Maven (mvn) và thiếu backend/mvnw. Hãy cài Apache Maven 3.8+.');
        process.exit(1);
    }

    const cmd = isWin ? 'cmd.exe' : maven.bin;
    const mavenCall = maven.bin === 'mvn' ? 'mvn' : `"${maven.bin}"`;
    const cmdArgs = isWin
        ? ['/d', '/s', '/c', `"${mavenCall} -f "${BACKEND_POM}" spring-boot:run"`]
        : ['-f', BACKEND_POM, 'spring-boot:run'];

    log('BACKEND', COLORS.magenta, `Đang khởi động Spring Boot API Server bằng ${maven.label}...`);
    const child = spawn(cmd, cmdArgs, {
        cwd: ROOT_DIR,
        stdio: ['ignore', 'pipe', 'pipe'],
        env: { ...process.env },
        windowsVerbatimArguments: isWin
    });

    const pipeLines = (stream, isErr = false) => {
        let buffer = '';
        stream.on('data', (chunk) => {
            buffer += chunk.toString();
            const lines = buffer.split(/\r?\n/);
            buffer = lines.pop() ?? '';
            for (const line of lines) {
                if (!line.trim()) continue;
                log('BACKEND', isErr ? COLORS.yellow : COLORS.magenta, line);
            }
        });
    };

    pipeLines(child.stdout, false);
    pipeLines(child.stderr, true);

    return child;
}

function waitForBackendHealth(timeoutMs = 120000) {
    const start = Date.now();
    const healthUrl = `http://localhost:${BACKEND_PORT}/api/auth/health`;

    return new Promise((resolve, reject) => {
        const check = () => {
            const req = http.get(healthUrl, (res) => {
                res.resume();
                if (res.statusCode === 200) {
                    resolve();
                } else {
                    retry();
                }
            });
            req.on('error', retry);
            req.setTimeout(2000, () => {
                req.destroy();
                retry();
            });
        };

        const retry = () => {
            if (Date.now() - start >= timeoutMs) {
                reject(new Error('Quá thời gian chờ Backend khởi động'));
                return;
            }
            setTimeout(check, 1500);
        };

        check();
    });
}

function openBrowser(url) {
    if (NO_OPEN) return;
    try {
        if (process.platform === 'win32') {
            spawn('cmd.exe', ['/c', 'start', '', url], { detached: true, stdio: 'ignore' }).unref();
        } else if (process.platform === 'darwin') {
            spawn('open', [url], { detached: true, stdio: 'ignore' }).unref();
        } else {
            spawn('xdg-open', [url], { detached: true, stdio: 'ignore' }).unref();
        }
    } catch (_) {
        // Ignore if headless environment
    }
}

async function main() {
    console.log(`\n${COLORS.bold}${COLORS.cyan}====================================================${COLORS.reset}`);
    console.log(`${COLORS.bold}   EventQR v2.0 — Full-Stack Development Launcher${COLORS.reset}`);
    console.log(`${COLORS.bold}${COLORS.cyan}====================================================${COLORS.reset}\n`);

    ensureBackendProperties();
    await preparePorts();

    const frontendServer = await startFrontendServer();
    let backendProcess = null;
    let shuttingDown = false;

    const shutdown = (exitCode = 0) => {
        if (shuttingDown) return;
        shuttingDown = true;
        console.log('');
        log('STOP', COLORS.yellow, 'Đang đóng toàn bộ dịch vụ EventQR...');

        frontendServer.close();

        if (backendProcess && backendProcess.pid) {
            try {
                if (process.platform === 'win32') {
                    execSync(`taskkill /PID ${backendProcess.pid} /T /F`, { stdio: 'ignore' });
                } else {
                    backendProcess.kill('SIGTERM');
                }
            } catch (_) {}
        }

        log('STOP', COLORS.green, 'Đã dừng sạch sẽ Backend & Frontend.');
        process.exit(exitCode);
    };

    process.on('SIGINT', () => shutdown(0));
    process.on('SIGTERM', () => shutdown(0));

    if (FRONTEND_ONLY) {
        openBrowser(`http://localhost:${FRONTEND_PORT}`);
        return;
    }

    let dbPort = 3307;
    try {
        const propsText = fs.readFileSync(APP_PROPS, 'utf8');
        const match = propsText.match(/^spring\.datasource\.url=.*:(\d+)\//m);
        if (match) dbPort = Number(match[1]);
    } catch (_) {}

    const mysqlReachable = await checkTcpOpen('127.0.0.1', dbPort);
    if (!mysqlReachable) {
        log(
            'WARN',
            COLORS.yellow,
            `Chưa phát hiện MySQL trên cổng ${dbPort}. Hãy khởi chạy container riêng của EventQR bằng lệnh: docker compose up -d`
        );
    }

    backendProcess = startBackendProcess();
    backendProcess.on('exit', (code) => {
        if (!shuttingDown) {
            log('ERROR', COLORS.red, `Backend đã dừng với mã thoát ${code ?? 1}. Kiểm tra kết nối MySQL trong application.properties.`);
            shutdown(code ?? 1);
        }
    });

    try {
        await waitForBackendHealth();
        console.log(`\n${COLORS.green}${COLORS.bold}✔ Hệ thống EventQR đã khởi động hoàn tất!${COLORS.reset}`);
        console.log(`  • Giao diện Web (Frontend) : ${COLORS.cyan}http://localhost:${FRONTEND_PORT}${COLORS.reset}`);
        console.log(`  • REST API (Backend)       : ${COLORS.magenta}http://localhost:${BACKEND_PORT}/api${COLORS.reset}`);
        console.log(`  • Health Check             : ${COLORS.gray}http://localhost:${BACKEND_PORT}/api/auth/health${COLORS.reset}`);
        console.log(`  • Nhấn ${COLORS.bold}Ctrl + C${COLORS.reset} để dừng đồng thời cả Frontend và Backend.\n`);

        openBrowser(`http://localhost:${FRONTEND_PORT}`);
    } catch (err) {
        log('WARN', COLORS.yellow, err.message);
    }
}

main().catch((err) => {
    log('FATAL', COLORS.red, err.message || String(err));
    process.exit(1);
});
