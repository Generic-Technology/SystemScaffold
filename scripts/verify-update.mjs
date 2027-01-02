// 在同一个临时库中先后启动两版独立系统，验证 Flyway 增量升级保留实例数据。
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { generateSystem, updateSystem } from './generate-system.mjs';
import { root } from './validate-manifest.mjs';
import { freePort, host, withRuntime } from '../templates/basic_system/scripts/runtime.mjs';

const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'scaffold-upgrade-'));
const system = path.join(temp, 'system');
const file = path.join(temp, 'definition.json');
const data = JSON.parse(fs.readFileSync(path.join(root, 'examples/factory-base.json'), 'utf8'));
const write = () => fs.writeFileSync(file, JSON.stringify(data));
const password = randomUUID();

function build() {
  execFileSync('mvn', ['-B', '-ntp', '-itr', '-f', 'backend/pom.xml', 'clean', 'verify'],
    { cwd: system, stdio: 'inherit', timeout: 120_000 });
}

async function verify({ launch, database }) {
  const { db } = await database();
  const port = String(await freePort());
  const url = 'http://' + host + ':' + port;
  const jar = path.join(system, 'backend/sys-server/target/sys-server-' + data.version + '.jar');
  const baseline = path.join(temp, 'base.jar');
  fs.copyFileSync(jar, baseline);
  const start = async (first, binary = jar) => {
    const server = launch('Spring Boot', 'java', ['-jar', binary], {
      ...db, APP_ADMIN_PASSWORD: first ? password : '', SERVER_ADDRESS: host, SERVER_PORT: port,
    });
    await server.ready(url + '/api/health');
    return server;
  };
  let cookie;
  async function request(route, method, body) {
    const response = await fetch(url + '/api/' + route, {
      method, body: JSON.stringify(body), signal: AbortSignal.timeout(10_000),
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest',
        ...(cookie && { Cookie: cookie }) },
    });
    if (response.headers.has('set-cookie')) cookie = response.headers.get('set-cookie').split(';')[0];
    assert.ok(response.ok, method + ' ' + route + ' ' + response.status);
    return (await response.json()).data;
  }
  const original = await start(true);
  await request('auth/login', 'POST', { username: 'admin', password });
  const row = await request('resources/product', 'POST', { code: 'R-001', name: '银色戒指', cost: '20.50' });
  await original.stop();

  const custom = path.join(system, 'frontend/src/custom.ts');
  fs.writeFileSync(custom, 'export const custom = true');
  const edition = JSON.parse(fs.readFileSync(path.join(root, 'examples/factory-ai-system.json'), 'utf8'));
  data.resources = edition.resources;
  data.factory = edition.factory;
  const product = data.resources.find(r => r.id === 'product');
  product.fields.find(f => f.name === 'code').length = 72;
  product.fields.push({ name: 'finish', label: '表面工艺', type: 'string', sensitive: true });
  data.resources.push({ id: 'sample', name: '样品', fields: [
    { name: 'product_id', label: '所属产品', type: 'reference', required: true, references: 'product' },
  ] });
  write();
  const preview = updateSystem(file, system, { dryRun: true });
  assert.ok(preview.created.some(f => f.endsWith('/V5__business_resources.sql')));
  assert.deepEqual(updateSystem(file, system), preview);
  assert.deepEqual(updateSystem(file, system), { created: [], updated: [] });
  assert.equal(fs.readFileSync(custom, 'utf8'), 'export const custom = true');
  build();
  const next = await start(false);
  const route = 'resources/product/' + row.id;
  const upgraded = await request(route, 'GET');
  assert.deepEqual(upgraded.values, { ...row.values, finish: null });
  assert.equal(upgraded.ownerId, row.ownerId);
  assert.equal(upgraded.updatedAt, row.updatedAt);
  const changed = await request(route, 'PUT', { finish: '抛光', code: 'R'.repeat(70) });
  assert.equal(changed.values.finish, '抛光');
  assert.equal(changed.values.cost, '20.50');
  const sample = await request('resources/sample', 'POST', { product_id: row.id });
  assert.equal(sample.values.product_id, row.id);
  const board = await request('factory/board', 'GET');
  assert.deepEqual(board.orders, []);
  assert.ok(board.summary);
  await next.stop();

  // 仅回切应用，保留新增的表、列和历史迁移。旧版应能继续读取共同字段。
  const prior = await start(false, baseline);
  const shared = await request(route, 'GET');
  assert.equal(shared.id, row.id);
  assert.equal(shared.values.cost, '20.50');
  assert.equal(shared.values.code, changed.values.code);
  assert.ok(!Object.hasOwn(shared.values, 'finish'));
  await prior.stop();
  await start(false);
  assert.deepEqual(await request(route, 'GET'), changed);
  assert.deepEqual(await request('resources/sample/' + sample.id, 'GET'), sample);
  assert.deepEqual((await request('factory/board', 'GET')).orders, []);
  console.log('同库切回基础版并再次启动经营版，原始与新增记录保留。');
  console.log('增量升级验收通过，原有数据和手写文件保留，经营驾驶舱、新增模块、关联、字段权限及扩容均生效。');
}

try {
  write();
  generateSystem(file, system);
  build();
  await withRuntime(verify);
} finally {
  fs.rmSync(temp, { recursive: true, force: true });
}
