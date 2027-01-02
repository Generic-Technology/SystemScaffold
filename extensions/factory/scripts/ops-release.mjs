// 仅处理本机文件和回环端口。部署账号负责重启对应的 systemd 服务。
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, randomBytes } from 'node:crypto';
import {
  chmodSync, cpSync, createReadStream, lstatSync, mkdirSync, mkdtempSync, readFileSync, readdirSync,
  readlinkSync, realpathSync, renameSync, rmSync, symlinkSync, writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { basename, dirname, isAbsolute, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { freePort, host, withRuntime } from './runtime.mjs';

const project = realpathSync(fileURLToPath(new URL('../', import.meta.url)));
const { PATH, HOME, JAVA_HOME, TMPDIR, LANG } = process.env;
const env = { PATH, HOME, JAVA_HOME, TMPDIR, LANG };
const stat = path => lstatSync(path, { throwIfNoEntry: false });
process.umask(0o027);

function validId(id) {
  assert(typeof id === 'string' && /^[a-zA-Z0-9][a-zA-Z0-9._-]{0,79}$/.test(id), '无效的版本或备份编号');
  return id;
}

function directory(path, mode = 0o750) {
  if (!stat(path)) mkdirSync(path, { mode });
  const info = stat(path);
  assert(info.isDirectory() && info.uid === process.getuid() && !(info.mode & 0o022),
    '目录必须归当前账号所有，且禁止链接和其他账号写入');
  return path;
}

function command(executable, args, extra = {}) {
  const result = spawnSync(executable, args, {
    env: { ...env, ...extra }, encoding: 'utf8', timeout: 120_000, maxBuffer: 8 * 1024 * 1024,
  });
  assert(result.status === 0, executable + ' 执行失败，请核对命令、权限和本机配置');
  return result.stdout;
}

async function digest(path) {
  const info = stat(path);
  assert(info?.isFile() && info.nlink === 1, '只接受普通文件');
  const hash = createHash('sha256');
  for await (const chunk of createReadStream(path)) hash.update(chunk);
  return hash.digest('hex');
}

async function artifacts(dir) {
  const jar = join(dir, 'server.jar');
  const hashes = { 'server.jar': await digest(jar) };
  assert(command('jar', ['tf', jar]).includes('BOOT-INF/classes/'), '缺少 Spring Boot 应用');
  const dist = join(dir, 'frontend/dist');
  assert(stat(join(dir, 'frontend'))?.isDirectory() && stat(dist)?.isDirectory(), '缺少前端构建结果');
  for (const name of readdirSync(dist, { recursive: true }).sort()) {
    const file = join(dist, name);
    if (!stat(file).isDirectory()) hashes['frontend/dist/' + name] = await digest(file);
  }
  const html = readFileSync(join(dist, 'index.html'), 'utf8');
  // 同站点部署时 Vite 会在资源名前添加公共路径，如 /factory/。只允许同一绝对路径前缀。
  const refs = Array.from(html.matchAll(/(?:src|href)="([^"]+)"/g), m => m[1]);
  const assets = refs.map(ref => ref.match(/^(\/(?:[\w-]+\/)*)(assets\/[\w.-]+)$/));
  const prefix = assets[0]?.[1];
  assert(assets.some(a => a?.[2].endsWith('.js')) &&
    assets.every(a => a && a[1] === prefix && hashes['frontend/dist/' + a[2]]), '前端静态资源不完整或路径不一致');
  return hashes;
}

async function stage(root, id) {
  const releases = directory(join(root, 'releases'));
  const dest = join(releases, validId(id));
  assert(!stat(dest), '版本编号已存在，禁止覆盖');
  const target = join(project, 'backend/sys-server/target');
  const jars = readdirSync(target).filter(name => name.endsWith('.jar'));
  assert.equal(jars.length, 1, '请先 clean verify，确保仅有一个可执行 JAR');
  const work = mkdtempSync(join(releases, '.stage-'));
  try {
    for (const [source, name] of [[join(target, jars[0]), 'server.jar'], [join(project, 'frontend/dist'), 'frontend/dist']]) {
      cpSync(source, join(work, name), { recursive: true, filter(file) {
        const info = stat(file);
        assert(info?.isDirectory() || info?.isFile(), '构建产物不得含链接或特殊文件');
        return true;
      } });
    }
    writeFileSync(join(work, 'sha256.json'), JSON.stringify(await artifacts(work), null, 2) + '\n');
    // mkdtemp 默认 0700。将已校验目录开放给只读服务组。
    chmodSync(work, 0o750);
    renameSync(work, dest);
  } finally {
    rmSync(work, { recursive: true, force: true });
  }
}

function pointer(root, name) {
  const link = readlinkSync(join(root, name));
  const id = validId(link.split('/')[1]);
  assert.equal(link, 'releases/' + id, '无效的版本指针');
  return id;
}

async function verify(root, id = pointer(root, 'current')) {
  const dir = join(root, 'releases', validId(id));
  assert(stat(join(root, 'releases'))?.isDirectory() && stat(dir)?.isDirectory(), '版本目录无效');
  const checksum = join(dir, 'sha256.json');
  assert(stat(checksum)?.isFile(), '缺少校验清单');
  assert.deepEqual(await artifacts(dir), JSON.parse(readFileSync(checksum, 'utf8')), '构建产物已变化');
  return dir;
}

async function activate(root, id) {
  const lock = join(root, '.switch');
  mkdirSync(lock);
  try {
    const previous = stat(join(root, 'current')) && pointer(root, 'current');
    const next = id ?? pointer(root, 'previous');
    await verify(root, next);
    if (previous === next) return;
    function set(name, version) {
      const dest = join(root, name);
      assert(!stat(dest) || stat(dest).isSymbolicLink(), '拒绝覆盖普通文件或目录');
      symlinkSync('releases/' + version, join(lock, name));
      renameSync(join(lock, name), dest);
    }
    if (previous) set('previous', previous);
    set('current', next);
  } finally {
    rmSync(lock, { recursive: true, force: true });
  }
}

function pg(db, exe, args) {
  const match = /^jdbc:postgresql:\/\/127\.0\.0\.1:(\d{1,5})\/([a-zA-Z0-9_]+)$/.exec(db.SPRING_DATASOURCE_URL);
  const user = db.SPRING_DATASOURCE_USERNAME;
  const password = db.SPRING_DATASOURCE_PASSWORD;
  assert(match && +match[1] > 0 && +match[1] <= 65535 && user && password, '需显式提供本机 JDBC 地址、用户名和密码');
  command(exe, ['-w', '-h', host, '-p', match[1], '-U', user, '-d', match[2], ...args],
    { PGPASSWORD: password, PGCONNECT_TIMEOUT: '5' });
}

async function backup(root, db) {
  const backups = directory(join(root, 'backups'), 0o700);
  assert(!(stat(backups).mode & 0o077), '备份目录仅限所有者访问');
  const dir = mkdtempSync(join(backups, 'backup-'));
  const file = join(dir, 'database.dump');
  pg(db, 'pg_dump', ['-Fc', '--file', file]);
  command('pg_restore', ['--list', file]);
  writeFileSync(join(dir, 'sha256'), await digest(file));
  return basename(dir);
}

async function restoreTest(root, id, probe) {
  const dir = join(root, 'backups', validId(id));
  const file = join(dir, 'database.dump');
  assert(stat(join(root, 'backups'))?.isDirectory() && stat(dir)?.isDirectory() && stat(join(dir, 'sha256'))?.isFile());
  assert.equal(await digest(file), readFileSync(join(dir, 'sha256'), 'utf8'), '备份摘要不匹配');
  await withRuntime(async ({ database }) => {
    const { db, sql } = await database();
    pg(db, 'pg_restore', ['--no-owner', '--no-privileges', '--single-transaction', file]);
    sql("DO $$ BEGIN IF NOT EXISTS (SELECT FROM flyway_schema_history WHERE success) THEN RAISE EXCEPTION 'missing migrations'; END IF; END $$;");
    if (probe) sql("DO $$ BEGIN IF NOT EXISTS (SELECT FROM ops_restore_probe WHERE value = '" +
      probe + "') THEN RAISE EXCEPTION 'missing backup probe'; END IF; END $$;");
  });
}

const healthy = async response => {
  const result = await response.json();
  return result.code === 'OK' && result.data?.status === 'UP';
};

async function health(port) {
  assert(/^\d{1,5}$/.test(port) && +port > 0 && +port <= 65535, '请设置 SERVER_PORT');
  const response = await fetch('http://' + host + ':' + port + '/api/health', {
    signal: AbortSignal.timeout(5000), redirect: 'error',
  });
  assert(response.ok && await healthy(response), '后端健康检查未通过');
}

async function drill() {
  const root = mkdtempSync(join(tmpdir(), 'factory-drill-'));
  const probe = randomBytes(16).toString('hex');
  let saved;
  try {
    await stage(root, 'v1');
    await stage(root, 'v2');
    await withRuntime(async ({ database, launch }) => {
      const { db, sql } = await database();
      for (const id of ['v1', 'v2', undefined]) {
        await activate(root, id);
        const current = pointer(root, 'current');
        assert.equal(current, id ?? 'v1');
        const port = String(await freePort());
        const server = launch('Spring Boot', 'java', ['-jar', join(root, 'current/server.jar')], {
          ...db, APP_ADMIN_PASSWORD: randomBytes(24).toString('hex'), SERVER_ADDRESS: host, SERVER_PORT: port,
        });
        await server.ready('http://' + host + ':' + port + '/api/health', healthy);
        await health(port);
        console.log((id ? '启用 ' : '切回 ') + current + '，健康检查通过');
        if (!saved) {
          sql("CREATE TABLE ops_restore_probe AS SELECT '" + probe + "'::text AS value");
          saved = await backup(root, db);
        }
        await server.stop();
      }
    });
    await restoreTest(root, saved, probe);
    console.log('临时实例恢复成功，迁移历史和测试记录已核对');
  } finally {
    rmSync(root, { recursive: true, force: true });
  }
}

async function main([action, id, ...extra]) {
  const requiresId = ['stage', 'activate', 'restore-test'].includes(action);
  assert(!extra.length && requiresId === (id !== undefined), '请核对操作参数');
  if (action === 'drill') return drill();
  if (action === 'health') return health(process.env.SERVER_PORT);
  assert(['stage', 'activate', 'verify', 'rollback', 'backup', 'restore-test'].includes(action), '未知操作');
  const root = resolve(process.env.OPS_ROOT || '/');
  assert(root !== '/' && isAbsolute(process.env.OPS_ROOT), '请显式设置独立的 OPS_ROOT 绝对路径');
  const path = join(realpathSync(dirname(root)), basename(root));
  assert(!path.startsWith(project + '/') && path !== project, '运行目录须在源码目录外');
  directory(root);
  if (action === 'stage') await stage(root, id);
  if (action === 'activate') await activate(root, id);
  if (action === 'verify') await verify(root);
  if (action === 'rollback') await activate(root);
  if (action === 'backup') console.log(await backup(root, process.env));
  if (action === 'restore-test') await restoreTest(root, id);
}

try {
  await main(process.argv.slice(2));
  if (process.argv[2] !== 'backup') console.log('操作成功');
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
