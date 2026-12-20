import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const SCHEMA_SQL_PATH = path.join(REPO_ROOT, 'database', 'even_qr.sql');
const SEED_SQL_PATH = path.join(REPO_ROOT, 'database', 'seed.sql');
const DOCKER_COMPOSE_PATH = path.join(REPO_ROOT, 'docker-compose.yml');
const MODEL_DIR = path.join(REPO_ROOT, 'backend', 'src', 'main', 'java', 'com', 'eventqr', 'model');

function parseSqlSchema(sql) {
    const tables = new Map();
    const tableRe = /CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?`?([a-zA-Z0-9_]+)`?\s*\(([\s\S]*?)\)\s*ENGINE\s*=/gi;

    for (const match of sql.matchAll(tableRe)) {
        const tableName = match[1].toLowerCase();
        const body = match[2];
        const columns = new Set();

        for (const rawLine of body.split(/\r?\n/)) {
            const line = rawLine.trim();
            if (!line || line.startsWith('--')) continue;
            if (/^(PRIMARY|UNIQUE|KEY|INDEX|CONSTRAINT|FOREIGN|CHECK|FULLTEXT)\b/i.test(line)) continue;
            const colMatch = line.match(/^`?([a-zA-Z0-9_]+)`?\s+[A-Z]+/i);
            if (colMatch) {
                columns.add(colMatch[1].toLowerCase());
            }
        }
        tables.set(tableName, columns);
    }
    return tables;
}

function camelToSnake(name) {
    return name.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase();
}

function parseJpaEntity(filePath) {
    const src = fs.readFileSync(filePath, 'utf8');
    if (!/@Entity\b/.test(src)) return null;

    const tableMatch = src.match(/@Table\s*\([^)]*?\bname\s*=\s*"([^"]+)"/);
    const classMatch = src.match(/public\s+class\s+([A-Za-z0-9_]+)/);
    const tableName = tableMatch ? tableMatch[1].toLowerCase() : (classMatch ? camelToSnake(classMatch[1]) : null);

    // Collect explicit @Column(name="...") and @JoinColumn(name="...")
    const explicitColumns = [];
    for (const m of src.matchAll(/@(?:Join)?Column\s*\(([^)]*)\)/g)) {
        const nameMatch = m[1].match(/\bname\s*=\s*"([^"]+)"/);
        if (nameMatch) {
            explicitColumns.push(nameMatch[1].toLowerCase());
        }
    }

    // Collect implicit private fields (skip static, @Transient, or fields with explicit @Column(name=...) / @JoinColumn(name=...))
    const implicitColumns = [];
    const lines = src.split(/\r?\n/);
    let pendingAnnotations = [];
    let braceDepth = 0;

    for (const rawLine of lines) {
        const line = rawLine.trim();
        const opens = (line.match(/\{/g) || []).length;
        const closes = (line.match(/\}/g) || []).length;

        if (braceDepth === 1) {
            if (line.startsWith('@')) {
                pendingAnnotations.push(line);
            } else {
                const fieldMatch = line.match(/^private\s+(?!static\b)(?!final\b)[A-Za-z0-9_<>,\s?]+\s+([a-zA-Z0-9_]+)\s*(?:=|;)/);
                if (fieldMatch) {
                    const annText = pendingAnnotations.join(' ');
                    const isTransient = /@Transient\b/.test(annText);
                    const hasExplicitName = /@(?:Join)?Column\s*\([^)]*\bname\s*=/.test(annText);
                    if (!isTransient && !hasExplicitName) {
                        implicitColumns.push(camelToSnake(fieldMatch[1]));
                    }
                    pendingAnnotations = [];
                } else if (line && !line.startsWith('//') && !line.startsWith('/*') && !line.startsWith('*')) {
                    pendingAnnotations = [];
                }
            }
        }
        braceDepth += opens - closes;
    }

    return {
        fileName: path.basename(filePath),
        tableName,
        explicitColumns: [...new Set(explicitColumns)],
        implicitColumns: [...new Set(implicitColumns)],
    };
}

describe('Database <-> JPA Entity Contract', () => {
    const schemaSql = fs.readFileSync(SCHEMA_SQL_PATH, 'utf8');
    const sqlTables = parseSqlSchema(schemaSql);
    const entityFiles = fs.readdirSync(MODEL_DIR)
        .filter((f) => f.endsWith('.java'))
        .map((f) => path.join(MODEL_DIR, f));

    it('parses tables from database/even_qr.sql', () => {
        assert.ok(sqlTables.size >= 6, `Expected at least 6 CREATE TABLE statements, found ${sqlTables.size}`);
    });

    for (const entityFile of entityFiles) {
        const entity = parseJpaEntity(entityFile);
        if (!entity) continue;

        it(`maps @Entity ${entity.fileName} -> table '${entity.tableName}' and all JPA columns in even_qr.sql`, () => {
            assert.ok(entity.tableName, `${entity.fileName} must declare a table name`);
            assert.ok(
                sqlTables.has(entity.tableName),
                `Table '${entity.tableName}' from ${entity.fileName} is missing from database/even_qr.sql`
            );

            const tableCols = sqlTables.get(entity.tableName);
            const missingExplicit = entity.explicitColumns.filter((c) => !tableCols.has(c));
            const missingImplicit = entity.implicitColumns.filter((c) => !tableCols.has(c));

            assert.deepEqual(
                missingExplicit,
                [],
                `${entity.fileName} explicit @Column/@JoinColumn missing in SQL table '${entity.tableName}': ${missingExplicit.join(', ')}`
            );
            assert.deepEqual(
                missingImplicit,
                [],
                `${entity.fileName} implicit field columns missing in SQL table '${entity.tableName}': ${missingImplicit.join(', ')}`
            );
        });
    }
});

describe('Database Seed & Docker Compose Contracts', () => {
    it('database/seed.sql exists, uses idempotent INSERT IGNORE, and has no destructive statements', () => {
        assert.ok(fs.existsSync(SEED_SQL_PATH), 'database/seed.sql must exist');
        const seedSql = fs.readFileSync(SEED_SQL_PATH, 'utf8');
        assert.ok(/INSERT\s+IGNORE\s+INTO/i.test(seedSql), 'database/seed.sql must use idempotent INSERT IGNORE INTO');
        assert.ok(!/\bDROP\s+(?:TABLE|DATABASE)\b/i.test(seedSql), 'database/seed.sql must not contain DROP TABLE/DATABASE');
        assert.ok(!/\bTRUNCATE\s+TABLE\b/i.test(seedSql), 'database/seed.sql must not contain TRUNCATE TABLE');
    });

    it('docker-compose.yml exists and references database/even_qr.sql', () => {
        assert.ok(fs.existsSync(DOCKER_COMPOSE_PATH), 'docker-compose.yml must exist at repo root');
        const compose = fs.readFileSync(DOCKER_COMPOSE_PATH, 'utf8');
        assert.ok(/database\/even_qr\.sql/.test(compose), 'docker-compose.yml must mount/reference database/even_qr.sql');
    });
});
