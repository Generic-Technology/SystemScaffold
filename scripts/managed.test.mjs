import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { readManaged, writeManaged } from './resources/managed.mjs';

const migration = 'backend/sys-infra/src/main/resources/db/migration/';
const sql = migration + 'V4__product.sql';
const lock = 'scaffold.lock.json';
const manifest = { id: 'sample', resources: [{ id: 'product' }] };
const files = { 'src/Product.java': 'product', [sql]: 'create table product (id uuid);' };

function project(t, initialize = true) {
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'scaffold-managed-'));
  t.after(() => fs.rmSync(temp, { recursive: true, force: true }));
  const root = path.join(temp, '示例 project');
  fs.mkdirSync(root);
  if (initialize) writeManaged(root, { manifest, files, initial: true });
  return {
    root,
    read: name => fs.readFileSync(path.join(root, name), 'utf8'),
    write: (next, options) => writeManaged(root, { manifest, files: next, ...options }),
  };
}

test('预览只做预检，首次与增量生成均可重复执行', t => {
  const { root, read, write } = project(t, false);
  const preview = write(files, { initial: true, dryRun: true });
  assert.deepEqual(fs.readdirSync(root), []);
  assert.deepEqual(write(files, { initial: true }), preview);
  assert.deepEqual(preview.created, [...Object.keys(files), 'system.manifest.json', lock]);
  const before = readManaged(root);
  assert.deepEqual(before.manifest, manifest);
  assert.match(before.files[sql], /^[0-9a-f]{64}$/);
  assert.throws(() => write(files, { initial: true }), /覆盖/);
  fs.writeFileSync(path.join(root, 'src/Custom.java'), 'handwritten');
  const next = { 'src/Product.java': 'new', [migration + 'V5__size.sql']: 'alter table product add size int;' };
  const options = { manifest: { ...manifest, version: '1.1.0' }, expected: before };
  const plan = write(next, { ...options, dryRun: true });
  assert.deepEqual(readManaged(root), before);
  assert.deepEqual(plan.updated, ['src/Product.java', 'system.manifest.json', lock]);
  assert.deepEqual(write(next, options), plan);
  assert.equal(read('src/Custom.java'), 'handwritten');
  assert.equal(read(sql), files[sql]);
  assert.equal(readManaged(root).files[sql], before.files[sql]);
  assert.throws(() => write(next, options), /状态已变化/);
  assert.deepEqual(write(next, { manifest: options.manifest }), { created: [], updated: [] });
});

test('拒绝覆盖手写文件，连未列入增量计划的旧文件也检查哈希', t => {
  const { root, read, write } = project(t);
  const state = read(lock);
  const custom = path.join(root, 'src/Custom.java');
  fs.writeFileSync(custom, 'mine');
  const next = { 'src/Product.java': 'new', 'src/Custom.java': 'new' };
  for (const dryRun of [true, false]) assert.throws(() => write(next, { dryRun }), /拒绝覆盖.*Custom.java/);
  assert.equal(read('src/Product.java'), 'product');
  assert.equal(read('src/Custom.java'), 'mine');
  fs.writeFileSync(path.join(root, sql), 'edited');
  assert.throws(() => write({ 'src/Next.java': 'new' }), /修改或删除.*V4/);
  fs.unlinkSync(path.join(root, sql));
  assert.throws(() => write({}), /修改或删除.*V4/);
  assert.equal(read(lock), state);
  assert.ok(!fs.existsSync(path.join(root, 'src/Next.java')));
});

test('历史迁移只追加，检测不同文件名及等价 Flyway 版本', t => {
  const { root, write } = project(t);
  assert.throws(() => write({ [sql]: 'replace' }), /历史迁移/);
  for (const version of ['4', '04', '4.0', '4_00']) {
    assert.throws(() => write({ [migration + 'V' + version + '__other.sql']: 'new' }), /迁移版本冲突/);
  }
  fs.writeFileSync(path.join(root, migration, 'V5__manual.sql'), 'manual');
  assert.throws(() => write({ [migration + 'V5__auto.sql']: 'auto' }), /迁移版本冲突/);
  assert.throws(() => write({ [migration + 'V6__a.sql']: 'a', [migration + 'V6__b.sql']: 'b' }), /迁移版本冲突/);
});

test('拒绝非法路径、文件与目录冲突、锁文件冲突和链接', t => {
  const { root, write } = project(t);
  for (const name of ['../outside', '/outside', 'C:\\outside', 'src/../../outside', '.git/config',
    'src//file', 'src/./file', '.scaffold-write/a', lock, 'SRC/PRODUCT.java', 'src', 'src/Product.java/x']) {
    assert.throws(() => write({ [name]: 'new' }), /路径/, name);
  }
  const outside = path.join(root, '../outside');
  fs.writeFileSync(outside, 'safe');
  fs.symlinkSync(path.dirname(root), path.join(root, 'alias'), 'dir');
  fs.symlinkSync(outside, path.join(root, 'file'));
  fs.symlinkSync(path.join(root, 'missing'), path.join(root, 'bad'));
  fs.linkSync(outside, path.join(root, 'hard'));
  for (const name of ['alias/outside', 'file', 'bad', 'hard']) {
    assert.throws(() => write({ [name]: 'new' }), /链接/, name);
  }
  fs.unlinkSync(path.join(root, lock));
  fs.symlinkSync(outside, path.join(root, lock));
  assert.throws(() => readManaged(root), /链接/);
  assert.equal(fs.readFileSync(outside, 'utf8'), 'safe');
});

test('状态缺失、无效、并发写入或路径被篡改时停止', t => {
  const { root, read, write } = project(t);
  const state = JSON.parse(read(lock));
  const file = path.join(root, lock);
  fs.mkdirSync(path.join(root, '.scaffold-write'));
  assert.throws(() => write(files), /写入/);
  fs.rmdirSync(path.join(root, '.scaffold-write'));
  fs.writeFileSync(file, JSON.stringify({ ...state, manifest: {} }));
  assert.throws(() => write(files), /清单/);
  state.files['../external'] = state.files[sql];
  fs.writeFileSync(file, JSON.stringify(state));
  assert.throws(() => write(files), /路径/);
  fs.unlinkSync(file);
  assert.throws(() => write(files), /缺少/);
});

test('写入锁文件失败时恢复旧源码与清单，并清理新增的文件和目录', t => {
  const { root, read, write } = project(t);
  const previous = readManaged(root);
  const rename = fs.renameSync;
  fs.renameSync = (from, to) => {
    if (to === path.join(root, lock)) throw new Error('模拟写入失败');
    rename(from, to);
  };
  try {
    assert.throws(() => write({ 'src/Product.java': 'new', 'a/b/New.java': 'new' },
      { manifest: { ...manifest, version: '2.0.0' } }), /模拟写入失败/);
  } finally {
    fs.renameSync = rename;
  }
  assert.deepEqual(readManaged(root), previous);
  assert.equal(read('src/Product.java'), 'product');
  for (const name of ['a', '.scaffold-write']) assert.ok(!fs.existsSync(path.join(root, name)));
});
