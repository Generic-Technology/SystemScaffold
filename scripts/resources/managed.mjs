import fs from 'node:fs';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { isDeepStrictEqual } from 'node:util';

const lock = 'scaffold.lock.json';
const temporary = '.scaffold-write';
const manifestName = 'system.manifest.json';
const migrations = 'backend/sys-infra/src/main/resources/db/migration/';
const json = value => JSON.stringify(value, null, 2) + '\n';
const digest = value => createHash('sha256').update(value).digest('hex');
const stat = file => fs.lstatSync(file, { throwIfNoEntry: false });
const object = value => value && typeof value === 'object' && !Array.isArray(value);

function checkRoot(root) {
  if (!stat(root)?.isDirectory()) throw new Error(`工程目录不存在或为链接 ${root}`);
  if (stat(path.join(root, temporary))) throw new Error(`工程正在写入或上次中断，请检查 ${temporary}`);
}

function checkNames(names) {
  const seen = new Set();
  for (const name of names) {
    const key = name.normalize('NFC').toLowerCase();
    const parts = key.split('/');
    if (/[\\:\0]/.test(name) || parts.some(part =>
      ['', '.', '..', '.git', temporary, lock].includes(part)) || seen.has(key)) {
      throw new Error(`受管文件路径非法或冲突 ${name}`);
    }
    seen.add(key);
  }
  for (const key of seen) {
    for (let dir = path.posix.dirname(key); dir !== '.'; dir = path.posix.dirname(dir)) {
      if (seen.has(dir)) throw new Error(`文件与目录路径冲突 ${key}`);
    }
  }
}

// 逐级 lstat，连悬空链接也不能作为文件或父目录。只有真正写入时才传入新建目录清单。
function inspect(root, name, createdDirs) {
  let file = root;
  const parts = name.split('/');
  for (const part of parts.slice(0, -1)) {
    file = path.join(file, part);
    const info = stat(file);
    if (info && !info.isDirectory()) throw new Error(`父目录为链接或类型无效 ${name}`);
    if (!info && createdDirs) {
      fs.mkdirSync(file);
      createdDirs.push(file);
    }
  }
  if (name.endsWith('/')) return stat(file);
  file = path.join(root, name);
  const info = stat(file);
  if (info && (!info.isFile() || info.nlink !== 1)) throw new Error(`拒绝链接或特殊文件 ${name}`);
  return info;
}

function verify(root, name, before, createdDirs) {
  const info = inspect(root, name, createdDirs);
  if (before === undefined) {
    if (info) throw new Error(`拒绝覆盖已有的非托管文件 ${name}`);
  } else if (!info || digest(fs.readFileSync(path.join(root, name))) !== before) {
    throw new Error(`受管文件已被手动修改或删除，拒绝覆盖 ${name}`);
  }
  return info;
}

export function readManaged(root) {
  checkRoot(root);
  if (!inspect(root, lock)) throw new Error(`缺少 ${lock}，无法增量生成`);
  const state = JSON.parse(fs.readFileSync(path.join(root, lock), 'utf8'));
  const { format, manifest, files } = state ?? {};
  if (format !== 1 || !object(manifest) || !object(files) || files[manifestName] !== digest(json(manifest))) {
    throw new Error(`${lock} 无效或与清单不一致`);
  }
  checkNames(Object.keys(files));
  for (const [name, hash] of Object.entries(files)) verify(root, name, hash);
  return { manifest, files };
}

// Flyway 把 V04、V4.0、V4_0 视作相同版本。手工迁移也参与冲突检查。
function checkMigrations(root, created) {
  const versions = new Map();
  function register(name) {
    const match = /^V(\d+(?:[._]\d+)*)__.+\.sql$/i.exec(path.posix.basename(name));
    if (!match) return;
    const version = match[1].split(/[._]/).map(BigInt).join('.').replace(/(\.0)+$/, '');
    if (versions.has(version)) throw new Error(`迁移版本冲突 ${name} 与 ${versions.get(version)}`);
    versions.set(version, name);
  }
  function walk(dir) {
    for (const entry of fs.readdirSync(path.join(root, dir), { withFileTypes: true })) {
      const name = dir + entry.name;
      if (entry.isSymbolicLink()) throw new Error(`迁移目录不允许链接 ${name}`);
      if (entry.isDirectory()) walk(name + '/');
      else register(name);
    }
  }
  if (inspect(root, migrations)) walk(migrations);
  created.filter(name => name.startsWith(migrations)).forEach(register);
}

