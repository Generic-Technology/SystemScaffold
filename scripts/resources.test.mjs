import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { pathToFileURL } from 'node:url';
import { generateSystem, updateSystem } from './generate-system.mjs';
import { loadDefinition, root } from './validate-manifest.mjs';
import { readManaged } from './resources/managed.mjs';

const factory = path.join(root, 'examples/factory-base.json');
const blank = path.join(root, 'templates/basic_system/system.manifest.example.json');
const migrations = 'backend/sys-infra/src/main/resources/db/migration/';
const generated = 'frontend/src/generated/';
const read = file => fs.readFileSync(file, 'utf8');

function workspace(t, example = factory) {
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'module-generation-'));
  t.after(() => fs.rmSync(temp, { recursive: true, force: true }));
  const output = path.join(temp, 'system');
  const file = path.join(temp, 'definition.json');
  const manifest = JSON.parse(read(example));
  const save = () => fs.writeFileSync(file, JSON.stringify(manifest));
  const get = name => path.join(output, name);
  save();
  return { output, file, manifest, save, get };
}

for (const [name, mutate, error] of [
  ['非法模块', r => r[0].id = '../demo', /格式/],
  ['菜单冲突', r => r[0].id = 'profile', /保留/],
  ['重复模块', r => r.push(r[0]), /重复/],
  ['重复字段', r => r[2].fields.push(r[2].fields[0]), /重复/],
  ['覆盖所有者', r => r[0].fields[0].name = 'owner_id', /保留/],
  ['覆盖系统列', r => r[1].fields[0].name = 'ctid', /保留/],
  ['未实现的类型', r => r[2].fields[0].type = 'object', /type/],
  ['字段名注入', r => r[1].fields[0].name = 'id";', /格式/],
  ['控制字符', r => r[2].fields[0].label = '品\n名', /控制字符/],
  ['未声明字段属性', r => r[1].fields[0].index = true, /index/],
  ['错误的长度', r => r[1].fields[0].length = 1.5, /length/],
  ['非字符串长度', r => r[2].fields.at(-1).length = 4, /length/],
  ['非布尔属性', r => r[0].fields[0].required = 'true', /required/],
  ['缺少引用', r => delete r[2].fields[4].references, /references/],
  ['无效引用', r => r[2].fields[4].references = 'absent', /关联目标/],
  ['循环引用', r => r[1].fields.push({ name: 'part', type: 'reference', label: '配件', references: 'product' }), /循环/],
]) {
  test('拒绝' + name, t => {
    const { file, manifest, save } = workspace(t);
    mutate(manifest.resources);
    save();
    assert.throws(() => loadDefinition(file), error);
  });
}

test('工厂清单生成六个后端模块、权限、前端和有序迁移，排除示例实现', t => {
  const { output, file, manifest, save, get } = workspace(t);
  manifest.resources.reverse();
  save();
  generateSystem(file, output);
  const { files } = readManaged(output);
  const sql = read(get(migrations + 'V4__business_resources.sql'));
  assert.ok(sql.indexOf('CREATE TABLE biz_supplier') < sql.indexOf('CREATE TABLE biz_product'));
  assert.match(sql, /"supplier_id" UUID REFERENCES biz_supplier\(id\) ON DELETE RESTRICT/);
  assert.match(sql, /"code" VARCHAR\(48\) NOT NULL UNIQUE/);
  assert.match(sql, /'product.field.cost'/);
  assert.match(read(get('docs/business-resources.md')), /产品管理[\s\S]*主供应商[\s\S]*product\.field\.cost/);
  assert.doesNotMatch(read(get(migrations + 'V2__identity_and_audit.sql')), /demo\./);
  assert.deepEqual(fs.readdirSync(get(migrations)).sort(), ['V2__identity_and_audit.sql', 'V4__business_resources.sql']);
  assert.ok(!fs.existsSync(get('frontend/src/DemoPage.vue')));
  assert.doesNotMatch(read(get(generated + 'modules.ts')), /demo/i);
  const paths = Object.keys(files);
  for (const { id } of manifest.resources) {
    assert.ok(paths.includes(generated + 'resources/' + id + '.ts'));
    for (const module of manifest.modules.slice(0, 6)) {
      assert.ok(paths.some(f => f.startsWith('backend/' + module + '/') && f.includes('/r_' + id + '/')), module);
    }
  }
});

