// Dependency and single-source checks for the existing Kotlin logical modules.
// This is a lexical guard, not a Kotlin type checker. Compilation/lint remain required.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const prefix = 'com.kxin.classtable.';
const sourceDirectory = 'app/src/main/java/com/kxin/classtable';
const allowed = {
  domain: [],
  design: ['domain'],
  data: ['domain'],
  application: ['data', 'domain', 'notify', 'widget'],
  notify: ['data', 'domain'],
  widget: ['data', 'domain'],
  icon: ['data', 'domain'],
  appfunctions: ['data', 'domain'],
  ui: ['data', 'design', 'domain', 'icon', 'notify', 'widget'],
  di: ['application', 'data', 'domain', 'notify', 'widget', 'icon'],
  root: ['application', 'appfunctions', 'data', 'design', 'di', 'domain', 'icon', 'notify', 'ui', 'widget'],
};

/** Ignore comments and quoted data, retaining string tokens for preference-key checks. */
export function kotlinTokens(source) {
  const tokens = [];
  let position = 0;
  let line = 1;
  const advance = (end) => {
    line += (source.slice(position, end).match(/\n/g) ?? []).length;
    position = end;
  };
  while (position < source.length) {
    const start = position;
    const tokenLine = line;
    if (/\s/.test(source[position])) { advance(position + 1); continue; }
    if (source.startsWith('//', position)) {
      const end = source.indexOf('\n', position);
      advance(end < 0 ? source.length : end);
      continue;
    }
    if (source.startsWith('/*', position)) {
      let depth = 1;
      let end = position + 2;
      while (end < source.length && depth) {
        if (source.startsWith('/*', end)) { depth++; end += 2; }
        else if (source.startsWith('*/', end)) { depth--; end += 2; }
        else end++;
      }
      advance(end);
      continue;
    }
    const raw = source.startsWith('"""', position);
    const quote = source[position];
    if (raw || quote === '"' || quote === "'") {
      let end = position + (raw ? 3 : 1);
      const contentStart = end;
      if (raw) {
        const close = source.indexOf('"""', end);
        end = close < 0 ? source.length : close;
      } else {
        while (end < source.length && source[end] !== quote) {
          end += source[end] === '\\' ? 2 : 1;
        }
      }
      tokens.push({ kind: 'string', value: source.slice(contentStart, end), line: tokenLine, raw, quote });
      advance(Math.min(source.length, end + (raw ? 3 : 1)));
      continue;
    }
    const identifier = /^[A-Za-z_$][\w$]*/.exec(source.slice(position));
    if (identifier) {
      tokens.push({ kind: 'name', value: identifier[0], line });
      advance(position + identifier[0].length);
    } else {
      tokens.push({ kind: 'symbol', value: source[start], line });
      advance(position + 1);
    }
  }
  return tokens;
}