function apply(root, changes) {
  const work = path.join(root, temporary);
  fs.mkdirSync(work, { mode: 0o700 });
  const undo = [];
  const dirs = [];
  let keep = false;
  try {
    for (const [index, { name, value, before }] of changes.entries()) {
      const info = verify(root, name, before, dirs);
      const target = path.join(root, name);
      const staged = path.join(work, `new-${index}`);
      fs.writeFileSync(staged, value, { flag: 'wx', mode: info?.mode });
      const backup = path.join(work, `old-${index}`);
      if (info) {
        fs.linkSync(target, backup);
        fs.renameSync(staged, target);
      } else {
        fs.linkSync(staged, target); // 目标已存在时失败，不覆盖并发新增的文件。
      }
      undo.push(() => {
        if (digest(fs.readFileSync(target)) !== digest(value)) throw new Error(`回滚时文件已变化 ${name}`);
        if (info) fs.renameSync(backup, target);
        else fs.unlinkSync(target);
      });
    }
  } catch (error) {
    const failures = [];
    for (const restore of [...undo.reverse(), ...dirs.reverse().map(dir => () => fs.rmdirSync(dir))]) {
      try { restore(); } catch (failure) { failures.push(failure); }
    }
    if (failures.length) {
      keep = true;
      throw new AggregateError([error, ...failures], `回滚未完成，保留现场 ${work}`);
    }
    throw error;
  } finally {
    if (!keep) fs.rmSync(work, { recursive: true, force: true });
  }
}

// 不在本次输入中的旧文件继续受保护，尤其不能重写历史 Flyway 迁移。
export function writeManaged(root, { manifest, files, initial = false, dryRun = false, expected, legacy = {} }) {
  checkRoot(root);
  if (!object(manifest) || !object(files) || Object.hasOwn(files, manifestName)) {
    throw new Error('生成清单或文件集合无效');
  }
  const previous = initial ? { files: {} } : readManaged(root);
  if (expected && !isDeepStrictEqual(previous, expected)) throw new Error('工程状态已变化，请重新生成');
  const changes = [];
  const hashes = new Map(Object.entries(previous.files));
  const next = { ...files, [manifestName]: json(manifest) };
  checkNames(new Set([...hashes.keys(), ...Object.keys(next)]));
  for (const [name, value] of Object.entries(next)) {
    if (typeof value !== 'string') throw new Error(`受管文件必须为文本 ${name}`);
    const hash = digest(value);
    let before = hashes.get(name);
    // 旧模板未托管的文件只有完全匹配内置发行版时才允许更新。写入前仍会再次核对摘要。
    if (!initial && !before && Object.hasOwn(legacy, name) && inspect(root, name)) {
      before = digest(fs.readFileSync(path.join(root, name)));
      if (before !== hash && !legacy[name].includes(before)) {
        throw new Error(`旧版文件含自定义修改，拒绝覆盖 ${name}，请先手动合并新版模板`);
      }
    }
    if (before === hash) continue;
    if (before && name.startsWith(migrations)) throw new Error(`禁止修改历史迁移 ${name}`);
    if (!before) verify(root, name);
    changes.push({ name, value, before });
    hashes.set(name, hash);
  }
  const result = { created: [], updated: [] };
  for (const change of changes) result[change.before ? 'updated' : 'created'].push(change.name);
  checkMigrations(root, result.created);
  if (!changes.length) return result;
  const state = { format: 1, manifest, files: Object.fromEntries([...hashes].sort(([a], [b]) => a < b ? -1 : 1)) };
  const before = initial ? undefined : digest(json({ format: 1, ...previous }));
  verify(root, lock, before);
  changes.push({ name: lock, value: json(state), before });
  result[initial ? 'created' : 'updated'].push(lock);
  if (!dryRun) apply(root, changes);
  return result;
}
