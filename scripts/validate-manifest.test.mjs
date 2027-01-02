import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const example = 'templates/basic_system/system.manifest.example.json';
const readJson = file => JSON.parse(fs.readFileSync(path.join(root, file), 'utf8'));

function validate(directory, ...args) {
  return spawnSync(process.execPath, [path.join(directory, 'scripts/validate-manifest.mjs'), ...args], {
    encoding: 'utf8',
  });
}

function rejected(result, problem) {
  assert.equal(result.status, 1, result.stderr || result.stdout);
  assert.match(result.stderr, problem);
}

function tempDirectory(t) {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'scaffold-test-'));
  t.after(() => fs.rmSync(tmp, { recursive: true, force: true }));
  return tmp;
}

for (const id of ['basic_system', 'crm', 'wms']) {
  test(`${id} 使用独立的 backend 和 frontend`, () => {
    const template = path.join(root, 'templates', id);
    const manifest = path.join(template, 'system.manifest.example.json');
    const { modules } = JSON.parse(fs.readFileSync(manifest, 'utf8'));
    assert.ok(modules.includes('frontend'));
    assert.equal(modules.filter(name => name.startsWith('sys-')).length, 6);
    const misplaced = fs.readdirSync(template).filter(name => name === 'pom.xml' || name.startsWith('sys-'));
    assert.deepEqual(misplaced, []);
    const result = validate(root, manifest);
    assert.equal(result.status, 0, result.stderr);
  });
}

test('项目版本、坐标和模块顺序独立于模板，校验不改写输入', t => {
  const manifest = readJson(example);
  delete manifest.$schema;
  manifest.version = '3.1.4';
  manifest.modules.reverse();
  manifest.id = 'sample-app';
  manifest.package = { group: 'org.example.app', name: manifest.id };
  manifest.capabilities = manifest.capabilities.filter(id => id !== 'structured-logging');
  const file = path.join(tempDirectory(t), 'system.manifest.json');
  fs.writeFileSync(file, JSON.stringify(manifest));
  const result = validate(root, file);
  assert.equal(result.status, 0, result.stderr);
  assert.ok(result.stdout.includes(`Scaffold: ${readJson(example).scaffold_version}`));
  assert.deepEqual(JSON.parse(fs.readFileSync(file, 'utf8')), manifest);
});

for (const [name, change, problem] of [
  ...['identity', 'organization', 'access-control', 'data-scope', 'field-permissions', 'audit', 'admin-console']
    .map(cap => ['缺少 ' + cap, m => m.capabilities = m.capabilities.filter(id => id !== cap), new RegExp(cap)]),
  ['缺少脚手架版本', m => delete m.scaffold_version, /缺少 manifest.scaffold_version/],
  ['旧版模板', m => m.template.version = '0.1.0', /template.version/],
  ['缺少必需能力', m => m.capabilities = m.capabilities.filter(id => id !== 'admin-console'), /必需能力 admin-console/],
  ['模板版本不存在', m => m.template.version = '9.9.9', /version|版本/],
  ['脚手架版本不兼容', m => m.scaffold_version = '9.9.9', /scaffold_version|脚手架/],
  ['非法的包名', m => m.package.group = 'com..factory', /group/],
  ['Java 保留字', m => m.package.group = 'org.class', /package.group/],
  ['数字开头的包名', m => m.package.group = 'org.123', /package.group/],
  ['与模块重名的工程', m => m.package.name = 'sys-server', /package.name/],
  ['空白 schema 地址', m => m.$schema = '  ', /schema/],
  ['未声明的模板', m => m.template.id = 'erp', /erp|template\.yaml/],
  ['空白系统名称', m => m.name = '   ', /name/],
  ['顶层未知字段', m => m.typo = true, /typo/],
  ['模板未知字段', m => m.template.typo = true, /typo/],
  ['包未知字段', m => m.package.typo = true, /typo/],
  ['以目录代替模块', m => m.modules.push('backend'), /backend/],
  ['缺少后端模块', m => m.modules = ['frontend'], /sys-|modules/],
  ['缺少前端模块', m => m.modules = m.modules.filter(id => id !== 'frontend'), /frontend/],
  ['模块重复', m => m.modules.push('frontend'), /modules|frontend/],
  ['未登记的能力', m => m.capabilities.push('unknown-feature'), /unknown-feature/],
  ['跨模板选用能力', m => m.capabilities.push('wms-inventory-core'), /wms-inventory-core/],
  ['生成能力缺少资源', m => m.capabilities.push('crud-resource'), /crud-resource/],
  ['能力重复', m => m.capabilities.push('testing'), /capabilities|testing/],
  ['未显式选择依赖', m => m.capabilities = m.capabilities.filter(id => id !== 'testing'), /testing/],
]) {
  test(`拒绝${name}`, t => {
    const manifest = readJson(example);
    change(manifest);
    const file = path.join(tempDirectory(t), 'system.manifest.json');
    fs.writeFileSync(file, JSON.stringify(manifest));
    rejected(validate(root, file), problem);
  });
}