/** Decode actual Kotlin key values so escape spelling cannot create another owner. */
function preferenceLiteral(token) {
  if (token?.kind !== 'string' || token.quote !== '"') return null;
  let value = '';
  for (let i = 0; i < token.value.length; i++) {
    const character = token.value[i];
    if (character === '$' && /[A-Za-z_{]/.test(token.value[i + 1] ?? '')) return null;
    if (!token.raw && character === '\\') {
      const escape = token.value[++i];
      if (escape === 'u') {
        const hex = token.value.slice(i + 1, i + 5);
        if (!/^[\da-fA-F]{4}$/.test(hex)) return null;
        value += String.fromCharCode(parseInt(hex, 16));
        i += 4;
      } else {
        const escapes = { t: '\t', b: '\b', n: '\n', r: '\r', "'": "'", '"': '"', '\\': '\\', $: '$' };
        if (!Object.hasOwn(escapes, escape)) return null;
        value += escapes[escape];
      }
    } else value += character;
  }
  return value;
}

function qualifiedName(tokens, start) {
  let end = start + 1;
  let name = tokens[start].value;
  while (tokens[end]?.value === '.' && (tokens[end + 1]?.kind === 'name' || tokens[end + 1]?.value === '*')) {
    name += '.' + tokens[end + 1].value;
    end += 2;
  }
  return { name, end };
}

function moduleOf(name) {
  if (!name.startsWith(prefix)) return null;
  const segment = name.slice(prefix.length).split('.')[0];
  return /^[A-Z]/.test(segment) ? 'root' : segment;
}

/** Strongly connected components, excluding self-imports. */
export function dependencyCycles(edges) {
  const indices = new Map();
  const lows = new Map();
  const stack = [];
  const active = new Set();
  const cycles = [];
  let index = 0;
  function visit(node) {
    indices.set(node, index);
    lows.set(node, index++);
    stack.push(node);
    active.add(node);
    for (const target of edges.get(node) ?? []) {
      if (!indices.has(target)) { visit(target); lows.set(node, Math.min(lows.get(node), lows.get(target))); }
      else if (active.has(target)) lows.set(node, Math.min(lows.get(node), indices.get(target)));
    }
    if (lows.get(node) === indices.get(node)) {
      const component = [];
      let member;
      do { member = stack.pop(); active.delete(member); component.push(member); } while (member !== node);
      if (component.length > 1) cycles.push(component.sort());
    }
  }
  for (const node of [...edges.keys()].sort()) if (!indices.has(node)) visit(node);
  return cycles.sort((a, b) => a.join().localeCompare(b.join()));
}

export function analyzeSources(sources, exceptions = []) {
  const errors = [];
  const usedExceptions = new Set();
  const preferenceOwners = new Map();
  const edges = new Map();
  const enforcedEdges = new Map();
  const dependencies = [];
  const dataStoreDeclarations = [];
  if (!sources.length) errors.push('No Kotlin production sources found');
  const seenExceptions = new Set();
  for (const exception of exceptions) {
    const key = `${exception.file}:${exception.target}`;
    const exactFile = typeof exception.file === 'string' && /^(?:[A-Za-z_]\w*\/)*[A-Za-z_]\w*\.kt$/.test(exception.file);
    const exactSymbol = typeof exception.target === 'string' && /^com\.kxin\.classtable\.(?:[a-z]\w*\.)*[A-Z]\w*$/.test(exception.target);
    if (!exception.reason?.trim() || !exactFile || !exactSymbol || seenExceptions.has(key)) {
      errors.push(`Invalid or duplicate exception: ${key}`);
    }
    seenExceptions.add(key);
  }
  const addEdge = (graph, from, to) => {
    if (!graph.has(from)) graph.set(from, new Set());
    graph.get(from).add(to);
  };
  for (const { file, source } of sources) {
    const tokens = kotlinTokens(source);
    const code = tokens.filter((token) => token.kind !== 'string');
    const aliases = new Map();
    for (let i = 0; i < code.length; i++) {
      if (code[i].value !== 'import') continue;
      const imported = qualifiedName(code, i + 1);
      if (code[imported.end]?.value === 'as') aliases.set(code[imported.end + 1]?.value, imported.name.split('.').at(-1));
    }
    const packageIndex = code.findIndex((token) => token.value === 'package');
    const packageName = packageIndex < 0 ? '' : qualifiedName(code, packageIndex + 1).name;
    const from = packageName === prefix.slice(0, -1) ? 'root' : moduleOf(packageName);
    if (!Object.hasOwn(allowed, from)) { errors.push(`${file}: unknown module/package ${packageName}`); continue; }
    const expectedPackage = prefix.slice(0, -1) + (path.posix.dirname(file) === '.' ? '' : '.' + path.posix.dirname(file).replaceAll('/', '.'));
    if (packageName !== expectedPackage) errors.push(`${file}: package must be ${expectedPackage}`);

    for (let i = 0; i < code.length; i++) {
      const token = code[i];
      if (token.value === 'package') { i = qualifiedName(code, i + 1).end - 1; continue; }
      const isImport = token.value === 'import';
      const start = isImport ? i + 1 : i;
      if (start >= code.length || code[start].kind !== 'name') continue;
      const { name, end } = qualifiedName(code, start);
      if (isImport && name.endsWith('.*')) errors.push(`${file}:${token.line}: wildcard import obscures dependency ownership`);
      const externalReference = !name.startsWith(prefix) && (isImport || /^(android|androidx|dagger|javax|kotlinx|com|org|java|kotlin)\./.test(name));
      if (from === 'domain' && externalReference && (!/^(java\.|kotlin\.|org\.json\.|com\.nlf\.calendar\.)/.test(name) || /^(java\.(net|io|nio\.file)\.|java\.util\.Scanner(?:\.|$)|kotlin\.io\.)/.test(name))) {
        errors.push(`${file}:${token.line}: domain cannot depend on platform or I/O: ${name}`);
      }
      const to = moduleOf(name);
      if (!to || token.value === 'package') continue;
      // Resource references and the application-scope qualifier are composition metadata.
      if (name === prefix + 'R' || name.startsWith(prefix + 'R.') || name === prefix + 'BuildConfig' || name.startsWith(prefix + 'BuildConfig.') || name === prefix + 'di.ApplicationScope') continue;
      const crossesStorageBoundary = (from === 'ui' || file.startsWith('data/local/')) && name.startsWith(prefix + 'data.') &&
        (from === 'ui' ? name.startsWith(prefix + 'data.local.') : !name.startsWith(prefix + 'data.local.'));
      if (to === from && !crossesStorageBoundary) continue;
      const violation = !Object.hasOwn(allowed, to) || !(allowed[from].includes(to) || to === from) || crossesStorageBoundary;
      const exceptionIndex = exceptions.findIndex((entry) => entry.file === file && (entry.target === name || name.startsWith(entry.target + '.')));
      const approved = violation && exceptionIndex >= 0;
      if (approved) usedExceptions.add(exceptionIndex);
      if (violation && !approved) errors.push(`${file}:${token.line}: forbidden dependency ${from} -> ${name}`);
      dependencies.push({ file, from, to, target: name, approved });
      if (from !== to) {
        addEdge(edges, from, to);
        if (!approved) addEdge(enforcedEdges, from, to);
      }
      i = end - 1;
    }

    for (let i = 0; i < tokens.length - 2; i++) {
      const functionName = aliases.get(tokens[i].value) ?? tokens[i].value;
      if (/^(boolean|int|long|string|stringSet|float|double)PreferencesKey$/.test(functionName) && tokens[i + 1].value === '(') {
        const argumentIndex = tokens[i + 2].value === 'name' && tokens[i + 3]?.value === '=' ? i + 4 : i + 2;
        const key = preferenceLiteral(tokens[argumentIndex]);
        const afterArgument = tokens[argumentIndex + 1]?.value;
        const completeLiteral = afterArgument === ')' || (afterArgument === ',' && tokens[argumentIndex + 2]?.value === ')');
        const location = `${file}:${tokens[i].line}`;
        if (key === null || !completeLiteral) { errors.push(`${location}: preference schema keys require literal names without expressions or interpolation`); continue; }
        if (preferenceOwners.has(key)) errors.push(`${location}: duplicate preference key ${key}; owned by ${preferenceOwners.get(key)}`);
        else preferenceOwners.set(key, location);
      }
      if (functionName === 'preferencesDataStore' && tokens[i + 1].value === '(') {
        dataStoreDeclarations.push(`${file}:${tokens[i].line}`);
        if (file !== 'data/SettingsDataStore.kt') errors.push(`${file}:${tokens[i].line}: DataStore creation belongs to data/SettingsDataStore.kt`);
      }
      if (/^(PreferenceDataStoreFactory|DataStoreFactory|MultiProcessDataStoreFactory)$/.test(functionName) && tokens[i + 1].value === '.' && /^create/.test(tokens[i + 2].value)) {
        errors.push(`${file}:${tokens[i].line}: DataStore factories cannot create a parallel settings owner`);
      }
      if (/^(dataStore|preferencesDataStoreFile|dataStoreFile)$/.test(functionName) && tokens[i + 1].value === '(') {
        errors.push(`${file}:${tokens[i].line}: use the existing settings DataStore owner instead of another delegate or file`);
      }
    }
    const flatCode = code.map((token) => token.value).join(' ');
    if (file !== 'domain/Schedule.kt' && /custom(?:Start|End)Minute \? : (?:[\w$]+ \. )*periods \. getOrNull/.test(flatCode)) {
      errors.push(`${file}: use Schedule course time resolution instead of duplicating custom-time precedence`);
    }
  }
  if (dataStoreDeclarations.length > 1) errors.push(`Only one Preferences DataStore may own settings: ${dataStoreDeclarations.join(', ')}`);
  if (sources.some(({ file }) => file === 'data/SettingsDataStore.kt') && !dataStoreDeclarations.length) errors.push('Settings DataStore owner is missing its declaration');
  exceptions.forEach((entry, i) => {
    if (!usedExceptions.has(i)) errors.push(`Stale exception; remove it: ${entry.file} -> ${entry.target}`);
  });
  for (const cycle of dependencyCycles(enforcedEdges)) errors.push(`Unapproved module cycle: ${cycle.join(' <-> ')}`);
  return { errors: [...new Set(errors)], dependencies, edges, cycles: dependencyCycles(edges), preferenceOwners, files: sources.length };
}

function readSources(directory, relative = '') {
  return fs.readdirSync(directory, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name)).flatMap((entry) => {
    const file = relative ? `${relative}/${entry.name}` : entry.name;
    const absolute = path.join(directory, entry.name);
    if (entry.isDirectory()) return readSources(absolute, file);
    return entry.name.endsWith('.kt') ? [{ file, source: fs.readFileSync(absolute, 'utf8') }] : [];
  });
}

