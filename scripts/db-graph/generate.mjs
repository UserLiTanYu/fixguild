#!/usr/bin/env node
/**
 * Fixguild 数据库 ER 图谱与表关系文档生成器（零外部依赖，Node.js 18+）
 *
 * 运行方式：
 *   node scripts/db-graph/generate.mjs
 *
 * 解析来源：
 *   - docs/sql/schema.sql                      MySQL 8 全量建表 DDL（唯一全量表结构源）
 *   - web/src/main/resources/db/h2-schema.sql  H2 本地/测试 DDL（一致性体检）
 *   - common/account/core Entity & Mapper      Java 实体注解、继承基类与 Mapper 映射
 *   - scripts/db-graph/metadata.json           业务域分组、逻辑外键语义与预设场景
 *
 * 产出文件：
 *   - docs/database/schema-data.json           结构化表/字段/索引/关系/体检数据
 *   - docs/database/README.md                  分域 Mermaid ER 文档、关系清单与体检报告
 *   - docs/database/er-diagram.html            离线零外网依赖交互式 ER 图谱
 */

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, "..", "..");
const META_PATH = path.join(__dirname, "metadata.json");
const TEMPLATE_PATH = path.join(__dirname, "template.html");
const OUT_DIR = path.join(ROOT_DIR, "docs", "database");

const metadata = JSON.parse(fs.readFileSync(META_PATH, "utf8"));

// ---------------------------------------------------------------------------
// 1. Utilities
// ---------------------------------------------------------------------------

function walkJavaFiles(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      walkJavaFiles(full, out);
    } else if (entry.isFile() && entry.name.endsWith(".java")) {
      out.push(full);
    }
  }
  return out;
}

function camelToSnake(name) {
  return String(name || "")
    .replace(/([a-z0-9])([A-Z])/g, "$1_$2")
    .replace(/([A-Z]+)([A-Z][a-z])/g, "$1_$2")
    .toLowerCase();
}

function stripSqlLineComments(sql) {
  const lines = sql.split(/\r?\n/);
  return lines
    .map(line => {
      let inSingle = false;
      let inBacktick = false;
      for (let i = 0; i < line.length; i++) {
        const ch = line[i];
        if (ch === "'" && !inBacktick) {
          if (inSingle && line[i + 1] === "'") {
            i++;
            continue;
          }
          if (line[i - 1] !== "\\") inSingle = !inSingle;
        } else if (ch === "`" && !inSingle) {
          inBacktick = !inBacktick;
        } else if (!inSingle && !inBacktick && ch === "-" && line[i + 1] === "-") {
          return line.slice(0, i);
        }
      }
      return line;
    })
    .join("\n");
}

function splitTopLevelCommas(body) {
  const parts = [];
  let cur = "";
  let depth = 0;
  let inSingle = false;
  let inBacktick = false;

  for (let i = 0; i < body.length; i++) {
    const ch = body[i];
    if (ch === "'" && !inBacktick) {
      cur += ch;
      if (inSingle && body[i + 1] === "'") {
        cur += body[i + 1];
        i++;
        continue;
      }
      if (body[i - 1] !== "\\") inSingle = !inSingle;
      continue;
    }
    if (ch === "`" && !inSingle) {
      inBacktick = !inBacktick;
      cur += ch;
      continue;
    }
    if (!inSingle && !inBacktick) {
      if (ch === "(") depth++;
      else if (ch === ")") depth = Math.max(0, depth - 1);
      else if (ch === "," && depth === 0) {
        if (cur.trim()) parts.push(cur.trim());
        cur = "";
        continue;
      }
    }
    cur += ch;
  }
  if (cur.trim()) parts.push(cur.trim());
  return parts;
}