for (const [name, change, problem] of [
  ['脚手架版本不匹配', c => c.scaffoldVersion = '9.9.9', /scaffold|脚手架/],
  ['能力已废弃', (_, entry) => entry.status = 'deprecated', /testing|deprecated/],
  ['依赖未登记', (_, entry) => entry.dependencies = ['missing'], /missing/],
  ['能力 ID 重复', (c, entry) => c.capabilities.push(entry), /testing/],
  ['依赖重复', (_, entry) => entry.dependencies = ['configuration', 'configuration'], /configuration/],
  ['依赖未上线', (catalog, entry) => { entry.dependencies = ['crud-resource']; catalog.capabilities.find(c => c.id === 'crud-resource').status = 'planned'; }, /crud-resource|planned/],
  ['依赖成环', (_, entry) => entry.dependencies = ['java-maven-backend'], /循环|环路|cycle/],
]) {
  test(`指定能力目录时拒绝${name}`, t => {
    const catalog = readJson('catalog/capabilities.json');
    const entry = catalog.capabilities.find(c => c.id === 'testing');
    change(catalog, entry);
    const file = path.join(tempDirectory(t), 'custom.json');
    fs.writeFileSync(file, JSON.stringify(catalog));
    rejected(validate(root, example, file), problem);
  });
}

// 在隔离副本里改变模板，不改动仓库中的真实文件。
function fixture(t, ...extraDirs) {
  const tmp = tempDirectory(t);
  for (const dir of ['scripts', 'catalog', 'templates/basic_system', ...extraDirs]) {
    fs.cpSync(path.join(root, dir), path.join(tmp, dir), {
      recursive: true,
      filter: file => !['target', 'dist', 'node_modules'].includes(path.basename(file)),
    });
  }
  return tmp;
}

test('缺少工程文件时不能回退到平铺位置', t => {
  const tmp = fixture(t);
  const valid = validate(tmp);
  assert.equal(valid.status, 0, valid.stderr);
  const template = path.join(tmp, 'templates/basic_system');
  for (const file of ['backend/sys-domain/pom.xml', 'backend/pom.xml', 'frontend/package.json']) {
    const location = path.join(template, file);
    const misplaced = path.join(template, ...file.split('/').slice(1));
    fs.mkdirSync(path.dirname(misplaced), { recursive: true });
    fs.renameSync(location, misplaced);
    const result = validate(tmp);
    assert.equal(result.status, 1);
    assert.ok(result.stderr.includes(path.normalize(file)), result.stderr);
    fs.renameSync(misplaced, location);
  }
});

for (const [file, before, after, problem] of [
  ['template.yaml', 'id: basic_system', 'id: wrong_system', /wrong_system|template\.yaml/],
  ['template.yaml', 'scaffold_version: 0.4.0', 'scaffold_version: 9.9.9', /scaffold|脚手架/],
  ['template.yaml', 'kind: system_template', 'kind: system_template\nkind: business_template', /kind/],
  ['template.yaml', 'required_capabilities:\n  - admin-console', 'required_capabilities:\n  - missing', /required_capabilities/],
  ['template.yaml', '  - sys-domain', '  - sys-missing', /sys-domain|sys-missing/],
  ['template.yaml', '  - health-check', '  - missing-capability', /missing-capability/],
  ['template.yaml', '  - testing', '  - health-check', /health-check/],
  ['frontend/package.json', '"version": "0.4.0"', '"version": "0.1.0"', /frontend.*版本/],
  ['frontend/package.json', '"build":', '"start":', /scripts.build|package\.json/],
  ['frontend/package.json', '"scripts":', '"scripts": BROKEN', /package\.json/],
  ['backend/sys-api/pom.xml', '<artifactId>basic-system</artifactId>', '<artifactId>wrong-parent</artifactId>', /parent\.artifactId/],
  ['backend/pom.xml', '<module>sys-domain</module>', '<!-- <module>sys-domain</module> -->', /sys-domain/],
  ['backend/sys-domain/pom.xml', '<artifactId>sys-domain</artifactId>', '<artifactId>other</artifactId>', /artifactId|sys-domain/],
]) {
  test(`拒绝 ${file} 中的错误声明 ${after}`, t => {
    const tmp = fixture(t);
    const location = path.join(tmp, 'templates/basic_system', file);
    const source = fs.readFileSync(location, 'utf8');
    assert.ok(source.includes(before), before);
    fs.writeFileSync(location, source.replace(before, after));
    rejected(validate(tmp), problem);
  });
}

test('CRM 的基础模板也必须通过元数据和工程检查', t => {
  const tmp = fixture(t, 'templates/crm');
  const manifest = 'templates/crm/system.manifest.example.json';
  const valid = validate(tmp, manifest);
  assert.equal(valid.status, 0, valid.stderr);
  const parent = path.join(tmp, 'templates/basic_system/template.yaml');
  fs.writeFileSync(parent, fs.readFileSync(parent, 'utf8').replace('  - testing', '  - unknown-feature'));
  rejected(validate(tmp, manifest), /basic_system.*unknown-feature/);
});


test('后端父子 POM 的版本一致时仍核对模板版本', t => {
  const tmp = fixture(t);
  const { modules } = readJson(example);
  const backend = path.join(tmp, 'templates/basic_system/backend');
  for (const dir of ['', ...modules.filter(id => id !== 'frontend')]) {
    const pom = path.join(backend, dir, 'pom.xml');
    fs.writeFileSync(pom, fs.readFileSync(pom, 'utf8').replace('0.4.0-SNAPSHOT', '0.1.0-SNAPSHOT'));
  }
  rejected(validate(tmp), /backend.*版本/);
});