export function dependencyReport(result, exceptions) {
  const lines = ['# Kotlin 依赖地图（生成）', '', '`node tools/check-architecture.mjs --report docs/architecture/dependencies.md`', '',
    '逻辑边界由词法检查约束，不代表 Gradle 编译隔离或 Hilt 对象构造图。注释/字符串不算依赖；反射、动态加载和字符串插值中的代码需由编译及复审补充。', '',
    `扫描 ${result.files} 个生产 Kotlin 文件、${result.preferenceOwners.size} 个唯一 Preferences key。`, '', '```mermaid', 'flowchart LR'];
  for (const [from, targets] of [...result.edges].sort()) for (const to of [...targets].sort()) lines.push(`  ${from} --> ${to}`);
  lines.push('```', '', '## 已记录的依赖环', '');
  lines.push(...(result.cycles.length ? result.cycles.map((cycle) => `- ${cycle.join(' ↔ ')}（由下表的精确例外解释）`) : ['无。']));
  lines.push('', '## 精确例外', '', '| 源文件 | 依赖 | 原因 |', '| --- | --- | --- |');
  for (const entry of exceptions) lines.push(`| ${entry.file} | ${entry.target.replace(prefix, '')} | ${entry.reason} |`);
  lines.push('', '例外必须仍被实际使用；移除依赖后不删例外也会失败。禁止通配放行。', '');
  return lines.join('\n');
}

const scriptFile = fileURLToPath(import.meta.url);
if (process.argv[1] && path.resolve(process.argv[1]) === scriptFile) {
  const root = path.resolve(path.dirname(scriptFile), '..');
  const { exceptions } = JSON.parse(fs.readFileSync(path.join(root, 'tools/architecture-exceptions.json'), 'utf8'));
  const result = analyzeSources(readSources(path.join(root, sourceDirectory)), exceptions);
  const reportIndex = process.argv.indexOf('--report');
  if (reportIndex >= 0) {
    if (!process.argv[reportIndex + 1]) throw new Error('--report requires an output path');
    fs.writeFileSync(path.resolve(root, process.argv[reportIndex + 1]), dependencyReport(result, exceptions), 'utf8');
  }
  for (const error of result.errors) console.error(`FAIL ${error}`);
  console.log(`${result.errors.length ? 'FAIL' : 'PASS'} architecture: ${result.files} Kotlin files, ${result.preferenceOwners.size} unique preference keys, ${exceptions.length} explicit exceptions`);
  process.exitCode = result.errors.length ? 1 : 0;
}
