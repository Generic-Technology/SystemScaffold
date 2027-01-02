import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { root, loadDefinition } from './validate-manifest.mjs';
import { generateSystem } from './generate-system.mjs';

const example = path.join(root, 'examples/factory-base.json');
const read = file => fs.readFileSync(file, 'utf8');
const json = file => JSON.parse(read(file));

function workspace(t, change = () => {}) {
  const cwd = fs.mkdtempSync(path.join(os.tmpdir(), 'generate-system-'));
  t.after(() => fs.rmSync(cwd, { recursive: true, force: true }));
  const file = path.join(cwd, '需求.json');
  const target = path.join(cwd, '独立系统 demo');
  const manifest = json(example);
  change(manifest);
  fs.writeFileSync(file, JSON.stringify(manifest));
  return { cwd, file, target, manifest };
}

function run(cwd, script, ...args) {
  return spawnSync(process.execPath, [script, ...args], { cwd, encoding: 'utf8' });
}

test('从外部工作目录使用清单，替换工程、测试、服务与产品名称', t => {
  const { cwd, file, target, manifest } = workspace(t, m => {
    m.version = '2.3.4';
    m.name = '车间 <订单> & $& %BASE_URL%';
    m.package = { name: 'plant-suite', group: 'org.example.plant' };
  });
  const before = read(file);
  fs.mkdirSync(target);
  const result = run(cwd, path.join(root, 'scripts/generate-system.mjs'), '--manifest', path.basename(file),
    '--output', path.basename(target));
  assert.equal(result.status, 0, result.stderr);
  assert.equal(before, read(file));
  const generated = path.join(target, 'system.manifest.json');
  const { manifest: saved } = loadDefinition(generated);
  assert.deepEqual(saved, { ...manifest, $schema: './docs/system-manifest.schema.json' });
  assert.ok(fs.existsSync(path.resolve(target, saved.$schema)));
  const readOutput = file => read(path.join(target, file));
  const server = 'backend/sys-server/src';
  assert.match(readOutput('backend/pom.xml'), /<artifactId>plant-suite<\/artifactId>\s*<version>2\.3\.4<\/version>/);
  assert.match(readOutput(server + '/main/java/org/example/plant/server/SystemServerApplication.java'),
    /basePackages = "org\.example\.plant\.infra"/);
  assert.match(readOutput(server + '/test/java/org/example/plant/ContractTest.java'), /package org\.example\.plant;/);
  const config = readOutput(server + '/main/resources/application.properties');
  assert.match(config, /spring\.application\.name=plant-suite/);
  assert.match(config, /logging\.structured\.format/);
  assert.ok(!fs.existsSync(path.join(target, 'backend/sys-infra/src/main/resources/db/migration/V1__create_demo.sql')));
  assert.match(readOutput('backend/sys-infra/src/main/resources/db/migration/V2__identity_and_audit.sql'), /CREATE TABLE sys_audit/);
  assert.match(readOutput('backend/sys-infra/src/main/resources/db/migration/V4__business_resources.sql'), /CREATE TABLE biz_product/);
  assert.match(readOutput(server + '/main/java/org/example/plant/server/SecurityConfiguration.java'),
    /org\.example\.plant\.application\.security\.SessionService/);
  assert.match(readOutput('deploy/.env.example'), /^APP_ADMIN_PASSWORD=$/m);
  assert.equal(JSON.parse(readOutput('frontend/src/product.json')).name, manifest.name);
  assert.ok(readOutput('frontend/index.html').includes('车间 &lt;订单&gt; &amp; $&amp; &#37;BASE_URL&#37;'));
  assert.match(readOutput('deploy/nginx.conf.example'), /plant-suite/);
  const lock = JSON.parse(readOutput('frontend/package-lock.json'));
  for (const pkg of [lock, lock.packages[''], JSON.parse(readOutput('frontend/package.json'))]) {
    assert.equal(pkg.name, 'plant-suite-frontend');
    assert.equal(pkg.version, manifest.version);
  }
  for (const file of ['template.yaml', 'system.manifest.example.json', 'backend/sys-server/target',
    'frontend/dist', 'frontend/node_modules', 'backend/sys-server/src/main/java/com/company/system']) {
    assert.ok(!fs.existsSync(path.join(target, file)), file);
  }
});

for (const [field, change, expected] of [
  ['脚手架版本', m => delete m.scaffold_version, /scaffold_version/],
  ['必需能力', m => m.capabilities = m.capabilities.filter(id => id !== 'crud-resource'), /crud-resource/],
]) {
  test(`缺少${field}时停止生成，保留原始清单`, t => {
    const { file, target, manifest } = workspace(t, change);
    assert.throws(() => generateSystem(file, target), expected);
    assert.deepEqual(json(file), manifest);
    assert.ok(!fs.existsSync(target));
  });
}