function extractParenList(str) {
  const m = /\(([^)]+)\)/.exec(str);
  if (!m) return [];
  return m[1]
    .split(",")
    .map(s => s.trim().replace(/^[`"]|[`"]$/g, "").replace(/\s+(ASC|DESC)$/i, "").trim().toLowerCase())
    .filter(Boolean);
}

function findMatchingParen(sql, openIdx) {
  let depth = 0;
  let inSingle = false;
  let inBacktick = false;
  for (let i = openIdx; i < sql.length; i++) {
    const ch = sql[i];
    if (ch === "'" && !inBacktick) {
      if (inSingle && sql[i + 1] === "'") {
        i++;
        continue;
      }
      if (sql[i - 1] !== "\\") inSingle = !inSingle;
      continue;
    }
    if (ch === "`" && !inSingle) {
      inBacktick = !inBacktick;
      continue;
    }
    if (!inSingle && !inBacktick) {
      if (ch === "(") depth++;
      else if (ch === ")") {
        depth--;
        if (depth === 0) return i;
      }
    }
  }
  return -1;
}

function indexToLineNumber(text, idx) {
  let line = 1;
  for (let i = 0; i < idx && i < text.length; i++) {
    if (text[i] === "\n") line++;
  }
  return line;
}

function unescapeSqlString(s) {
  return String(s || "").replace(/''/g, "'").replace(/\\'/g, "'");
}

function formatNow() {
  const d = new Date();
  const pad = n => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function escapeMdCell(s) {
  return String(s || "").replace(/\|/g, "\\|").replace(/\r?\n/g, " ");
}

function toRelPosix(absPath) {
  return path.relative(ROOT_DIR, absPath).replace(/\\/g, "/");
}

// ---------------------------------------------------------------------------
// 2. Parse MySQL DDL (docs/sql/schema.sql)
// ---------------------------------------------------------------------------

function parseColumnDef(def) {
  const clean = def.replace(/\s+/g, " ").trim();
  const nameMatch = /^[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?\s+(.+)$/i.exec(clean);
  if (!nameMatch) return null;

  const name = nameMatch[1].toLowerCase();
  let rest = nameMatch[2].trim();

  // Extract trailing COMMENT '...'
  let comment = "";
  const commentMatch = /\s+COMMENT\s+'((?:[^'\\]|\\.|'')*)'\s*$/i.exec(rest);
  if (commentMatch) {
    comment = unescapeSqlString(commentMatch[1]);
    rest = rest.slice(0, commentMatch.index).trim();
  }

  // Extract SQL type at start of rest (e.g. BIGINT UNSIGNED, VARCHAR(32), DECIMAL(10, 6), CHAR(1), TEXT, JSON, DATETIME, DATE, TIMESTAMP)
  const typeMatch = /^([A-Za-z]+(?:\s*\(\s*\d+(?:\s*,\s*\d+)?\s*\))?(?:\s+UNSIGNED)?)(?=\s|$)/i.exec(rest);
  const rawType = typeMatch ? typeMatch[1].replace(/\s+/g, " ").replace(/\(\s*(\d+)\s*,\s*(\d+)\s*\)/, "($1,$2)").toUpperCase() : "";
  const afterType = typeMatch ? rest.slice(typeMatch[0].length).trim() : rest;

  const notNull = /\bNOT\s+NULL\b/i.test(afterType);
  const autoIncrement = /\bAUTO_INCREMENT\b/i.test(afterType);
  const inlinePrimaryKey = /\bPRIMARY\s+KEY\b/i.test(afterType);
  const onUpdate = /\bON\s+UPDATE\s+CURRENT_TIMESTAMP\b/i.test(afterType) ? "CURRENT_TIMESTAMP" : null;

  let defaultValue = null;
  const defMatch = /\bDEFAULT\s+('(?:[^'\\]|\\.|'')*'|[A-Za-z0-9_.\-+]+)/i.exec(afterType);
  if (defMatch) {
    defaultValue = defMatch[1];
    if (/^NULL$/i.test(defaultValue)) defaultValue = "NULL";
  }

  return {
    name,
    sqlType: rawType,
    notNull,
    autoIncrement,
    inlinePrimaryKey,
    defaultValue,
    onUpdate,
    comment
  };
}

function parseSqlTables(filePath, dialect = "mysql") {
  const raw = fs.readFileSync(filePath, "utf8");
  const stripped = stripSqlLineComments(raw);
  const tables = new Map();

  const createRe = /CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?\s*\(/gi;
  let m;
  while ((m = createRe.exec(stripped)) !== null) {
    const tableName = m[1].toLowerCase();
    const openIdx = m.index + m[0].length - 1;
    const closeIdx = findMatchingParen(stripped, openIdx);
    if (closeIdx === -1) continue;

    // Locate semicolon ending the CREATE TABLE statement
    let semiIdx = stripped.indexOf(";", closeIdx);
    if (semiIdx === -1) semiIdx = stripped.length;

    const body = stripped.slice(openIdx + 1, closeIdx);
    const tail = stripped.slice(closeIdx + 1, semiIdx);

    const tableCommentMatch = /\bCOMMENT\s*=?\s*'((?:[^'\\]|\\.|'')*)'/i.exec(tail);
    const tableComment = tableCommentMatch ? unescapeSqlString(tableCommentMatch[1]) : "";

    const rawLineStart = indexToLineNumber(stripped, m.index);
    const rawLineEnd = indexToLineNumber(stripped, semiIdx);

    const entries = splitTopLevelCommas(body);
    const columns = [];
    const primaryKey = [];
    const indexes = [];

    for (const entry of entries) {
      const trimmed = entry.trim();
      if (/^PRIMARY\s+KEY\b/i.test(trimmed)) {
        primaryKey.push(...extractParenList(trimmed));
      } else if (/^UNIQUE\s+(?:KEY|INDEX)\b/i.test(trimmed)) {
        const idxNameMatch = /^UNIQUE\s+(?:KEY|INDEX)\s+[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?/i.exec(trimmed);
        indexes.push({
          name: idxNameMatch ? idxNameMatch[1] : "(unnamed_unique)",
          unique: true,
          columns: extractParenList(trimmed)
        });
      } else if (/^(?:KEY|INDEX)\b/i.test(trimmed)) {
        const idxNameMatch = /^(?:KEY|INDEX)\s+[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?/i.exec(trimmed);
        indexes.push({
          name: idxNameMatch ? idxNameMatch[1] : "(unnamed_index)",
          unique: false,
          columns: extractParenList(trimmed)
        });
      } else if (/^(?:CONSTRAINT|FOREIGN\s+KEY|CHECK)\b/i.test(trimmed)) {
        // Ignore constraint clauses if present
      } else {
        const col = parseColumnDef(trimmed);
        if (col) {
          if (col.inlinePrimaryKey) primaryKey.push(col.name);
          columns.push(col);
        }
      }
    }

    tables.set(tableName, {
      name: tableName,
      dialect,
      comment: tableComment,
      lineStart: rawLineStart,
      lineEnd: rawLineEnd,
      columns,
      primaryKey: [...new Set(primaryKey)],
      indexes
    });
  }

  // Standalone CREATE [UNIQUE] INDEX statements (used by H2 schema)
  const indexRe = /CREATE\s+(UNIQUE\s+)?INDEX\s+(?:IF\s+NOT\s+EXISTS\s+)?[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?\s+ON\s+[`"]?([A-Za-z_][A-Za-z0-9_]*)[`"]?\s*\(([^)]+)\)/gi;
  let im;
  while ((im = indexRe.exec(stripped)) !== null) {
    const unique = Boolean(im[1]);
    const idxName = im[2];
    const tableName = im[3].toLowerCase();
    const cols = im[4]
      .split(",")
      .map(s => s.trim().replace(/^[`"]|[`"]$/g, "").replace(/\s+(ASC|DESC)$/i, "").trim().toLowerCase())
      .filter(Boolean);
    const tbl = tables.get(tableName);
    if (tbl) {
      tbl.indexes.push({ name: idxName, unique, columns: cols });
    }
  }

  return tables;
}

// ---------------------------------------------------------------------------
// 3. Scan Java Entities & Mappers
// ---------------------------------------------------------------------------

function extractJavadocSummary(src, classStartIdx) {
  const before = src.slice(0, classStartIdx);
  const blocks = [...before.matchAll(/\/\*\*[\s\S]*?\*\//g)];
  if (!blocks.length) return "";
  const last = blocks[blocks.length - 1];
  const between = before.slice(last.index + last[0].length);
  if (/;/.test(between)) return "";
  const lines = last[0]
    .replace(/^\/\*\*/, "")
    .replace(/\*\/$/, "")
    .split(/\r?\n/)
    .map(l => l.replace(/^\s*\*\s?/, "").trim())
    .filter(l => l && !l.startsWith("@"));
  if (!lines.length) return "";
  return lines[0]
    .replace(/<[^>]+>/g, "")
    .replace(/\{@link\s+([^}]+)\}/g, "$1")
    .replace(/[。.]$/, "")
    .trim();
}

function parseJavaEntityFile(filePath, moduleName) {
  const src = fs.readFileSync(filePath, "utf8");
  const pkgMatch = /^\s*package\s+([A-Za-z0-9_.]+)\s*;/m.exec(src);
  const pkg = pkgMatch ? pkgMatch[1] : "";

  const classMatch = /(?:^|\n)\s*public\s+(?:abstract\s+)?class\s+([A-Za-z_][A-Za-z0-9_]*)(?:\s+extends\s+([A-Za-z_][A-Za-z0-9_]*))?/m.exec(src);
  if (!classMatch) return null;

  const className = classMatch[1];
  const superClass = classMatch[2] || null;
  const tableMatch = /@Table\s*\(\s*(?:value\s*=\s*)?"([^"]+)"/.exec(src);
  const tableName = tableMatch ? tableMatch[1].toLowerCase() : null;
  const summary = extractJavadocSummary(src, classMatch.index);

  // Extract class body to parse fields & field annotations
  const braceIdx = src.indexOf("{", classMatch.index);
  const body = braceIdx !== -1 ? src.slice(braceIdx + 1) : "";

  // Parse field declarations preceded by optional annotations
  const fields = [];
  const lines = body.split(/\r?\n/);
  let pendingAnnotations = [];
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith("//") || line.startsWith("/*") || line.startsWith("*")) continue;
    if (line.startsWith("@")) {
      pendingAnnotations.push(line);
      continue;
    }
    // Skip static/final constants (e.g. serialVersionUID)
    if (/^private\s+(?:static|final)\b/.test(line)) {
      pendingAnnotations = [];
      continue;
    }
    const fieldMatch = /^private\s+([A-Za-z0-9_<>, ?.\[\]]+?)\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?:=.*)?;/.exec(line);
    if (fieldMatch) {
      const javaType = fieldMatch[1].trim();
      const fieldName = fieldMatch[2].trim();
      const annText = pendingAnnotations.join(" ");
      const colValMatch = /@Column\s*\([^)]*\bvalue\s*=\s*"([^"]+)"/.exec(annText);
      const isTenantId = /@Column\s*\([^)]*\btenantId\s*=\s*true\b/.test(annText);
      const isLogicDelete = /@Column\s*\([^)]*\bisLogicDelete\s*=\s*true\b/.test(annText);
      const isVersion = /@Column\s*\([^)]*\bversion\s*=\s*true\b/.test(annText);
      const isIgnored = /@Column\s*\([^)]*\bignore\s*=\s*true\b/.test(annText);
      const isId = /@Id\b/.test(annText);

      if (!isIgnored) {
        fields.push({
          fieldName,
          columnName: colValMatch ? colValMatch[1].toLowerCase() : camelToSnake(fieldName),
          javaType,
          isId,
          isTenantId,
          isLogicDelete,
          isVersion
        });
      }
      pendingAnnotations = [];
      continue;
    }
    // Reset annotations if we hit a method or other block
    if (/^(?:public|protected)\b/.test(line) || line === "}") {
      pendingAnnotations = [];
    }
  }

  return {
    className,
    fqcn: pkg ? `${pkg}.${className}` : className,
    module: moduleName,
    relPath: toRelPosix(filePath),
    tableName,
    superClass,
    summary,
    declaredFields: fields
  };
}

function scanJavaEntitiesAndMappers() {
  const modules = ["common", "account", "core", "web"];
  const entityByClass = new Map();
  const entityByTable = new Map();
  const mapperByEntityClass = new Map();

  for (const mod of modules) {
    const srcDir = path.join(ROOT_DIR, mod, "src", "main", "java");
    for (const file of walkJavaFiles(srcDir)) {
      const base = path.basename(file);
      if (base === "BaseEntity.java" || base === "TenantEntity.java" || base.endsWith("Entity.java")) {
        const parsed = parseJavaEntityFile(file, mod);
        if (parsed) {
          entityByClass.set(parsed.className, parsed);
          if (parsed.tableName) {
            entityByTable.set(parsed.tableName, parsed);
          }
        }
      } else if (base.endsWith("Mapper.java")) {
        const src = fs.readFileSync(file, "utf8");
        const pkgMatch = /^\s*package\s+([A-Za-z0-9_.]+)\s*;/m.exec(src);
        const mMatch = /public\s+interface\s+([A-Za-z_][A-Za-z0-9_]*)\s+extends\s+BaseMapper<([A-Za-z_][A-Za-z0-9_]*)>/.exec(src);
        if (mMatch) {
          mapperByEntityClass.set(mMatch[2], {
            className: mMatch[1],
            fqcn: pkgMatch ? `${pkgMatch[1]}.${mMatch[1]}` : mMatch[1],
            module: mod,
            relPath: toRelPosix(file)
          });
        }
      }
    }
  }

  // Resolve inherited fields along superClass chain
  for (const entity of entityByTable.values()) {
    const chain = [];
    let cur = entity;
    const seen = new Set();
    while (cur && !seen.has(cur.className)) {
      seen.add(cur.className);
      chain.unshift(cur);
      cur = cur.superClass ? entityByClass.get(cur.superClass) : null;
    }

    const effectiveMap = new Map();
    for (const cls of chain) {
      for (const f of cls.declaredFields) {
        effectiveMap.set(f.columnName, { ...f, definedIn: cls.className });
      }
    }

    entity.effectiveFields = [...effectiveMap.values()];
    entity.extendsTenantEntity = chain.some(c => c.className === "TenantEntity");
    entity.extendsBaseEntity = chain.some(c => c.className === "BaseEntity");
    entity.hasTenantIdAnnotation = entity.effectiveFields.some(f => f.isTenantId);
    entity.hasLogicDeleteAnnotation = entity.effectiveFields.some(f => f.isLogicDelete);
    entity.hasVersionAnnotation = entity.effectiveFields.some(f => f.isVersion);
    entity.mapper = mapperByEntityClass.get(entity.className) || null;
  }

  return { entityByTable };
}

// ---------------------------------------------------------------------------
// 4. Build Unified Schema Graph & Consistency Report
// ---------------------------------------------------------------------------

function extractZhLabel(tableName, colName, comment) {
  const tableColOverrides = {
    "sys_login_log.status": "登录状态",
    "sys_operate_log.status": "操作状态",
    "technician.status": "接单状态",
    "technician.user_id": "关联用户ID",
    "equipment.status": "设备状态",
    "work_order_dispatch.status": "派工状态",
    "work_order_command.status": "执行状态",
    "mq_consume_log.status": "消费状态",
    "msg_fail.status": "重试状态",
    "export_task.status": "导出状态",
    "sys_notification.type": "通知类型"
  };
  const specificKey = `${tableName}.${colName}`;
  if (tableColOverrides[specificKey]) return tableColOverrides[specificKey];

  const colOverrides = {
    client_code: "端类型",
    menu_type: "菜单类型",
    config_type: "配置类型",
    priority: "优先级",
    source: "工单来源",
    operator_type: "操作人类型",
    file_type: "文件类型",
    uploader_type: "上传人类型",
    dispatch_type: "派工方式",
    evaluator_type: "评价人类型",
    read_status: "阅读状态",
    ip: "IP地址",
    user_agent: "客户端UA",
    topic: "消息主题",
    tag: "消息标签",
    password: "登录密码"
  };
  if (colOverrides[colName]) return colOverrides[colName];

  let text = String(comment || "").trim();
  if (!text) return "";
  // Take concise phrase before colon or comma explanations
  const beforeDelim = text.split(/[：:，,]/)[0].trim();
  if (beforeDelim) text = beforeDelim;
  // Strip parenthetical qualifiers like （SM4） / （冗余） / （字节） when prefix exists
  const strippedParen = text.replace(/[（(][^）)]*[）)]/g, "").trim();
  if (strippedParen) text = strippedParen;
  return text;
}