test('空工程可增量引入资源，支持预览、手写迁移、关联、权限及重复执行', t => {
  const { output, file, manifest, save, get } = workspace(t, blank);
  generateSystem(file, output);
  const baseline = readManaged(output);
  assert.equal(Object.keys(baseline.files).filter(f => f.includes('/migration/')).length, 1);
  fs.writeFileSync(get(migrations + 'V9_1__custom.sql'), 'SELECT 1;');
  const custom = get('frontend/src/custom.ts');
  fs.writeFileSync(custom, 'export const custom = 1');
  manifest.resources = JSON.parse(read(factory)).resources;
  manifest.capabilities.push('crud-resource');
  save();
  const before = updateSystem(file, output, { dryRun: true });
  assert.ok(before.created.includes(migrations + 'V10__business_resources.sql'));
  assert.deepEqual(readManaged(output), baseline);
  assert.deepEqual(updateSystem(file, output), before);
  assert.deepEqual(updateSystem(file, output), { created: [], updated: [] });
  const snapshot = read(get(migrations + 'V10__business_resources.sql'));
  const fields = manifest.resources[0].fields;
  fields[0].length = 90;
  fields[1].required = false;
  fields[2].sensitive = true;
  fields.push({ name: 'favorite', label: '常购产品', type: 'reference', references: 'product' });
  save();
  updateSystem(file, output);
  const sql = read(get(migrations + 'V11__business_resources.sql'));
  assert.match(sql, /ALTER COLUMN "code" TYPE VARCHAR\(90\)/);
  assert.match(sql, /ALTER COLUMN "name" DROP NOT NULL/);
  assert.match(sql, /'customer.field.region'/);
  assert.match(sql, /ADD COLUMN "favorite" UUID REFERENCES biz_product/);
  assert.equal(read(get(migrations + 'V10__business_resources.sql')), snapshot);
  assert.equal(read(custom), 'export const custom = 1');
  fields[0].label = '新编码';
  save();
  assert.deepEqual(updateSystem(file, output).created, []);
  assert.ok(read(get(generated + 'resources/customer.ts')).includes('新编码'));
  fs.appendFileSync(get(generated + 'modules.ts'), '// 人工改动');
  assert.throws(() => updateSystem(file, output), /手动修改/);
});

test('不能通过增量生成删除模块、破坏字段、扩大敏感信息可见范围或切换工程', t => {
  const { output, manifest, file } = workspace(t);
  generateSystem(file, output);
  const before = readManaged(output);
  for (const change of [
    m => m.resources.shift(),
    m => m.resources[0].fields.pop(),
    m => m.resources[0].fields[0].length = 10,
    m => m.resources[0].fields[0].unique = false,
    m => m.resources[0].fields[3].type = 'boolean',
    m => m.resources[2].fields.at(-1).sensitive = false,
    m => m.resources[2].fields[4].references = 'customer',
    m => m.resources[2].fields.push({ name: 'new_code', type: 'string', label: '代码', required: true }),
    m => m.resources[1].fields[3].required = true,
    m => m.capabilities.push('demo-crud'),
    m => m.package.name = 'other',
  ]) {
    const next = structuredClone(manifest);
    change(next);
    fs.writeFileSync(file, JSON.stringify(next));
    assert.throws(() => updateSystem(file, output), /不安全|不能/);
    assert.deepEqual(readManaged(output), before);
  }
});

test('demo-crud 仅在显式选择时生成', t => {
  const { output, file, manifest, save, get } = workspace(t, blank);
  manifest.capabilities.push('demo-crud');
  save();
  generateSystem(file, output);
  assert.ok(fs.existsSync(get('frontend/src/DemoPage.vue')));
  assert.match(read(get(generated + 'modules.ts')), /DemoPage/);
  assert.match(read(get(migrations + 'V1__create_demo.sql')), /CREATE TABLE demo/);
  assert.match(read(get(migrations + 'V3__demo_ownership.sql')), /ADD COLUMN owner_id/);
  assert.ok(fs.existsSync(get('scripts/demo-acceptance.mjs')));
});

test('旧版三模块升级时同步验收入口和清单规范，保留手写代码并执行经营验收', async t => {
  const { output, file, manifest, save, get } = workspace(t);
  generateSystem(file, output);
  const entry = get('scripts/acceptance.mjs');
  const schema = get('docs/system-manifest.schema.json');
  const old = read(entry).replace(/  if \(manifest\.factory\) \{[\s\S]*?\n  \}\n/, '');
  fs.writeFileSync(entry, old);
  fs.writeFileSync(schema, read(schema).replace('    "factory": {"type": "boolean"},\n', ''));
  const previous = readManaged(output);
  const manual = get('frontend/src/custom.ts');
  fs.writeFileSync(manual, 'export const custom = true');
  const edition = JSON.parse(read(path.join(root, 'examples/factory-ai-system.json')));
  manifest.resources = edition.resources;
  manifest.factory = true;
  save();
  const dry = updateSystem(file, output, { dryRun: true });
  assert.ok(dry.updated.includes('scripts/acceptance.mjs'));
  assert.ok(dry.updated.includes('docs/system-manifest.schema.json'));
  assert.equal(read(entry), old);
  fs.appendFileSync(entry, '// 自定义验收');
  assert.throws(() => updateSystem(file, output), /自定义修改/);
  assert.equal(read(entry), old + '// 自定义验收');
  assert.deepEqual(readManaged(output), previous);
  fs.writeFileSync(entry, old);
  assert.deepEqual(updateSystem(file, output), dry);
  assert.deepEqual(updateSystem(file, output), { created: [], updated: [] });
  assert.equal(read(manual), 'export const custom = true');
  assert.equal(JSON.parse(read(schema)).properties.factory.type, 'boolean');
  // 仅替换临时工程中的测试实现，以实际调用验证入口的分派顺序。
  for (const [name, fn] of [['resource-api', 'runResourceApi'], ['resource-browser', 'runResourceBrowser'],
    ['factory-acceptance', 'verifyFactory']]) {
    fs.writeFileSync(get('scripts/' + name + '.mjs'), `export function ${fn}(log) { log.push('${name}'); }`);
  }
  const calls = [];
  const { runAcceptance } = await import(pathToFileURL(entry));
  await runAcceptance(calls);
  assert.deepEqual(calls, ['resource-api', 'resource-browser', 'factory-acceptance']);
});