test('可选能力按清单生成，未选结构化日志时保留普通日志', t => {
  const { file, target, manifest } = workspace(t, m => {
    m.capabilities = m.capabilities.filter(id => id !== 'structured-logging');
  });
  generateSystem(file, target);
  assert.deepEqual(json(file), manifest);
  const { manifest: saved } = loadDefinition(path.join(target, 'system.manifest.json'));
  assert.equal(saved.scaffold_version, '0.4.0');
  assert.deepEqual(saved.capabilities, manifest.capabilities);
  assert.doesNotMatch(read(path.join(target, 'backend/sys-server/src/main/resources/application.properties')),
    /logging\.structured\.format/);
});

for (const id of ['crm', 'wms']) {
  test(`${id} 保留业务模板并同步应用名与后端包名`, t => {
    const { file, target } = workspace(t, m => {
      delete m.resources;
      Object.assign(m, json(path.join(root, 'templates', id, 'system.manifest.example.json')));
      m.name = '新系统';
      m.package.group = 'com.example';
    });
    generateSystem(file, target);
    assert.ok(read(path.join(target, 'frontend/index.html')).includes('<h1>新系统</h1>'));
    assert.ok(read(path.join(target, 'backend/sys-server/pom.xml')).includes('com.example.server.'));
    assert.ok(!fs.existsSync(path.join(target, 'scripts/verify.mjs')));
  });
}

test('拒绝覆盖非空目录、文件、链接和模板中的输出路径', t => {
  const { file, target, cwd } = workspace(t);
  fs.mkdirSync(target);
  const sentinel = path.join(target, '.keep');
  fs.writeFileSync(sentinel, 'keep');
  const link = path.join(cwd, 'alias');
  fs.symlinkSync(target, link, 'dir');
  for (const location of [target, sentinel, link]) {
    assert.throws(() => generateSystem(file, location), /拒绝覆盖/);
  }
  assert.equal(read(sentinel), 'keep');
  assert.deepEqual(fs.readdirSync(target), ['.keep']);
  const alias = path.join(cwd, 'template-link');
  fs.symlinkSync(path.join(root, 'templates'), alias, 'dir');
  assert.throws(() => generateSystem(file, path.join(alias, 'basic_system', 'generated')), /templates/);
});

test('无效清单不写入目标目录，工程坐标不一致时验收拒绝构建', t => {
  const { cwd, file, target } = workspace(t, m => { m.package.group = 'org.class'; });
  assert.throws(() => generateSystem(file, target), /package.group/);
  assert.ok(!fs.existsSync(target));
  generateSystem(example, target);
  const manifest = path.join(target, 'system.manifest.json');
  fs.writeFileSync(manifest, JSON.stringify({ ...json(manifest), version: '9.8.7' }));
  const result = run(cwd, path.join(root, 'scripts/verify-system.mjs'), '--system', target);
  assert.equal(result.status, 1);
  assert.match(result.stderr, /Maven 坐标/);
  const input = json(example);
  input.capabilities = input.capabilities.filter(id => id !== 'structured-logging');
  fs.writeFileSync(manifest, JSON.stringify(input));
  const logs = run(cwd, path.join(root, 'scripts/verify-system.mjs'), '--system', target);
  assert.equal(logs.status, 1);
  assert.match(logs.stderr, /结构化日志/);
});

test('模板副本排除私有配置，防止目录别名回写，复制出错不留半成品', t => {
  const { cwd, file, target } = workspace(t);
  for (const dir of ['scripts', '.gitignore', 'catalog', 'templates/basic_system']) {
    fs.cpSync(path.join(root, dir), path.join(cwd, dir), { recursive: true,
      filter: p => !['node_modules', 'target', 'dist'].includes(path.basename(p)) });
  }
  const copy = path.join(cwd, 'templates/basic_system');
  const generate = dest => run(cwd, 'scripts/generate-system.mjs', '--manifest', file, '--output', dest);
  const variants = ['frontend/.env.local', 'backup.sql', 'server.key', 'backend/application-local.properties'];
  for (const variant of variants) fs.writeFileSync(path.join(copy, variant), 'private');
  const alias = path.join(cwd, 'TEMPLATES/BASIC_SYSTEM');
  if (fs.existsSync(alias)) assert.match(generate(path.join(alias, 'generated')).stderr, /templates/);
  const result = generate(target);
  assert.equal(result.status, 0, result.stderr);
  for (const variant of variants) assert.ok(!fs.existsSync(path.join(target, variant)));
  fs.symlinkSync(file, path.join(copy, 'shortcut'));
  const bad = path.join(cwd, 'unfinished');
  assert.match(generate(bad).stderr, /链接/);
  assert.ok(!fs.existsSync(bad));
  assert.ok(!fs.readdirSync(cwd).some(name => name.startsWith('.scaffold-')));
});
