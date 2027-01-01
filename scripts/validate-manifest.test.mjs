import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const script = 'scripts/validate-manifest.mjs';
const catalog = path.join(root, 'catalog/capabilities.json');

function validate(directory, manifest) {
  return spawnSync(process.execPath, [path.join(directory, script), manifest, catalog], {
    encoding: 'utf8',
  });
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

test('清单拒绝以目录代替模块，也不能回退到平铺的后端文件', t => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'scaffold-test-'));
  t.after(() => fs.rmSync(tmp, { recursive: true, force: true }));
  fs.mkdirSync(path.join(tmp, 'scripts'));
  fs.copyFileSync(path.join(root, script), path.join(tmp, script));
  const template = path.join(tmp, 'templates/basic_system');
  const manifest = path.join(tmp, 'system.manifest.json');
  const source = path.join(root, 'templates/basic_system');
  const example = JSON.parse(fs.readFileSync(path.join(source, 'system.manifest.example.json'), 'utf8'));
  const poms = example.modules.filter(id => id.startsWith('sys-')).map(id => `backend/${id}/pom.xml`);
  for (const file of ['template.yaml', 'backend/pom.xml', ...poms, 'frontend/package.json']) {
    const location = path.join(template, file);
    fs.mkdirSync(path.dirname(location), { recursive: true });
    fs.copyFileSync(path.join(source, file), location);
  }
  fs.writeFileSync(manifest, JSON.stringify({ ...example, modules: [...example.modules, 'backend'] }));
  const invalid = validate(tmp, manifest);
  assert.equal(invalid.status, 1);
  assert.match(invalid.stderr, /backend/);

  fs.writeFileSync(manifest, JSON.stringify(example));
  assert.equal(validate(tmp, manifest).status, 0);
  for (const file of ['backend/sys-domain/pom.xml', 'backend/pom.xml', 'frontend/package.json']) {
    const location = path.join(template, file);
    const misplaced = path.join(template, file.split('/').slice(1).join('/'));
    fs.mkdirSync(path.dirname(misplaced), { recursive: true });
    fs.renameSync(location, misplaced);
    const result = validate(tmp, manifest);
    assert.equal(result.status, 1);
    assert.ok(result.stderr.includes(path.normalize(file)), result.stderr);
    fs.renameSync(misplaced, location);
  }
});