function normalizeIndexSig(idx) {
  return `${idx.unique ? "UK" : "IDX"}:${idx.columns.join(",")}`;
}

function buildSchemaData() {
  const mysqlPath = path.join(ROOT_DIR, metadata.schemaSqlPath);
  const h2Path = path.join(ROOT_DIR, metadata.h2SchemaSqlPath);

  const mysqlTables = parseSqlTables(mysqlPath, "mysql");
  const h2Tables = parseSqlTables(h2Path, "h2");
  const { entityByTable } = scanJavaEntitiesAndMappers();

  const auditSet = new Set(metadata.auditColumns || []);
  const domainMap = new Map(metadata.domains.map(d => [d.id, d]));

  // Validate relations against MySQL schema first
  const validatedRelations = [];
  for (const rel of metadata.relations) {
    const srcTbl = mysqlTables.get(rel.sourceTable);
    const tgtTbl = mysqlTables.get(rel.targetTable);
    if (!srcTbl) throw new Error(`metadata.json 关系 ${rel.id} 引用了不存在的源表: ${rel.sourceTable}`);
    if (!tgtTbl) throw new Error(`metadata.json 关系 ${rel.id} 引用了不存在的目标表: ${rel.targetTable}`);
    if (!srcTbl.columns.some(c => c.name === rel.sourceColumn)) {
      throw new Error(`metadata.json 关系 ${rel.id} 引用了不存在的源列: ${rel.sourceTable}.${rel.sourceColumn}`);
    }
    if (!tgtTbl.columns.some(c => c.name === rel.targetColumn)) {
      throw new Error(`metadata.json 关系 ${rel.id} 引用了不存在的目标列: ${rel.targetTable}.${rel.targetColumn}`);
    }
    validatedRelations.push({ ...rel, autoGenerated: false });
  }

  // Auto-generate tenant_id -> sys_tenant.tenant_code edges
  const tenantRelations = [];
  for (const [tableName, tbl] of mysqlTables.entries()) {
    if (tableName === "sys_tenant") continue;
    const tenantCol = tbl.columns.find(c => c.name === "tenant_id");
    if (!tenantCol) continue;
    tenantRelations.push({
      id: `rel-tenant-${tableName}`,
      kind: "tenant",
      sourceTable: "sys_tenant",
      sourceColumn: "tenant_code",
      targetTable: tableName,
      targetColumn: "tenant_id",
      cardinality: tenantCol.notNull ? "1:0..N" : "0..1:0..N",
      label: "多租户归属",
      detail: tenantCol.notNull
        ? `多租户隔离列：${tableName}.tenant_id 存 sys_tenant.tenant_code（平台数据为 '0'）`
        : `可选租户归属列：${tableName}.tenant_id 可为空（支持平台级或跨租户消息）`,
      autoGenerated: true
    });
  }

  const allRelations = [...validatedRelations, ...tenantRelations];

  // Build quick lookup of column relations (excluding tenant for FK badge distinction)
  const fkTargetsByCol = new Map();
  const referencedByCol = new Map();
  for (const rel of allRelations) {
    const tKey = `${rel.targetTable}.${rel.targetColumn}`;
    const sKey = `${rel.sourceTable}.${rel.sourceColumn}`;
    if (!fkTargetsByCol.has(tKey)) fkTargetsByCol.set(tKey, []);
    fkTargetsByCol.get(tKey).push({
      relationId: rel.id,
      kind: rel.kind,
      table: rel.sourceTable,
      column: rel.sourceColumn,
      label: rel.label
    });
    if (!referencedByCol.has(sKey)) referencedByCol.set(sKey, []);
    referencedByCol.get(sKey).push({
      relationId: rel.id,
      kind: rel.kind,
      table: rel.targetTable,
      column: rel.targetColumn,
      label: rel.label
    });
  }

  // Build enriched table list
  const tables = [];
  let orderIndex = 0;

  for (const [tableName, mysqlTbl] of mysqlTables.entries()) {
    orderIndex++;
    const metaTbl = metadata.tables[tableName] || {
      domain: "platform-sys",
      stage: "TBD",
      phase: "P1",
      module: "common",
      grid: { col: 0, row: 0 },
      role: mysqlTbl.comment || tableName,
      keyColumns: [],
      notes: []
    };

    const h2Tbl = h2Tables.get(tableName) || null;
    const entity = entityByTable.get(tableName) || null;
    const implemented = Boolean(h2Tbl && entity);

    const pkSet = new Set(mysqlTbl.primaryKey);
    const singleUkSet = new Set();
    const compositeUkSet = new Set();
    const indexedColSet = new Set();

    for (const idx of mysqlTbl.indexes) {
      for (const c of idx.columns) indexedColSet.add(c);
      if (idx.unique) {
        if (idx.columns.length === 1) singleUkSet.add(idx.columns[0]);
        else idx.columns.forEach(c => compositeUkSet.add(c));
      }
    }

    const keyColSet = new Set(metaTbl.keyColumns || []);
    const hasTenantCol = mysqlTbl.columns.some(c => c.name === "tenant_id");
    const tenantColDef = mysqlTbl.columns.find(c => c.name === "tenant_id") || null;
    const hasLogicDelete = mysqlTbl.columns.some(c => c.name === "is_delete");
    const hasDeleteSeq = mysqlTbl.columns.some(c => c.name === "delete_seq");
    const hasVersion = mysqlTbl.columns.some(c => c.name === "version");
    const hasUid = mysqlTbl.columns.some(c => c.name === "uid");

    // Determine multi-tenant isolation classification
    let tenantIsolation = "global";
    let tenantIsolationLabel = "全局共享表";
    if (hasTenantCol) {
      if (entity) {
        if (entity.hasTenantIdAnnotation || entity.extendsTenantEntity) {
          tenantIsolation = "auto";
          tenantIsolationLabel = "MyBatis-Flex 自动隔离";
        } else {
          tenantIsolation = "manual";
          tenantIsolationLabel = "显式写入 tenant_id（无自动拦截）";
        }
      } else if (tenantColDef && !tenantColDef.notNull) {
        tenantIsolation = "planned_nullable";
        tenantIsolationLabel = "规划·可空租户归属";
      } else {
        tenantIsolation = "planned_tenant";
        tenantIsolationLabel = "规划·租户隔离";
      }
    }

    const enrichedColumns = mysqlTbl.columns.map(col => {
      const colKey = `${tableName}.${col.name}`;
      const fks = (fkTargetsByCol.get(colKey) || []).filter(r => r.kind === "core" || r.kind === "cross");
      const softRefs = (fkTargetsByCol.get(colKey) || []).filter(r => r.kind === "soft");
      const allFks = fkTargetsByCol.get(colKey) || [];
      const refs = (referencedByCol.get(colKey) || []).filter(r => r.kind !== "tenant");

      const isPk = pkSet.has(col.name);
      const isUk = singleUkSet.has(col.name);
      const isCompositeUk = compositeUkSet.has(col.name);
      const isFk = fks.length > 0;
      const isSoftRef = softRefs.length > 0;
      const isTenant = col.name === "tenant_id";
      const isAudit = auditSet.has(col.name);
      const isLogicDeleteCol = col.name === "is_delete";
      const isDeleteSeqCol = col.name === "delete_seq";
      const isVersionCol = col.name === "version";
      const isSensitive = /_cipher$|_hash$/.test(col.name) || col.name === "password" || /SM4|密文/.test(col.comment);
      const isRedundant = /冗余/.test(col.comment);
      const isKey =
        keyColSet.size > 0
          ? keyColSet.has(col.name) || isPk || isFk
          : isPk || isUk || isFk || isTenant || isVersionCol || !isAudit;

      const entityField = entity ? entity.effectiveFields.find(f => f.columnName === col.name) || null : null;
      const zhLabel = extractZhLabel(tableName, col.name, col.comment);

      return {
        name: col.name,
        zhLabel,
        sqlType: col.sqlType,
        notNull: col.notNull,
        autoIncrement: col.autoIncrement,
        defaultValue: col.defaultValue,
        onUpdate: col.onUpdate,
        comment: col.comment,
        isPk,
        isUk,
        isCompositeUk,
        isIndexed: indexedColSet.has(col.name),
        isFk,
        isSoftRef,
        isTenant,
        isAudit,
        isLogicDelete: isLogicDeleteCol,
        isDeleteSeq: isDeleteSeqCol,
        isVersion: isVersionCol,
        isSensitive,
        isRedundant,
        isKey,
        javaField: entityField ? entityField.fieldName : null,
        javaType: entityField ? entityField.javaType : null,
        fkTargets: allFks,
        referencedBy: refs
      };
    });

    // Consistency checks: MySQL vs H2 vs Java Entity
    const mysqlColNames = new Set(mysqlTbl.columns.map(c => c.name));
    const issues = [];
    const infos = [];

    let missingInH2 = [];
    let extraInH2 = [];
    let missingIndexesInH2 = [];
    let extraIndexesInH2 = [];
    let missingInEntity = [];
    let extraInEntity = [];

    if (h2Tbl) {
      const h2ColNames = new Set(h2Tbl.columns.map(c => c.name));
      missingInH2 = [...mysqlColNames].filter(c => !h2ColNames.has(c));
      extraInH2 = [...h2ColNames].filter(c => !mysqlColNames.has(c));

      if (missingInH2.length) {
        issues.push({ level: "warn", scope: "H2 字段", msg: `h2-schema.sql 缺少字段：${missingInH2.join(", ")}` });
      }
      if (extraInH2.length) {
        issues.push({ level: "warn", scope: "H2 字段", msg: `h2-schema.sql 多出字段：${extraInH2.join(", ")}` });
      }

      const mysqlIdxMap = new Map(mysqlTbl.indexes.map(i => [normalizeIndexSig(i), i]));
      const h2IdxMap = new Map(h2Tbl.indexes.map(i => [normalizeIndexSig(i), i]));

      for (const [sig, idx] of mysqlIdxMap.entries()) {
        if (!h2IdxMap.has(sig)) {
          missingIndexesInH2.push(`${idx.name} (${idx.columns.join(", ")})`);
        }
      }
      for (const [sig, idx] of h2IdxMap.entries()) {
        if (!mysqlIdxMap.has(sig)) {
          extraIndexesInH2.push(`${idx.name} (${idx.columns.join(", ")})`);
        }
      }
      if (missingIndexesInH2.length) {
        issues.push({ level: "warn", scope: "H2 索引", msg: `h2-schema.sql 缺少索引：${missingIndexesInH2.join("；")}` });
      }
      if (extraIndexesInH2.length) {
        issues.push({ level: "warn", scope: "H2 索引", msg: `h2-schema.sql 多出索引：${extraIndexesInH2.join("；")}` });
      }
    }

    if (entity) {
      const entityColNames = new Set(entity.effectiveFields.map(f => f.columnName));
      missingInEntity = [...mysqlColNames].filter(c => !entityColNames.has(c));
      extraInEntity = [...entityColNames].filter(c => !mysqlColNames.has(c));

      if (missingInEntity.length) {
        issues.push({ level: "warn", scope: "Entity 字段", msg: `${entity.className} 缺少字段映射：${missingInEntity.join(", ")}` });
      }
      if (extraInEntity.length) {
        issues.push({ level: "warn", scope: "Entity 字段", msg: `${entity.className} 多出字段映射：${extraInEntity.join(", ")}` });
      }

      if (hasTenantCol && !entity.hasTenantIdAnnotation && !entity.extendsTenantEntity) {
        infos.push(`${entity.className} 含 tenant_id 但未启用 @Column(tenantId=true)，需业务层显式传参/过滤`);
      }
      if (hasVersion && !entity.hasVersionAnnotation) {
        infos.push(`${entity.className} 含 version 字段（当前通过显式 SQL CAS 更新，未标注 @Column(version=true)）`);
      }
    }

    if (Boolean(h2Tbl) !== Boolean(entity)) {
      issues.push({
        level: "warn",
        scope: "产物对齐",
        msg: h2Tbl ? "已在 h2-schema.sql 建表但尚未创建 Java Entity" : "已创建 Java Entity 但尚未加入 h2-schema.sql"
      });
    }

    const consistencyStatus = !implemented ? "planned" : issues.length > 0 ? "drift" : "aligned";

    const domainObj = domainMap.get(metaTbl.domain);

    tables.push({
      id: tableName,
      order: orderIndex,
      name: tableName,
      comment: mysqlTbl.comment || tableName,
      domain: metaTbl.domain,
      domainLabel: domainObj ? domainObj.label : metaTbl.domain,
      stage: metaTbl.stage,
      phase: metaTbl.phase,
      module: entity ? entity.module : metaTbl.module,
      implemented,
      role: metaTbl.role,
      notes: metaTbl.notes || [],
      grid: metaTbl.grid || { col: 0, row: 0 },
      schemaLines: { start: mysqlTbl.lineStart, end: mysqlTbl.lineEnd },
      h2Lines: h2Tbl ? { start: h2Tbl.lineStart, end: h2Tbl.lineEnd } : null,
      entity: entity
        ? {
            className: entity.className,
            fqcn: entity.fqcn,
            relPath: entity.relPath,
            superClass: entity.superClass,
            extendsBaseEntity: entity.extendsBaseEntity,
            extendsTenantEntity: entity.extendsTenantEntity,
            hasTenantIdAnnotation: entity.hasTenantIdAnnotation,
            hasLogicDeleteAnnotation: entity.hasLogicDeleteAnnotation,
            mapper: entity.mapper
          }
        : null,
      features: {
        hasTenantCol,
        tenantNullable: Boolean(tenantColDef && !tenantColDef.notNull),
        tenantIsolation,
        tenantIsolationLabel,
        hasLogicDelete,
        hasDeleteSeq,
        hasVersion,
        hasUid,
        hasEncryptedCols: enrichedColumns.some(c => c.isSensitive),
        hasRedundantCols: enrichedColumns.some(c => c.isRedundant)
      },
      primaryKey: mysqlTbl.primaryKey,
      indexes: mysqlTbl.indexes,
      columns: enrichedColumns,
      columnCount: enrichedColumns.length,
      keyColumnCount: enrichedColumns.filter(c => c.isKey).length,
      auditColumnCount: enrichedColumns.filter(c => c.isAudit).length,
      consistency: {
        status: consistencyStatus,
        inMysql: true,
        inH2: Boolean(h2Tbl),
        hasEntity: Boolean(entity),
        hasMapper: Boolean(entity && entity.mapper),
        missingInH2,
        extraInH2,
        missingIndexesInH2,
        extraIndexesInH2,
        missingInEntity,
        extraInEntity,
        issues,
        infos
      }
    });
  }

  // Validate scenarios reference only valid tables
  const tableIdSet = new Set(tables.map(t => t.id));
  for (const sc of metadata.scenarios) {
    if (Array.isArray(sc.tables)) {
      for (const tid of sc.tables) {
        if (!tableIdSet.has(tid)) {
          throw new Error(`metadata.json 场景 ${sc.id} 引用了不存在的表: ${tid}`);
        }
      }
    }
  }

  // Global stats
  const domainCounts = {};
  const tenantIsolationCounts = { global: 0, auto: 0, manual: 0, planned_tenant: 0, planned_nullable: 0 };
  const consistencyCounts = { aligned: 0, drift: 0, planned: 0 };
  let totalColumns = 0;
  let totalIndexes = 0;

  for (const t of tables) {
    domainCounts[t.domain] = (domainCounts[t.domain] || 0) + 1;
    tenantIsolationCounts[t.features.tenantIsolation] = (tenantIsolationCounts[t.features.tenantIsolation] || 0) + 1;
    consistencyCounts[t.consistency.status] = (consistencyCounts[t.consistency.status] || 0) + 1;
    totalColumns += t.columnCount;
    totalIndexes += t.indexes.length;
  }

  const edgeKindCounts = { core: 0, cross: 0, soft: 0, tenant: 0 };
  for (const r of allRelations) {
    edgeKindCounts[r.kind] = (edgeKindCounts[r.kind] || 0) + 1;
  }

  return {
    meta: {
      projectName: metadata.projectName,
      projectDesc: metadata.projectDesc,
      generatedAt: formatNow(),
      schemaSqlPath: metadata.schemaSqlPath,
      h2SchemaSqlPath: metadata.h2SchemaSqlPath,
      totalTables: tables.length,
      implementedTables: tables.filter(t => t.implemented).length,
      plannedTables: tables.filter(t => !t.implemented).length,
      totalColumns,
      totalIndexes,
      totalRelations: allRelations.length,
      edgeKindCounts,
      domainCounts,
      tenantIsolationCounts,
      consistencyCounts
    },
    domains: metadata.domains,
    scenarios: metadata.scenarios,
    tables,
    relations: allRelations
  };
}

