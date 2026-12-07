#!/usr/bin/env node
/**
 * Fixguild 项目源码静态扫描与架构依赖图谱生成器（零外部依赖，Node.js 18+）
 *
 * 运行方式：
 *   node scripts/arch-graph/generate.mjs
 *
 * 产出文件：
 *   - docs/architecture/graph-data.json        结构化节点/边/包/模块数据
 *   - docs/architecture/README.md              L1-L4 分层 Mermaid 架构文档与文件清册
 *   - docs/architecture/dependency-graph.html  离线可交互式全量依赖与调用图谱
 */

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, "..", "..");
const META_PATH = path.join(__dirname, "metadata.json");
const TEMPLATE_PATH = path.join(__dirname, "template.html");
const OUT_DIR = path.join(ROOT_DIR, "docs", "architecture");

const metadata = JSON.parse(fs.readFileSync(META_PATH, "utf8"));
const BASE_PKG = metadata.basePackage || "com.fixguild";

// ---------------------------------------------------------------------------
// 1. Utilities: File walking & Java lexer stripping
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

/**
 * Strip Java comments (// and /* * /) and string/char literals (including text blocks """ """)
 * while preserving line count and structure so symbol regexes never produce false positives.
 */
function stripCommentsAndStrings(src) {
  let out = "";
  const len = src.length;
  let i = 0;
  while (i < len) {
    const ch = src[i];
    const next = src[i + 1];

    // Line comment
    if (ch === "/" && next === "/") {
      i += 2;
      while (i < len && src[i] !== "\n") i++;
      out += " ";
      continue;
    }
    // Block comment
    if (ch === "/" && next === "*") {
      i += 2;
      while (i < len && !(src[i] === "*" && src[i + 1] === "/")) {
        if (src[i] === "\n") out += "\n";
        i++;
      }
      i += 2;
      out += " ";
      continue;
    }
    // Text block """..."""
    if (ch === "\"" && next === "\"" && src[i + 2] === "\"") {
      i += 3;
      while (i < len && !(src[i] === "\"" && src[i + 1] === "\"" && src[i + 2] === "\"")) {
        if (src[i] === "\\" && i + 1 < len) {
          i += 2;
          continue;
        }
        if (src[i] === "\n") out += "\n";
        i++;
      }
      i += 3;
      out += " \"\" ";
      continue;
    }
    // String literal
    if (ch === "\"") {
      i++;
      while (i < len && src[i] !== "\"") {
        if (src[i] === "\\") i++;
        i++;
      }
      i++;
      out += " \"\" ";
      continue;
    }
    // Char literal
    if (ch === "'") {
      i++;
      while (i < len && src[i] !== "'") {
        if (src[i] === "\\") i++;
        i++;
      }
      i++;
      out += " '' ";
      continue;
    }
    out += ch;
    i++;
  }
  return out;
}

/**
 * Clean a raw Javadoc comment body into { summary, detail }.
 */
function parseJavadocBlock(rawBlock) {
  if (!rawBlock) return { summary: "", detail: "" };
  const lines = rawBlock
    .replace(/^\/\*\*/, "")
    .replace(/\*\/$/, "")
    .split(/\r?\n/)
    .map(l => l.replace(/^\s*\*\s?/, "").trim());

  const contentLines = [];
  for (const line of lines) {
    if (line.startsWith("@")) break;
    contentLines.push(line);
  }

  let text = contentLines.join("\n").trim();
  if (!text) return { summary: "", detail: "" };

  // Clean inline Javadoc & HTML tags
  text = text
    .replace(/\{@(?:code|link|linkplain|literal)\s+#?([^}]+)\}/g, "$1")
    .replace(/<\/?code>/gi, "`")
    .replace(/<\/p>/gi, "\n")
    .replace(/<p>/gi, "\n")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<[^>]+>/g, "")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&amp;/g, "&");

  const paragraphs = text
    .split(/\n\s*\n|\n/)
    .map(p => p.replace(/\s+/g, " ").trim())
    .filter(Boolean);

  if (!paragraphs.length) return { summary: "", detail: "" };

  const summary = paragraphs[0].replace(/[。.]$/, "");
  const detail = paragraphs.slice(1).join(" ");
  return { summary, detail };
}

/**
 * Extract the Javadoc immediately preceding the primary top-level type declaration.
 */
function extractTopTypeJavadoc(src) {
  const declRe = /(?:^|\n)[ \t]*(?:(?:public|protected|private|abstract|final|sealed|non-sealed|static)\s+)*(?:@interface|class|interface|enum|record)\s+([A-Za-z_][A-Za-z0-9_]*)\b/;
  const m = declRe.exec(src);
  if (!m) return { summary: "", detail: "" };

  const before = src.slice(0, m.index);
  // Walk backwards over annotations and whitespace right before type declaration
  const blocks = [...before.matchAll(/\/\*\*[\s\S]*?\*\//g)];
  if (!blocks.length) return { summary: "", detail: "" };
  const last = blocks[blocks.length - 1];
  const between = before.slice(last.index + last[0].length);
  // Ensure there is no package/import statement between the Javadoc and the type declaration
  // (annotations like @Target({...}) or @MapperScan({...}) may contain braces, so only reject semicolons)
  if (/;/.test(between)) return { summary: "", detail: "" };
  return parseJavadocBlock(last[0]);
}

// ---------------------------------------------------------------------------
// 2. Parse Maven POMs
// ---------------------------------------------------------------------------

function parseMavenModules() {
  const rootPom = fs.readFileSync(path.join(ROOT_DIR, "pom.xml"), "utf8");
  const modMatches = [...rootPom.matchAll(/<module>\s*([^<\s]+)\s*<\/module>/g)].map(m => m[1]);
  const moduleIds = modMatches.length ? modMatches : ["common", "account", "core", "web"];
  const moduleSet = new Set(moduleIds);

  const modules = [];
  const moduleEdges = [];

  for (const modId of moduleIds) {
    const pomPath = path.join(ROOT_DIR, modId, "pom.xml");
    let pomDesc = "";
    const deps = [];
    if (fs.existsSync(pomPath)) {
      const pom = fs.readFileSync(pomPath, "utf8");
      const dMatch = pom.match(/<description>([^<]+)<\/description>/);
      if (dMatch) pomDesc = dMatch[1].trim();
      const depBlocks = [...pom.matchAll(/<dependency>([\s\S]*?)<\/dependency>/g)];
      for (const b of depBlocks) {
        const gid = b[1].match(/<groupId>\s*([^<\s]+)\s*<\/groupId>/)?.[1];
        const aid = b[1].match(/<artifactId>\s*([^<\s]+)\s*<\/artifactId>/)?.[1];
        if (gid === BASE_PKG && aid && moduleSet.has(aid) && aid !== modId) {
          deps.push(aid);
          moduleEdges.push({ source: modId, target: aid });
        }
      }
    }

    const meta = metadata.modules[modId] || {};
    modules.push({
      id: modId,
      label: meta.label || modId,
      order: meta.order ?? 99,
      color: meta.color || "#475569",
      bg: meta.bg || "#f8fafc",
      border: meta.border || "#cbd5e1",
      desc: meta.desc || pomDesc || `${modId} 模块`,
      boundary: meta.boundary || "",
      dependsOn: deps,
      classCount: 0
    });
  }

  modules.sort((a, b) => a.order - b.order);
  return { modules, moduleEdges };
}

// ---------------------------------------------------------------------------
// 3. Pass 1: Scan all main Java files and build symbol index
// ---------------------------------------------------------------------------

function classifyLayer(pkg, name, kind, annotations, extendsList) {
  if (annotations.includes("SpringBootApplication")) return "bootstrap";
  if (annotations.includes("RestController") || annotations.includes("Controller") || /\.controller(\.|$)/.test(pkg)) return "controller";
  if (annotations.includes("RestControllerAdvice") || annotations.includes("ControllerAdvice")) return "infra";
  if (annotations.includes("Aspect") || /\.aspect(\.|$)/.test(pkg)) return "infra";
  if (annotations.includes("Configuration") || /\.config(\.|$)/.test(pkg)) return "infra";
  if (annotations.includes("Mapper") || /\.mapper(\.|$)/.test(pkg) || extendsList.some(e => e.startsWith("BaseMapper"))) return "mapper";
  if (annotations.includes("Table") || /\.entity(\.|$)/.test(pkg)) return "entity";
  if (annotations.includes("Service") || /\.service(\..+)?\.impl$/.test(pkg)) return "service_impl";
  if (kind === "interface" && /\.service(\.|$)/.test(pkg)) return "service";
  if (/\.security(\.|$)/.test(pkg)) return "security";
  if (/\.(support|utils|util)(\.|$)/.test(pkg)) return "support";
  if (/\.param(\.|$)/.test(pkg)) return "param";
  if (/\.(vo|dto)(\.|$)/.test(pkg)) return "vo_dto";
  if (/\.(filter|interceptor|listener|annotation)(\.|$)/.test(pkg) || pkg === `${BASE_PKG}.common.tenant`) return "infra";
  if (pkg === `${BASE_PKG}.common.auth` && (name === "LoginContext" || name === "AuthWhitelist")) return "infra";
  if (kind === "enum" || /\.(enums|domain|exception|auth)(\.|$)/.test(pkg)) return "domain_enum";
  return "support";
}

function extractEndpoints(rawSrc) {
  const endpoints = [];
  const classReqMatch = rawSrc.match(/@RequestMapping\s*\(\s*(?:value\s*=\s*|path\s*=\s*)?"([^"]+)"/);
  const prefix = classReqMatch ? classReqMatch[1].replace(/\/$/, "") : "";

  // Match method-level annotations block followed by public method signature
  const methodRe = /((?:@[A-Za-z0-9_]+(?:\s*\([^)]*\))?\s*)+)public\s+[\w<>?,\s\[\]]+\s+([a-zA-Z_][a-zA-Z0-9_]*)\s*\(/g;
  let m;
  while ((m = methodRe.exec(rawSrc)) !== null) {
    const annBlock = m[1];
    const methodName = m[2];
    const mapMatch = annBlock.match(/@(Get|Post|Put|Delete|Patch|Request)Mapping\s*\(\s*(?:value\s*=\s*|path\s*=\s*)?"([^"]*)"/);
    if (!mapMatch) continue;
    const httpMethod = mapMatch[1].toUpperCase() === "REQUEST" ? "REQ" : mapMatch[1].toUpperCase();
    const subPath = mapMatch[2];
    const fullPath = (prefix + (subPath.startsWith("/") ? subPath : "/" + subPath)).replace(/\/+/g, "/");
    const opMatch = annBlock.match(/@Operation\s*\([^)]*summary\s*=\s*"([^"]+)"/);
    const permMatch = annBlock.match(/@SaCheckPermission\s*\(\s*(?:value\s*=\s*)?"([^"]+)"/);
    endpoints.push({
      httpMethod,
      path: fullPath,
      methodName,
      summary: opMatch ? opMatch[1] : "",
      permission: permMatch ? permMatch[1] : ""
    });
  }
  return endpoints;
}

function scanCodebase(modules) {
  const pkgJavadocs = new Map();
  const parsedFiles = [];

  for (const mod of modules) {
    const javaRoot = path.join(ROOT_DIR, mod.id, "src", "main", "java");
    const files = walkJavaFiles(javaRoot).sort();

    for (const fullPath of files) {
      const relPath = path.relative(ROOT_DIR, fullPath).replace(/\\/g, "/");
      const rawSrc = fs.readFileSync(fullPath, "utf8");
      const stripped = stripCommentsAndStrings(rawSrc);
      const pkgMatch = stripped.match(/\bpackage\s+([a-zA-Z0-9_.]+)\s*;/);
      const pkg = pkgMatch ? pkgMatch[1] : "";

      if (path.basename(fullPath) === "package-info.java") {
        const jdocMatch = rawSrc.match(/\/\*\*[\s\S]*?\*\//);
        if (jdocMatch && pkg) {
          pkgJavadocs.set(pkg, parseJavadocBlock(jdocMatch[0]));
        }
        continue;
      }

      // Parse primary top-level type declaration
      const declRe = /(?:^|\n)[ \t]*(?:(?:public|protected|private|abstract|final|sealed|non-sealed|static)\s+)*(@interface|class|interface|enum|record)\s+([A-Za-z_][A-Za-z0-9_]*)(?:<[^>{]+>)?([\s\S]*?)\{/;
      const dm = declRe.exec(stripped);
      if (!dm) continue;

      const kind = dm[1] === "@interface" ? "annotation" : dm[1];
      const name = dm[2];
      const headerTail = dm[3] || "";
      const id = pkg ? `${pkg}.${name}` : name;

      // Annotations used in file
      const annSet = new Set();
      for (const am of rawSrc.matchAll(/@([A-Z][A-Za-z0-9_]*)\b/g)) {
        annSet.add(am[1]);
      }
      const annotations = [...annSet];

      // Table name for Entity
      const tableMatch = rawSrc.match(/@Table\s*\(\s*(?:value\s*=\s*)?"([^"]+)"/);
      const tableName = tableMatch ? tableMatch[1] : "";

      // Extract extends & implements from headerTail
      const extendsMatch = headerTail.match(/\bextends\s+([\s\S]*?)(?=\bimplements\b|\bpermits\b|$)/);
      const implsMatch = headerTail.match(/\bimplements\s+([\s\S]*?)(?=\bpermits\b|$)/);

      const extendsList = extendsMatch ? splitTopLevelTypes(extendsMatch[1]) : [];
      const implementsList = implsMatch ? splitTopLevelTypes(implsMatch[1]) : [];

      const layer = classifyLayer(pkg, name, kind, annotations, extendsList);
      const jdoc = extractTopTypeJavadoc(rawSrc);
      const override = metadata.fileOverrides?.[id] || {};
      const summary = override.summary || jdoc.summary || `${name}`;
      const detail = override.detail || jdoc.detail || "";

      const coreSpecial = new Set(metadata.coreSpecialClasses || []);
      const coreLayers = new Set(["bootstrap", "infra", "controller", "service", "service_impl", "security", "support", "mapper"]);
      const isCore = coreLayers.has(layer) || coreSpecial.has(id);

      const endpoints = layer === "controller" ? extractEndpoints(rawSrc) : [];

      mod.classCount++;

      parsedFiles.push({
        id,
        name,
        module: mod.id,
        pkg,
        kind,
        layer,
        isCore,
        filePath: relPath,
        summary,
        detail,
        tableName,
        annotations: annotations.filter(a => [
          "SpringBootApplication", "RestController", "Controller", "Service", "Mapper",
          "Component", "Configuration", "Aspect", "RestControllerAdvice",
          "IgnoreTenant", "Transactional", "SaCheckPermission", "SaCheckRole", "Table"
        ].includes(a)),
        endpoints,
        extendsList,
        implementsList,
        rawSrc,
        stripped
      });
    }
  }

  return { parsedFiles, pkgJavadocs };
}

function splitTopLevelTypes(clause) {
  const result = [];
  let cur = "";
  let depth = 0;
  for (const ch of clause) {
    if (ch === "<") depth++;
    else if (ch === ">") depth--;
    else if (ch === "," && depth === 0) {
      if (cur.trim()) result.push(cur.trim());
      cur = "";
      continue;
    }
    cur += ch;
  }
  if (cur.trim()) result.push(cur.trim());
  return result;
}

// ---------------------------------------------------------------------------
// 4. Pass 2: Extract Dependencies & Call Relationships
// ---------------------------------------------------------------------------

const EDGE_PRIORITY = {
  injects: 1,
  implements: 2,
  runtime: 3,
  aop: 4,
  calls: 5,
  extends: 6,
  uses: 7
};

function extractEdges(parsedFiles) {
  const nodeById = new Map(parsedFiles.map(f => [f.id, f]));
  const classesByPkg = new Map();
  for (const f of parsedFiles) {
    if (!classesByPkg.has(f.pkg)) classesByPkg.set(f.pkg, new Map());
    classesByPkg.get(f.pkg).set(f.name, f.id);
  }

  const edgeMap = new Map(); // key: `${source}=>${target}`

  function addEdge(source, target, kind, label = "", methods = [], implicit = false, shortLabel = "", preferCuratedLabel = false) {
    if (!source || !target || source === target) return;
    if (!nodeById.has(source) || !nodeById.has(target)) return;
    const key = `${source}=>${target}`;
    const existing = edgeMap.get(key);
    if (!existing) {
      edgeMap.set(key, {
        source,
        target,
        kind,
        label,
        shortLabel,
        methods: [...new Set(methods)].sort(),
        implicit
      });
      return;
    }
    // Keep higher-priority semantic edge kind, merge methods & prefer curated descriptive labels
    const mergedMethods = [...new Set([...existing.methods, ...methods])].sort();
    const resolvedLabel = preferCuratedLabel && label ? label : (existing.label || label);
    const resolvedShort = preferCuratedLabel && shortLabel ? shortLabel : (existing.shortLabel || shortLabel);
    if (EDGE_PRIORITY[kind] < EDGE_PRIORITY[existing.kind]) {
      edgeMap.set(key, {
        source,
        target,
        kind,
        label: preferCuratedLabel && label ? label : (label || existing.label),
        shortLabel: preferCuratedLabel && shortLabel ? shortLabel : (shortLabel || existing.shortLabel),
        methods: mergedMethods,
        implicit: implicit && existing.implicit
      });
    } else {
      existing.methods = mergedMethods;
      existing.label = resolvedLabel;
      existing.shortLabel = resolvedShort;
    }
  }

  for (const f of parsedFiles) {
    // Build local SimpleName -> FQN lookup table for this file
    const visibleSymbols = new Map();

    // 1) Same-package classes
    const samePkg = classesByPkg.get(f.pkg);
    if (samePkg) {
      for (const [sname, fqn] of samePkg.entries()) {
        visibleSymbols.set(sname, fqn);
      }
    }

    // 2) Wildcard imports within BASE_PKG
    for (const wm of f.stripped.matchAll(/import\s+(?:static\s+)?([a-zA-Z0-9_.]+)\.\*\s*;/g)) {
      const targetPkg = wm[1];
      if (!targetPkg.startsWith(BASE_PKG)) continue;
      if (classesByPkg.has(targetPkg)) {
        for (const [sname, fqn] of classesByPkg.get(targetPkg).entries()) {
          visibleSymbols.set(sname, fqn);
        }
      } else if (nodeById.has(targetPkg)) {
        // Static wildcard import of a class
        const cls = nodeById.get(targetPkg);
        visibleSymbols.set(cls.name, cls.id);
      }
    }

    // 3) Explicit imports (normal & static) within BASE_PKG
    const explicitImportedIds = new Set();
    for (const im of f.stripped.matchAll(/import\s+(static\s+)?([a-zA-Z0-9_.]+)\s*;/g)) {
      const isStatic = Boolean(im[1]);
      let fqn = im[2];
      if (!fqn.startsWith(BASE_PKG)) continue;

      if (isStatic) {
        // Static import of member: com.fixguild.pkg.ClassName.MEMBER
        const parentFqn = fqn.slice(0, fqn.lastIndexOf("."));
        if (nodeById.has(parentFqn)) {
          const cls = nodeById.get(parentFqn);
          visibleSymbols.set(cls.name, cls.id);
          explicitImportedIds.add(cls.id);
        } else {
          // Handle MyBatis-Flex generated TableDef: *.entity.table.XxxEntityTableDef.XXX
          const tdMatch = parentFqn.match(/^(.+\.entity)\.table\.([A-Za-z0-9_]+)TableDef$/);
          if (tdMatch) {
            const entFqn = `${tdMatch[1]}.${tdMatch[2]}`;
            if (nodeById.has(entFqn)) explicitImportedIds.add(entFqn);
          }
        }
      } else {
        if (nodeById.has(fqn)) {
          const cls = nodeById.get(fqn);
          visibleSymbols.set(cls.name, cls.id);
          explicitImportedIds.add(cls.id);
        } else {
          const tdMatch = fqn.match(/^(.+\.entity)\.table\.([A-Za-z0-9_]+)TableDef$/);
          if (tdMatch) {
            const entFqn = `${tdMatch[1]}.${tdMatch[2]}`;
            if (nodeById.has(entFqn)) explicitImportedIds.add(entFqn);
          }
        }
      }
    }

    // Resolve a type reference string (possibly generic like BaseMapper<WorkOrderEntity>)
    function resolveBaseName(typeExpr) {
      const base = typeExpr.replace(/<[\s\S]*>/g, "").trim();
      const simple = base.includes(".") ? base.slice(base.lastIndexOf(".") + 1) : base;
      if (nodeById.has(base)) return base;
      return visibleSymbols.get(simple) || null;
    }

    // A) extends edges (and BaseMapper<Entity> generic entity mapping!)
    for (const ext of f.extendsList) {
      const targetId = resolveBaseName(ext);
      if (targetId) {
        addEdge(f.id, targetId, "extends", `继承 ${nodeById.get(targetId).name}`);
      }
      // Check BaseMapper<XxxEntity>
      const mapperGen = ext.match(/BaseMapper\s*<\s*([A-Za-z0-9_.]+)\s*>/);
      if (mapperGen) {
        const entId = resolveBaseName(mapperGen[1]);
        if (entId) {
          addEdge(f.id, entId, "extends", `映射实体 ${nodeById.get(entId).name}`);
        }
      }
    }

    // B) implements edges
    for (const imp of f.implementsList) {
      const targetId = resolveBaseName(imp);
      if (targetId) {
        addEdge(f.id, targetId, "implements", `实现接口 ${nodeById.get(targetId).name}`);
      }
    }

    // Extract class body (after first '{' of top-level type)
    const bodyStart = f.stripped.indexOf("{");
    const classBody = bodyStart >= 0 ? f.stripped.slice(bodyStart + 1) : "";

    // C) Spring DI injected fields (at top-level class member depth 0 inside classBody)
    const injectedFields = extractInjectedFields(classBody, visibleSymbols, nodeById);
    for (const { fieldName, targetId } of injectedFields) {
      const invokedMethods = [];
      const callRe = new RegExp(`\\b${escapeRegex(fieldName)}\\s*\\.\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\(`, "g");
      let cm;
      while ((cm = callRe.exec(classBody)) !== null) {
        invokedMethods.push(cm[1]);
      }
      const uniqueMethods = [...new Set(invokedMethods)];
      let lbl;
      let shortLbl = "";
      if (uniqueMethods.length) {
        lbl = `注入并调用 ${uniqueMethods.slice(0, 4).join(" / ")}${uniqueMethods.length > 4 ? " 等" : ""}`;
      } else {
        // Check if the injected bean is passed to a registration/config call like registerInsertListener(field) / addInterceptor(field)
        const passRe = new RegExp(`\\.\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\([^()]*\\b${escapeRegex(fieldName)}\\b`, "g");
        const passedTo = [];
        let pm;
        while ((pm = passRe.exec(classBody)) !== null) {
          passedTo.push(pm[1]);
        }
        const uniquePassed = [...new Set(passedTo)];
        if (uniquePassed.length) {
          lbl = `构造注入并传入 ${uniquePassed.slice(0, 3).join(" / ")}`;
          shortLbl = `注入→${uniquePassed[0]}`;
        } else {
          lbl = "Spring 构造注入";
          shortLbl = "构造注入";
        }
      }
      addEdge(f.id, targetId, "injects", lbl, uniqueMethods, false, shortLbl);
    }

    // D) Static / utility / context method calls on behavioral classes
    for (const [sname, targetId] of visibleSymbols.entries()) {
      if (targetId === f.id) continue;
      const targetNode = nodeById.get(targetId);
      // Treat calls to core behavioral / context / state-machine classes as 'calls';
      // keep CommonResponse.ok / ErrorCode / ordinary enums as 'uses' to avoid clutter.
      if (!targetNode.isCore && targetNode.layer !== "vo_dto") continue;
      const staticCallRe = new RegExp(`\\b${escapeRegex(sname)}\\s*\\.\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\(`, "g");
      const methods = [];
      let sm;
      while ((sm = staticCallRe.exec(classBody)) !== null) {
        methods.push(sm[1]);
      }
      if (methods.length) {
        const uniqueMethods = [...new Set(methods)];
        addEdge(
          f.id,
          targetId,
          "calls",
          `静态调用 ${uniqueMethods.slice(0, 3).join(" / ")}${uniqueMethods.length > 3 ? " 等" : ""}`,
          uniqueMethods
        );
      }
    }

    // E) AOP / Implicit annotation wiring
    const aspectId = `${BASE_PKG}.common.aspect.IgnoreTenantAspect`;
    const saConfigId = `${BASE_PKG}.common.config.SaTokenConfig`;
    if (f.annotations.includes("IgnoreTenant") && f.id !== aspectId && nodeById.has(aspectId)) {
      addEdge(aspectId, f.id, "aop", "AOP 拦截 @IgnoreTenant（临时关闭租户 SQL 过滤）", [], true, "AOP @IgnoreTenant");
    }
    if ((f.annotations.includes("SaCheckPermission") || f.annotations.includes("SaCheckRole")) && nodeById.has(saConfigId)) {
      addEdge(saConfigId, f.id, "aop", "SaInterceptor 校验 @SaCheckPermission / @SaCheckRole", [], true, "校验权限注解");
    }

    // F) Explicit import & same-package type references ('uses')
    for (const targetId of explicitImportedIds) {
      addEdge(f.id, targetId, "uses", "类型引用");
    }
    if (samePkg) {
      for (const [sname, targetId] of samePkg.entries()) {
        if (targetId === f.id) continue;
        // Look for identifier in header or body
        const re = new RegExp(`\\b${escapeRegex(sname)}\\b`);
        if (re.test(f.stripped)) {
          // If it's a state-machine enum referencing peer state-machine enum, promote to calls if method invoked or uses
          addEdge(f.id, targetId, "uses", "同包类型引用");
        }
      }
    }
  }

  // F2) Automatically wire every Controller's HTTP ingress path (AuthWhitelist vs SaTokenAuthInterceptor vs SaTokenConfig)
  const whitelistId = `${BASE_PKG}.common.auth.AuthWhitelist`;
  const authInterceptorId = `${BASE_PKG}.common.interceptor.SaTokenAuthInterceptor`;
  const whitelistNode = nodeById.get(whitelistId);
  const whitelistPatterns = whitelistNode ? extractWhitelistPatterns(whitelistNode.rawSrc) : [];

  for (const f of parsedFiles) {
    if (f.layer !== "controller") continue;
    const hasPerm = f.annotations.includes("SaCheckPermission") || f.annotations.includes("SaCheckRole");
    const isWhitelisted = f.endpoints.length > 0 && f.endpoints.every(ep => matchesAnyAntPattern(whitelistPatterns, ep.path));
    f.ingressMode = isWhitelisted ? "whitelist" : (hasPerm ? "permission" : "login");
    if (isWhitelisted && nodeById.has(whitelistId)) {
      addEdge(
        whitelistId,
        f.id,
        "runtime",
        "命中 AuthWhitelist 白名单，跳过 Sa-Token 登录校验直接放行",
        [],
        true,
        "白名单放行"
      );
    } else if (!hasPerm && nodeById.has(authInterceptorId)) {
      addEdge(
        authInterceptorId,
        f.id,
        "runtime",
        "通过登录态与 client-code 校验后放行（无需业务权限标识）",
        [],
        true,
        "登录态放行"
      );
    }
  }

  // G) Add declared Spring runtime edges from metadata.json (preferring curated descriptions)
  for (const re of metadata.runtimeEdges || []) {
    addEdge(re.source, re.target, re.kind || "runtime", re.label || "运行时链路", [], true, re.shortLabel || "", true);
  }

  return [...edgeMap.values()];
}

function extractWhitelistPatterns(rawSrc) {
  const block = rawSrc.match(/PATTERNS\s*=\s*List\.of\s*\(([\s\S]*?)\)\s*;/);
  if (!block) return [];
  return [...block[1].matchAll(/"([^"]+)"/g)].map(m => m[1]);
}

function matchesAnyAntPattern(patterns, routePath) {
  const normalized = routePath.replace(/\{[^}]+\}/g, "placeholder");
  return patterns.some(pat => {
    const regexStr = "^" + pat
      .replace(/[.*+?^${}()|[\]\\]/g, "\\$&")
      .replace(/\\\*\\\*/g, ".*")
      .replace(/\\\*/g, "[^/]+") + "$";
    return new RegExp(regexStr).test(normalized);
  });
}

function extractInjectedFields(classBody, visibleSymbols, nodeById) {
  const fields = [];
  let depth = 0;
  let lineBuf = "";
  const topLevelLines = [];

  for (let i = 0; i < classBody.length; i++) {
    const ch = classBody[i];
    if (ch === "{") {
      if (depth === 0 && lineBuf.trim()) topLevelLines.push(lineBuf.trim());
      lineBuf = "";
      depth++;
    } else if (ch === "}") {
      depth--;
      lineBuf = "";
    } else if (depth === 0) {
      if (ch === ";") {
        if (lineBuf.trim()) topLevelLines.push(lineBuf.trim());
        lineBuf = "";
      } else {
        lineBuf += ch;
      }
    }
  }

  for (const stmt of topLevelLines) {
    if (/\bstatic\b/.test(stmt)) continue;
    // Match: private final FooService fooService; OR @Autowired private FooService fooService;
    const fm = stmt.match(/(?:private|protected|public)\s+(?:final\s+)?([A-Za-z_][A-Za-z0-9_]*)(?:<[^>]+>)?\s+([a-zA-Z_][a-zA-Z0-9_]*)\s*(?:=.*)?$/);
    if (!fm) continue;
    const typeName = fm[1];
    const fieldName = fm[2];
    const targetId = visibleSymbols.get(typeName);
    if (!targetId || !nodeById.has(targetId)) continue;
    const targetNode = nodeById.get(targetId);
    // Only consider Spring-managed beans / core components as DI injections
    const diTargetLayers = new Set(["service", "service_impl", "mapper", "security", "support", "infra"]);
    if (diTargetLayers.has(targetNode.layer)) {
      fields.push({ fieldName, targetId });
    }
  }
  return fields;
}

function escapeRegex(s) {
  return s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

// ---------------------------------------------------------------------------
// 5. Build Packages Summary & Stats
// ---------------------------------------------------------------------------

function computeRuntimeStage(f, activeMapperIds, activeSupportIds) {
  if (f.layer === "bootstrap" || /\.config(\.|$)/.test(f.pkg)) return 1;
  if (
    f.pkg === `${BASE_PKG}.common.filter` ||
    f.pkg === `${BASE_PKG}.common.interceptor` ||
    f.pkg === `${BASE_PKG}.common.auth` ||
    f.id === `${BASE_PKG}.common.tenant.TenantContext`
  ) return 2;
  if (f.layer === "security") return 3;
  if (f.layer === "controller") return 4;
  if (f.layer === "service") return 5;
  if (
    f.layer === "service_impl" ||
    (f.layer === "support" && activeSupportIds.has(f.id)) ||
    f.pkg === `${BASE_PKG}.common.aspect` ||
    f.pkg === `${BASE_PKG}.common.annotation`
  ) return 6;
  if (
    f.pkg === `${BASE_PKG}.common.listener` ||
    f.id === `${BASE_PKG}.common.tenant.MyTenantFactory` ||
    (f.layer === "mapper" && activeMapperIds.has(f.id))
  ) return 7;
  if (
    f.pkg === `${BASE_PKG}.common.exception` ||
    f.id === `${BASE_PKG}.common.domain.CommonResponse` ||
    f.id === `${BASE_PKG}.common.enums.ErrorCode`
  ) return 8;
  return null;
}

function buildGraphData(modules, moduleEdges, parsedFiles, edges, pkgJavadocs) {
  const inDegree = new Map();
  const outDegree = new Map();
  const activeMapperIds = new Set();
  const activeSupportIds = new Set();
  for (const f of parsedFiles) {
    inDegree.set(f.id, 0);
    outDegree.set(f.id, 0);
  }
  const fileById = new Map(parsedFiles.map(f => [f.id, f]));
  for (const e of edges) {
    outDegree.set(e.source, (outDegree.get(e.source) || 0) + 1);
    inDegree.set(e.target, (inDegree.get(e.target) || 0) + 1);
    const tgt = fileById.get(e.target);
    if (tgt && tgt.layer === "mapper" && (e.kind === "injects" || e.kind === "calls")) {
      activeMapperIds.add(tgt.id);
    }
    if (tgt && tgt.layer === "support" && (e.kind === "injects" || e.kind === "calls")) {
      activeSupportIds.add(tgt.id);
    }
  }

  const nodes = parsedFiles.map(f => ({
    id: f.id,
    name: f.name,
    module: f.module,
    pkg: f.pkg,
    kind: f.kind,
    layer: f.layer,
    isCore: f.isCore,
    runtimeStage: computeRuntimeStage(f, activeMapperIds, activeSupportIds),
    ingressMode: f.ingressMode || "",
    filePath: f.filePath,
    summary: f.summary,
    detail: f.detail,
    tableName: f.tableName,
    annotations: f.annotations,
    endpoints: f.endpoints,
    inDegree: inDegree.get(f.id) || 0,
    outDegree: outDegree.get(f.id) || 0
  }));

  const nodeMap = new Map(nodes.map(n => [n.id, n]));

  // Package inventory
  const pkgMap = new Map();
  for (const n of nodes) {
    if (!pkgMap.has(n.pkg)) {
      const jdoc = pkgJavadocs.get(n.pkg);
      pkgMap.set(n.pkg, {
        name: n.pkg,
        module: n.module,
        desc: metadata.packages?.[n.pkg] || jdoc?.summary || `${n.pkg} 包`,
        classCount: 0,
        layers: new Set()
      });
    }
    const p = pkgMap.get(n.pkg);
    p.classCount++;
    p.layers.add(n.layer);
  }

  const packages = [...pkgMap.values()]
    .map(p => ({ ...p, layers: [...p.layers] }))
    .sort((a, b) => a.name.localeCompare(b.name));

  // Package-level dependency edges (aggregated from class edges)
  const pkgEdgeCounts = new Map();
  for (const e of edges) {
    const sNode = nodeMap.get(e.source);
    const tNode = nodeMap.get(e.target);
    if (!sNode || !tNode || sNode.pkg === tNode.pkg) continue;
    const key = `${sNode.pkg}=>${tNode.pkg}`;
    const entry = pkgEdgeCounts.get(key) || { source: sNode.pkg, target: tNode.pkg, count: 0, coreCount: 0, kinds: new Set() };
    entry.count++;
    if (e.kind !== "uses") entry.coreCount++;
    entry.kinds.add(e.kind);
    pkgEdgeCounts.set(key, entry);
  }
  const packageEdges = [...pkgEdgeCounts.values()].map(pe => ({
    source: pe.source,
    target: pe.target,
    count: pe.count,
    coreCount: pe.coreCount,
    kinds: [...pe.kinds]
  }));

  // Layer stats
  const layerCounts = {};
  for (const n of nodes) layerCounts[n.layer] = (layerCounts[n.layer] || 0) + 1;

  const edgeKindCounts = {};
  for (const e of edges) edgeKindCounts[e.kind] = (edgeKindCounts[e.kind] || 0) + 1;

  const now = new Date();
  const generatedAt = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;

  return {
    meta: {
      projectName: metadata.projectName,
      projectDesc: metadata.projectDesc,
      generatedAt,
      totalModules: modules.length,
      totalPackages: packages.length,
      totalClasses: nodes.length,
      coreClasses: nodes.filter(n => n.isCore).length,
      totalEdges: edges.length,
      layerCounts,
      edgeKindCounts,
      runtimeStages: metadata.runtimeStages || [],
      runtimeChainNodes: nodes.filter(n => n.runtimeStage != null).map(n => n.id)
    },
    modules,
    moduleEdges,
    packages,
    packageEdges,
    nodes,
    edges
  };
}

// ---------------------------------------------------------------------------
// 6. Generate Markdown + Mermaid Architecture Document (L1-L4)
// ---------------------------------------------------------------------------

const LAYER_ZH = {
  bootstrap: "启动入口",
  infra: "拦截/AOP/配置",
  controller: "Controller",
  service: "Service 接口",
  service_impl: "Service 实现",
  security: "Security 安全",
  support: "Support 工具",
  mapper: "Mapper",
  entity: "Entity",
  domain_enum: "枚举/基类/异常",
  param: "Param 入参",
  vo_dto: "VO / DTO"
};

function mermaidId(raw) {
  return "N_" + raw.replace(/[^a-zA-Z0-9]/g, "_");
}

function mermaidLabel(text) {
  return String(text || "").replace(/"/g, "'").replace(/\[/g, "(").replace(/\]/g, ")");
}

function generateMarkdown(data) {
  const nodeMap = new Map(data.nodes.map(n => [n.id, n]));
  const outByNode = new Map(data.nodes.map(n => [n.id, []]));
  const inByNode = new Map(data.nodes.map(n => [n.id, []]));
  for (const e of data.edges) {
    outByNode.get(e.source)?.push(e);
    inByNode.get(e.target)?.push(e);
  }

  const lines = [];
  lines.push(`# ${data.meta.projectName} · 架构依赖与调用关系全景`);
  lines.push("");
  lines.push(`> 自动生成时间：\`${data.meta.generatedAt}\` · 覆盖 **${data.meta.totalModules} 个模块 / ${data.meta.totalPackages} 个包 / ${data.meta.totalClasses} 个主代码类 / ${data.meta.totalEdges} 条依赖与调用关系**。`);
  lines.push(">");
  lines.push("> 💡 **交互式探索**：在浏览器直接打开离线图谱 **[dependency-graph.html](dependency-graph.html)**，支持模块/分层过滤、关键词与权限码检索、点击节点高亮上下游以及「聚焦调用树」视图。");
  lines.push(">");
  lines.push("> 🔄 **随迭代一键刷新**：M3–M6 新增或重构代码后，在仓库根目录执行：");
  lines.push("> ```powershell");
  lines.push("> node scripts/arch-graph/generate.mjs");
  lines.push("> ```");
  lines.push("");

  // Stats overview
  lines.push("## 0. 项目规模概览");
  lines.push("");
  lines.push("| Maven 模块 | 主代码类数 | 模块依赖 | 核心职责与架构边界 |");
  lines.push("|---|---:|---|---|");
  for (const m of data.modules) {
    const deps = m.dependsOn.length ? m.dependsOn.map(d => `\`${d}\``).join("、") : "无（基础层）";
    lines.push(`| **\`${m.id}\`** | ${m.classCount} | ${deps} | ${m.desc}（${m.boundary}） |`);
  }
  lines.push("");

  // L1: Module & Package Dependencies
  lines.push("---");
  lines.push("");
  lines.push("## L1. 模块与包依赖全景");
  lines.push("");
  lines.push("### 1.1 Maven 模块依赖边界");
  lines.push("");
  lines.push("```mermaid");
  lines.push("flowchart TB");
  for (const m of data.modules) {
    lines.push(`    M_${m.id}["${mermaidLabel(m.id)} (${m.classCount} 类)\\n${mermaidLabel(m.label)}"]`);
  }
  for (const me of data.moduleEdges) {
    lines.push(`    M_${me.source} --> M_${me.target}`);
  }
  lines.push("    style M_web fill:#eff6ff,stroke:#2563eb,color:#1e3a8a");
  lines.push("    style M_account fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95");
  lines.push("    style M_core fill:#ecfdf5,stroke:#059669,color:#065f46");
  lines.push("    style M_common fill:#fffbeb,stroke:#d97706,color:#92400e");
  lines.push("```");
  lines.push("");

  lines.push("### 1.2 核心包级调用与依赖图");
  lines.push("");
  lines.push("> 为避免高频数据载体（`param` / `vo` / `dto` / `common.domain` / `common.enums`）造成连线密集，下图仅展示**核心行为与数据访问包**之间的主要依赖方向；完整包清单见下表。");
  lines.push("");

  const corePkgs = data.packages.filter(p =>
    data.nodes.some(n => n.pkg === p.name && (n.isCore || n.layer === "entity"))
  );
  const corePkgSet = new Set(corePkgs.map(p => p.name));

  lines.push("```mermaid");
  lines.push("flowchart LR");
  for (const m of data.modules) {
    const mPkgs = corePkgs.filter(p => p.module === m.id);
    if (!mPkgs.length) continue;
    lines.push(`    subgraph SG_${m.id}["${mermaidLabel(m.label)}"]`);
    for (const p of mPkgs) {
      const shortName = p.name.replace(`${BASE_PKG}.`, "");
      lines.push(`        ${mermaidId(p.name)}["${mermaidLabel(shortName)} (${p.classCount})"]`);
    }
    lines.push("    end");
  }
  for (const pe of data.packageEdges) {
    if (!corePkgSet.has(pe.source) || !corePkgSet.has(pe.target)) continue;
    if (pe.coreCount === 0) continue;
    const arrow = pe.kinds.includes("aop") || pe.kinds.includes("runtime") ? "-.->" : "-->";
    lines.push(`    ${mermaidId(pe.source)} ${arrow} ${mermaidId(pe.target)}`);
  }
  lines.push("```");
  lines.push("");

  lines.push("### 1.3 全量包职责清册");
  lines.push("");
  lines.push("| 模块 | 包名 | 文件数 | 职责说明 |");
  lines.push("|---|---|---:|---|");
  for (const m of data.modules) {
    const mPkgs = data.packages.filter(p => p.module === m.id);
    for (const p of mPkgs) {
      lines.push(`| \`${p.module}\` | \`${p.name}\` | ${p.classCount} | ${p.desc} |`);
    }
  }
  lines.push("");

  // L2: HTTP Request Full Lifecycle & Spring Cross-Cutting Mechanisms
  lines.push("---");
  lines.push("");
  lines.push("## L2. HTTP 请求全链路与 Spring 横切机制");
  lines.push("");
  lines.push("Spring Boot 项目的很多关键协作并非通过直接 `import` 完成，而是由 Filter、Interceptor、AOP 切面、MyBatis-Flex 监听器与全局异常处理在运行时串联：");
  lines.push("");
  lines.push("```mermaid");
  lines.push("flowchart LR");
  lines.push("    REQ((\"HTTP 请求\")) --> TF[\"TraceIdFilter\\n注入 MDC traceId 与响应头\"]");
  lines.push("    TF --> SAI[\"SaTokenAuthInterceptor\\n校验登录态与 client-code\"]");
  lines.push("    SAI -.检查白名单.-> AW[\"AuthWhitelist\\n登录/健康检查/文档放行\"]");
  lines.push("    SAI -.写入线程上下文.-> CTX[\"TenantContext / LoginContext\\n线程级租户与用户上下文\"]");
  lines.push("    SAI --> SIC[\"SaTokenConfig (SaInterceptor)\\n解析 @SaCheckPermission\"]");
  lines.push("    SIC -.权限回调.-> STP[\"StpInterfaceImpl\\nSa-Token 权限提供者\"]");
  lines.push("    STP --> AUTH[\"AuthServiceImpl\\n查 RBAC 角色与权限码\"]");
  lines.push("    SIC --> CTRL[\"Controller 层\\n入参 @Valid 与路由分发\"]");
  lines.push("    CTRL --> SVC[\"Service 实现层\\n业务规则与 @Transactional\"]");
  lines.push("    ITA[\"IgnoreTenantAspect\\n拦截 @IgnoreTenant\"] -.临时关闭租户过滤.-> CTX");
  lines.push("    ITA -.环绕织入.-> SVC");
  lines.push("    SVC --> MAP[\"Mapper 层 (MyBatis-Flex)\"]");
  lines.push("    MTF[\"MyTenantFactory\\n自动拼接 tenant_id\"] -.读取租户.-> CTX");
  lines.push("    MTF -.拦截 SQL.-> MAP");
  lines.push("    AFL[\"AuditFieldListener\\n自动填充审计字段\"] -.读取操作人.-> CTX");
  lines.push("    AFL -.Insert/Update 监听.-> MAP");
  lines.push("    MAP --> DB[(\"MySQL / H2 数据库\")]");
  lines.push("    CTRL -.异常抛出.-> GEH[\"GlobalExceptionHandler\\n统一转换 CommonResponse\"]");
  lines.push("    SVC -.BusinessException.-> GEH");
  lines.push("    SIC -.NotLogin / NotPermission.-> GEH");
  lines.push("```");
  lines.push("");

  // L2.2 Runtime 8-stage inventory table
  lines.push("### 2.1 请求运行时全链路 8 阶段涉及文件");
  lines.push("");
  lines.push("| 执行阶段 | 说明 | 涉及文件 |");
  lines.push("|---|---|---|");
  for (const st of data.meta.runtimeStages || []) {
    const stNodes = data.nodes
      .filter(n => n.runtimeStage === st.id)
      .sort((a, b) => a.module.localeCompare(b.module) || a.name.localeCompare(b.name));
    const listStr = stNodes.map(n => `\`${n.name}\``).join("、") || "—";
    lines.push(`| **${st.title}** | ${st.desc} | ${listStr} |`);
  }
  lines.push("");

  // L3: Sub-domain Call Graphs
  lines.push("---");
  lines.push("");
  lines.push("## L3. 核心业务域调用关系图");
  lines.push("");
  lines.push("> 箭头图例：`-->` 表示 Spring 注入调用 / 静态调用 / 实体映射；`-.实现.->` 表示实现类绑定接口；`-.AOP.->` 表示切面隐式拦截。");
  lines.push("");

  for (let idx = 0; idx < (metadata.domains || []).length; idx++) {
    const dom = metadata.domains[idx];
    const domNodeIds = new Set();

    for (const s of dom.seeds || []) {
      if (nodeMap.has(s)) domNodeIds.add(s);
    }
    for (const pfx of dom.packagePrefixes || []) {
      for (const n of data.nodes) {
        if (n.pkg === pfx || n.pkg.startsWith(pfx + ".")) {
          if (n.layer !== "param" && n.layer !== "vo_dto") {
            domNodeIds.add(n.id);
          }
        }
      }
    }

    // Expand direct Mappers (and optionally Entities) from seeds
    const initialSeeds = [...domNodeIds];
    for (const sid of initialSeeds) {
      for (const e of outByNode.get(sid) || []) {
        const tgt = nodeMap.get(e.target);
        if (!tgt) continue;
        if (dom.includeDirectMappers && tgt.layer === "mapper") domNodeIds.add(tgt.id);
        if (dom.includeDirectEntities && tgt.layer === "entity") domNodeIds.add(tgt.id);
      }
    }

    if (!domNodeIds.size) continue;

    lines.push(`### 3.${idx + 1} ${dom.title}`);
    lines.push("");
    lines.push(dom.desc);
    lines.push("");
    lines.push("```mermaid");
    lines.push("flowchart LR");

    const domNodes = [...domNodeIds]
      .map(id => nodeMap.get(id))
      .sort((a, b) => a.layer.localeCompare(b.layer) || a.name.localeCompare(b.name));

    for (const n of domNodes) {
      const shortSummary = n.summary.length > 16 ? n.summary.slice(0, 15) + "…" : n.summary;
      const shapeOpen = n.layer === "mapper" || n.layer === "entity" ? "[(\"" : "[\"";
      const shapeClose = n.layer === "mapper" || n.layer === "entity" ? "\")]" : "\"]";
      lines.push(`    ${mermaidId(n.id)}${shapeOpen}${mermaidLabel(n.name)}\\n${mermaidLabel(shortSummary)}${shapeClose}`);
    }

    const domEdges = data.edges.filter(e =>
      domNodeIds.has(e.source) &&
      domNodeIds.has(e.target) &&
      (e.kind !== "uses" || (nodeMap.get(e.source)?.layer === "domain_enum" && nodeMap.get(e.target)?.layer === "domain_enum"))
    );

    for (const e of domEdges) {
      const sId = mermaidId(e.source);
      const tId = mermaidId(e.target);
      if (e.kind === "implements") {
        lines.push(`    ${sId} -.实现.-> ${tId}`);
      } else if (e.kind === "aop") {
        lines.push(`    ${sId} -.AOP.-> ${tId}`);
      } else if (e.kind === "runtime") {
        lines.push(`    ${sId} -.运行时.-> ${tId}`);
      } else if (e.kind === "calls") {
        lines.push(`    ${sId} -->|静态调用| ${tId}`);
      } else if (e.kind === "extends") {
        lines.push(`    ${sId} -->|映射/继承| ${tId}`);
      } else {
        lines.push(`    ${sId} --> ${tId}`);
      }
    }

    // Subtle node coloring by layer
    for (const n of domNodes) {
      if (n.layer === "controller") lines.push(`    style ${mermaidId(n.id)} fill:#dbeafe,stroke:#2563eb,color:#1e3a8a`);
      else if (n.layer === "service") lines.push(`    style ${mermaidId(n.id)} fill:#ede9fe,stroke:#7c3aed,color:#4c1d95`);
      else if (n.layer === "service_impl") lines.push(`    style ${mermaidId(n.id)} fill:#f3e8ff,stroke:#6d28d9,color:#3b0764`);
      else if (n.layer === "mapper") lines.push(`    style ${mermaidId(n.id)} fill:#d1fae5,stroke:#059669,color:#065f46`);
      else if (n.layer === "entity") lines.push(`    style ${mermaidId(n.id)} fill:#ecfdf5,stroke:#047857,color:#064e3b`);
      else if (n.layer === "security" || n.layer === "infra") lines.push(`    style ${mermaidId(n.id)} fill:#ffedd5,stroke:#ea580c,color:#9a3412`);
    }

    lines.push("```");
    lines.push("");
  }

  // L4: Complete File Responsibility & Dependency Inventory
  lines.push("---");
  lines.push("");
  lines.push("## L4. 全量文件职责与依赖索引表");
  lines.push("");
  lines.push("> 覆盖全部主代码文件（点击文件名可直接跳转源码）；「主要调用 / 依赖」优先列出注入、实现、继承、静态调用与核心引用。");
  lines.push("");

  for (const m of data.modules) {
    lines.push(`### 模块：\`${m.id}\` — ${m.label}（${m.classCount} 个文件）`);
    lines.push("");
    const mPkgs = data.packages.filter(p => p.module === m.id);
    for (const p of mPkgs) {
      lines.push(`#### 包 \`${p.name}\``);
      lines.push("");
      lines.push(`> ${p.desc}`);
      lines.push("");
      lines.push("| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |");
      lines.push("|---|---|---|---|---|");

      const pkgNodes = data.nodes
        .filter(n => n.pkg === p.name)
        .sort((a, b) => a.name.localeCompare(b.name));

      for (const n of pkgNodes) {
        const relLink = `../../${n.filePath}`;
        const layerText = LAYER_ZH[n.layer] || n.layer;
        const extraTags = [];
        if (n.tableName) extraTags.push(`表 \`${n.tableName}\``);
        if (n.endpoints.length) extraTags.push(`${n.endpoints.length} 个接口`);
        if (n.annotations.includes("IgnoreTenant")) extraTags.push("`@IgnoreTenant`");
        const summaryCell = escapeMdCell(n.summary) + (extraTags.length ? `（${extraTags.join("，")}）` : "");

        const outs = formatRelSummary(outByNode.get(n.id) || [], "target", nodeMap);
        const ins = formatRelSummary(inByNode.get(n.id) || [], "source", nodeMap);

        lines.push(`| [${n.name}.java](${relLink}) | ${layerText} | ${summaryCell} | ${outs} | ${ins} |`);
      }
      lines.push("");
    }
  }

  return lines.join("\n");
}

function escapeMdCell(s) {
  return String(s || "").replace(/\|/g, "\\|").replace(/\r?\n/g, " ");
}

function formatRelSummary(edgeList, side, nodeMap) {
  if (!edgeList.length) return "—";
  const sorted = edgeList.slice().sort((a, b) => EDGE_PRIORITY[a.kind] - EDGE_PRIORITY[b.kind]);
  // Prioritize non-uses; only show uses if no stronger edges or limited preview
  const strong = sorted.filter(e => e.kind !== "uses");
  const list = strong.length ? strong : sorted;
  const shown = list.slice(0, 5).map(e => {
    const other = nodeMap.get(e[side]);
    const tag = e.kind === "implements" ? "(实现)"
      : e.kind === "aop" ? "(AOP)"
      : e.kind === "runtime" ? "(运行时)"
      : e.kind === "extends" ? "(继承/映射)"
      : "";
    return `\`${other?.name || e[side]}\`${tag}`;
  });
  const hiddenCount = edgeList.length - shown.length;
  if (hiddenCount > 0) shown.push(`等共 ${edgeList.length} 项`);
  return shown.join("、");
}

// ---------------------------------------------------------------------------
// 7. Main Execution
// ---------------------------------------------------------------------------

function main() {
  const { modules, moduleEdges } = parseMavenModules();
  const { parsedFiles, pkgJavadocs } = scanCodebase(modules);
  const edges = extractEdges(parsedFiles);
  const graphData = buildGraphData(modules, moduleEdges, parsedFiles, edges, pkgJavadocs);

  fs.mkdirSync(OUT_DIR, { recursive: true });

  // 1) Write structured JSON
  const jsonPath = path.join(OUT_DIR, "graph-data.json");
  fs.writeFileSync(jsonPath, JSON.stringify(graphData, null, 2), "utf8");

  // 2) Write layered Markdown + Mermaid doc
  const mdPath = path.join(OUT_DIR, "README.md");
  fs.writeFileSync(mdPath, generateMarkdown(graphData), "utf8");

  // 3) Write standalone offline interactive HTML
  const template = fs.readFileSync(TEMPLATE_PATH, "utf8");
  const safeJson = JSON.stringify(graphData).replace(/<\//g, "<\\/");
  const html = template
    .replace("__PAGE_TITLE__", `${graphData.meta.projectName} · 项目依赖与调用图谱`)
    .replace("__GRAPH_DATA_JSON__", safeJson);
  const htmlPath = path.join(OUT_DIR, "dependency-graph.html");
  fs.writeFileSync(htmlPath, html, "utf8");

  console.log("✔ 架构依赖图谱生成完成：");
  console.log(`  - 模块数: ${graphData.meta.totalModules}`);
  console.log(`  - 包数:   ${graphData.meta.totalPackages}`);
  console.log(`  - 类数:   ${graphData.meta.totalClasses}（核心行为类 ${graphData.meta.coreClasses}）`);
  console.log(`  - 关系数: ${graphData.meta.totalEdges}`, graphData.meta.edgeKindCounts);
  console.log(`  - 输出目录: ${path.relative(ROOT_DIR, OUT_DIR).replace(/\\/g, "/")}`);
}

main();