// ---------------------------------------------------------------------------
// 5. Generate Markdown Documentation (docs/database/README.md)
// ---------------------------------------------------------------------------

function mermaidType(sqlType) {
  const base = String(sqlType || "string")
    .toLowerCase()
    .replace(/\s+unsigned/g, "")
    .replace(/\([^)]*\)/g, "")
    .trim();
  return base || "string";
}

function mermaidCardinality(card) {
  switch (card) {
    case "1:0..1":
      return "||--o|";
    case "1:1":
      return "||--||";
    case "0..1:0..N":
      return "|o--o{";
    case "0..N:1":
      return "}o--||";
    case "0..N:0..1":
      return "}o--o|";
    case "1:0..N":
    default:
      return "||--o{";
  }
}

function mermaidSafeLabel(s) {
  return String(s || "").replace(/"/g, "'").replace(/\r?\n/g, " ");
}

function renderMermaidTableBlock(t) {
  const lines = [];
  lines.push(`    ${t.name} {`);
  const cols = t.columns.filter(c => c.isKey);
  for (const c of cols) {
    const keyTags = [];
    if (c.isPk) keyTags.push("PK");
    if (c.isFk) keyTags.push("FK");
    else if (c.isUk) keyTags.push("UK");
    const keyStr = keyTags.length ? ` ${keyTags.join(",")}` : "";
    const note = mermaidSafeLabel(c.comment || "");
    lines.push(`        ${mermaidType(c.sqlType)} ${c.name}${keyStr}${note ? ` "${note}"` : ""}`);
  }
  lines.push("    }");
  return lines;
}

function generateMarkdown(data) {
  const { meta, domains, tables, relations } = data;
  const tableMap = new Map(tables.map(t => [t.id, t]));
  const lines = [];

  lines.push(`# ${meta.projectName} · 数据库 ER 图谱与表关系全景`);
  lines.push("");
  lines.push(
    `> 自动生成时间：\`${meta.generatedAt}\` · 覆盖 **${meta.totalTables} 张表（已落地 M1–M3：${meta.implementedTables} 张 / 规划 M4–M7：${meta.plannedTables} 张） / ${meta.totalColumns} 个字段 / ${meta.totalIndexes} 个索引 / ${meta.edgeKindCounts.core + meta.edgeKindCounts.cross + meta.edgeKindCounts.soft} 条业务与协同关联 + ${meta.edgeKindCounts.tenant} 条租户归属**。`
  );
  lines.push(">");
  lines.push(
    "> 💡 **交互式探索**：在浏览器直接打开离线 ER 图谱 **[er-diagram.html](er-diagram.html)**，支持 6 大业务场景一键聚焦、关键/全量字段切换、点击表高亮上下游与关联列、表/字段/Entity 搜索、自由拖拽以及 DDL/H2/Entity 一致性体检。"
  );
  lines.push(">");
  lines.push(
    "> 🔗 **配套架构图谱**：查看代码模块、请求链路与类调用关系，请前往 **[架构与依赖图谱](../architecture/README.md)**（[dependency-graph.html](../architecture/dependency-graph.html)）。"
  );
  lines.push(">");
  lines.push("> 🔄 **随迭代一键刷新**：修改 `docs/sql/schema.sql`、`h2-schema.sql` 或 Java Entity 后，在仓库根目录执行：");
  lines.push("> ```powershell");
  lines.push("> node scripts/db-graph/generate.mjs");
  lines.push("> ```");
  lines.push("");

  // Section 0: Overview
  lines.push("## 0. 数据库规模与统一设计约定");
  lines.push("");
  lines.push("| 维度 | 统计 / 约定说明 |");
  lines.push("|---|---|");
  lines.push(`| **全量表规模** | **${meta.totalTables} 张表**（已落地 H2 + Java Entity **${meta.implementedTables} 张**，M4–M7 DDL 规划 **${meta.plannedTables} 张**） |`);
  lines.push(
    `| **多租户模型** | 全局共享表 **${meta.tenantIsolationCounts.global} 张**（无 \`tenant_id\`）；业务租户表 **${meta.totalTables - meta.tenantIsolationCounts.global} 张**（\`tenant_id\` 存 \`sys_tenant.tenant_code\`，平台数据统一 \`'0'\`） |`
  );
  lines.push("| **主键与对外 ID** | 内部关联统一用自增 `id (BIGINT UNSIGNED)`；对外接口统一暴露 `uid (VARCHAR(32))` 或 `order_no`，不暴露自增主键 |");
  lines.push("| **关联约束策略** | **不使用数据库物理外键**，全部逻辑外键由应用层事务、业务校验与多租户上下文保证 |");
  lines.push("| **删除与唯一键释放** | 主业务表统一 `is_delete = 0/1` 逻辑删除；`sys_user` / `sys_role` 引入 `delete_seq`（删除时置为 `id`）释放唯一编码；日志/关联/幂等表物理删除或仅追加 |");
  lines.push("| **安全与并发控制** | 手机号/身份证采用 `*_cipher`（SM4 密文）+ `*_hash`（等值检索哈希）双列；`work_order` 含乐观锁 `version` 与高频查询冗余快照名 |");
  lines.push(
    `| **一致性体检现状** | 已对齐 **${meta.consistencyCounts.aligned} 张** · 存在差异提醒 **${meta.consistencyCounts.drift} 张** · 规划待开发 **${meta.consistencyCounts.planned} 张**（详见 [§5 一致性体检](#5-mysql-ddl--h2-ddl--java-entity-一致性体检报告)） |`
  );
  lines.push("");

  // Section 1: Cross-domain core backbone ER
  lines.push("---");
  lines.push("");
  lines.push("## 1. 核心业务主干 ER 全景（跨域总览）");
  lines.push("");
  lines.push(
    "> 为避免 22 条 `tenant_id` 连线形成蜘蛛网，下图展示**核心业务主外键关系**（`core` 实线 + 关键跨模块引用），完整 26 表交互视图请打开 [er-diagram.html](er-diagram.html)。"
  );
  lines.push("");
  lines.push("```mermaid");
  lines.push("erDiagram");
  const backboneRels = relations.filter(r => r.kind === "core");
  for (const r of backboneRels) {
    const lineOp = mermaidCardinality(r.cardinality);
    const label = mermaidSafeLabel(`${r.label} (${r.sourceColumn}->${r.targetColumn})`);
    lines.push(`    ${r.sourceTable} ${lineOp} ${r.targetTable} : "${label}"`);
  }
  lines.push("```");
  lines.push("");

  // Section 2: Per-domain ER + table index
  lines.push("---");
  lines.push("");
  lines.push("## 2. 分业务域详细 ER 图与表清册");
  lines.push("");

  const orderedDomains = domains.slice().sort((a, b) => a.order - b.order);
  for (const dom of orderedDomains) {
    const domTables = tables.filter(t => t.domain === dom.id);
    const domTableSet = new Set(domTables.map(t => t.id));
    const implCount = domTables.filter(t => t.implemented).length;

    lines.push(`### ${dom.label}（${domTables.length} 张表 · 已落地 ${implCount} 张）`);
    lines.push("");
    lines.push(`> ${dom.desc}`);
    lines.push("");

    // Domain Mermaid ER (tables + intra-domain edges + direct boundary cross edges)
    const domRels = relations.filter(
      r =>
        r.kind !== "tenant" &&
        ((domTableSet.has(r.sourceTable) && domTableSet.has(r.targetTable)) ||
          (r.kind === "core" && (domTableSet.has(r.sourceTable) || domTableSet.has(r.targetTable))))
    );

    lines.push("```mermaid");
    lines.push("erDiagram");
    for (const t of domTables) {
      lines.push(...renderMermaidTableBlock(t));
    }
    for (const r of domRels) {
      const opStr =
        r.kind === "core"
          ? mermaidCardinality(r.cardinality)
          : r.cardinality === "1:0..1"
            ? "||..o|"
            : r.cardinality === "0..1:0..N"
              ? "|o..o{"
              : r.cardinality === "0..N:1"
                ? "}o..||"
                : "||..o{";
      lines.push(
        `    ${r.sourceTable} ${opStr} ${r.targetTable} : "${mermaidSafeLabel(`${r.label} [${r.targetColumn}]`)}"`
      );
    }
    lines.push("```");
    lines.push("");

    // Domain Table Catalog
    lines.push("| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |");
    lines.push("|---|---|---|---|---|---:|---|---|");
    for (const t of domTables) {
      const ddlLink = `[${t.name}](../sql/schema.sql#L${t.schemaLines.start}-L${t.schemaLines.end})`;
      const statusBadge = t.implemented ? "✅ 已落地" : "⬜ 规划中";
      const entityCell = t.entity
        ? `[${t.entity.className}](../../${t.entity.relPath})`
        : "—";
      lines.push(
        `| ${ddlLink} | ${escapeMdCell(t.comment)} | \`${t.stage}\` (${t.phase}) | ${statusBadge} | ${escapeMdCell(t.features.tenantIsolationLabel)} | ${t.columnCount} / ${t.indexes.length} | ${entityCell} | ${escapeMdCell(t.role)} |`
      );
    }
    lines.push("");
  }

  // Section 3: All logical relationships table
  lines.push("---");
  lines.push("");
  lines.push("## 3. 全量逻辑关联关系对照表");
  lines.push("");
  lines.push("> 以下列出全部应用层逻辑外键、跨模块引用与多态/派生协同关系（22 条通用 `tenant_id -> sys_tenant.tenant_code` 归属关系见 §4 多租户矩阵）。");
  lines.push("");

  const kindMeta = [
    { kind: "core", title: "3.1 核心业务关联（实线）" },
    { kind: "cross", title: "3.2 跨模块用户与审计引用（虚线）" },
    { kind: "soft", title: "3.3 多态字段、发号与派生协同（点划线）" }
  ];

  for (const km of kindMeta) {
    const relList = relations.filter(r => r.kind === km.kind);
    lines.push(`### ${km.title}（${relList.length} 条）`);
    lines.push("");
    lines.push("| 源表.列（一端/被引用） | 目标表.列（多端/引用方） | 基数 | 关系语义 | 详细说明 |");
    lines.push("|---|---|---|---|---|");
    for (const r of relList) {
      lines.push(
        `| \`${r.sourceTable}.${r.sourceColumn}\` | \`${r.targetTable}.${r.targetColumn}\` | \`${r.cardinality}\` | ${escapeMdCell(r.label)} | ${escapeMdCell(r.detail)} |`
      );
    }
    lines.push("");
  }

  // Section 4: Multi-tenant isolation matrix
  lines.push("---");
  lines.push("");
  lines.push("## 4. 多租户隔离矩阵");
  lines.push("");
  lines.push("| 隔离层级 | 表数量 | 机制说明 | 包含表 |");
  lines.push("|---|---:|---|---|");

  const globalTables = tables.filter(t => t.features.tenantIsolation === "global");
  const autoTables = tables.filter(t => t.features.tenantIsolation === "auto");
  const manualTables = tables.filter(t => t.features.tenantIsolation === "manual");
  const plannedTenantTables = tables.filter(t => t.features.tenantIsolation === "planned_tenant");
  const plannedNullableTables = tables.filter(t => t.features.tenantIsolation === "planned_nullable");

  const fmtList = list => (list.length ? list.map(t => `\`${t.name}\``).join("、") : "—");
  lines.push(
    `| **全局共享表** | ${globalTables.length} | 无 \`tenant_id\` 字段，全平台共享（继承 \`BaseEntity\`） | ${fmtList(globalTables)} |`
  );
  lines.push(
    `| **MyBatis-Flex 自动隔离** | ${autoTables.length} | 继承 \`TenantEntity\` 或标注 \`@Column(tenantId=true)\`，由 \`MyTenantFactory\` 自动拼接 \`tenant_id\` | ${fmtList(autoTables)} |`
  );
  lines.push(
    `| **显式传参租户表（已落地）** | ${manualTables.length} | 表含 \`tenant_id\` 但未加自动拦截注解（如登录前写审计日志），业务代码显式控制 | ${fmtList(manualTables)} |`
  );
  lines.push(
    `| **规划·租户隔离表** | ${plannedTenantTables.length} | \`tenant_id NOT NULL\`，M4–M7 落地时按租户上下文隔离 | ${fmtList(plannedTenantTables)} |`
  );
  lines.push(
    `| **规划·可空租户表** | ${plannedNullableTables.length} | \`tenant_id DEFAULT NULL\`，兼容平台级或无租户 MQ 消息 | ${fmtList(plannedNullableTables)} |`
  );
  lines.push("");

  // Section 5: Consistency report
  lines.push("---");
  lines.push("");
  lines.push("## 5. MySQL DDL / H2 DDL / Java Entity 一致性体检报告");
  lines.push("");
  lines.push(
    `> 自动交叉比对 [schema.sql](../sql/schema.sql)、[h2-schema.sql](../../web/src/main/resources/db/h2-schema.sql) 与已落地 Java Entity/Mapper（呼应开发计划 DoD「MySQL 与 H2 的 schema 字段、索引、默认值一致」）。`
  );
  lines.push("");
  lines.push("| 表名 | 阶段 | MySQL DDL | H2 DDL | Java Entity | Java Mapper | 体检状态 | 差异 / 提示 |");
  lines.push("|---|---|---|---|---|---|---|---|");

  for (const t of tables) {
    const c = t.consistency;
    const statusText =
      c.status === "aligned"
        ? "✅ 已对齐"
        : c.status === "drift"
          ? "⚠️ 有差异"
          : "⬜ 规划待落地";
    const msgs = [
      ...c.issues.map(i => `⚠️ ${i.msg}`),
      ...c.infos.map(info => `ℹ️ ${info}`)
    ];
    lines.push(
      `| \`${t.name}\` | \`${t.stage}\` | ✅ | ${c.inH2 ? "✅" : "⬜"} | ${c.hasEntity ? "✅" : "⬜"} | ${c.hasMapper ? "✅" : "⬜"} | ${statusText} | ${escapeMdCell(msgs.join("；") || "—")} |`
    );
  }
  lines.push("");

  return lines.join("\n");
}

// ---------------------------------------------------------------------------
// 6. Main Execution
// ---------------------------------------------------------------------------

function main() {
  const schemaData = buildSchemaData();

  fs.mkdirSync(OUT_DIR, { recursive: true });

  // 1) Write structured JSON
  const jsonPath = path.join(OUT_DIR, "schema-data.json");
  fs.writeFileSync(jsonPath, JSON.stringify(schemaData, null, 2), "utf8");

  // 2) Write layered Markdown + Mermaid doc
  const mdPath = path.join(OUT_DIR, "README.md");
  fs.writeFileSync(mdPath, generateMarkdown(schemaData), "utf8");

  // 3) Write standalone offline interactive HTML
  const template = fs.readFileSync(TEMPLATE_PATH, "utf8");
  const safeJson = JSON.stringify(schemaData).replace(/<\//g, "<\\/");
  const html = template
    .replace("__PAGE_TITLE__", `${schemaData.meta.projectName} · 数据库 ER 图谱`)
    .replace("__SCHEMA_DATA_JSON__", safeJson);
  const htmlPath = path.join(OUT_DIR, "er-diagram.html");
  fs.writeFileSync(htmlPath, html, "utf8");

  console.log("✔ 数据库 ER 图谱生成完成：");
  console.log(`  - 表总数: ${schemaData.meta.totalTables}（已落地 ${schemaData.meta.implementedTables} / 规划 ${schemaData.meta.plannedTables}）`);
  console.log(`  - 字段数: ${schemaData.meta.totalColumns} · 索引数: ${schemaData.meta.totalIndexes}`);
  console.log(`  - 关系数: ${schemaData.meta.totalRelations}`, schemaData.meta.edgeKindCounts);
  console.log(`  - 体检数:`, schemaData.meta.consistencyCounts);
  console.log(`  - 输出目录: ${toRelPosix(OUT_DIR)}`);
}

main();
