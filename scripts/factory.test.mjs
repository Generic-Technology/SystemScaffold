import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { generateSystem, updateSystem } from './generate-system.mjs';
import { loadDefinition, root } from './validate-manifest.mjs';
import { readManaged } from './resources/managed.mjs';

function fixture(t) {
  const work = fs.mkdtempSync(path.join(os.tmpdir(), 'factory-extension-'));
  t.after(() => fs.rmSync(work,{recursive:true,force:true}));
  const file = path.join(work, 'project.json');
  const output = path.join(work, 'system');
  const manifest = JSON.parse(fs.readFileSync(path.join(root, 'examples/factory-ai-system.json')));
  manifest.package.group = 'org.sample.jewelry';
  const save = () => fs.writeFileSync(file, JSON.stringify(manifest));
  save();
  return { file, output, manifest, save };
}

test('经营版只能通过完整清单启用，不能指定模块路径', t => {
  const {file,manifest,save} = fixture(t);
  manifest.factory = '../untrusted';
  save();
  assert.throws(() => loadDefinition(file), /factory/);
  manifest.factory = true;
  manifest.resources.pop();
  save();
  assert.throws(() => loadDefinition(file), /五个业务模块/);
});

test('经营扩展随独立工程重定位，托管界面、验收和运维，不允许静默卸载', t => {
  const {file,output,manifest,save} = fixture(t);
  generateSystem(file, output);
  const {files} = readManaged(output);
  const read = f => fs.readFileSync(path.join(output,f), 'utf8');
  const sql = read('backend/sys-infra/src/main/resources/db/migration/V4__business_resources.sql');
  for (const table of ['batch','order_line','material','usage','preview','event']) {
    assert.ok(sql.includes('CREATE TABLE factory_' + table));
  }
  assert.match(sql, /'factory\.approve'/);
  for (const file of ['scripts/factory-acceptance.mjs','scripts/ops-release.mjs','scripts/preview.mjs','docs/factory.md',
    'frontend/src/FactoryPage.vue','frontend/public/factory-example.csv']) assert.ok(files[file],file);
  const server = 'backend/sys-server/src/main/java/org/sample/jewelry/';
  assert.match(read(server + 'apiimpl/factory/AskController.java'), /package org.sample.jewelry.apiimpl.factory/);
  assert.equal(Object.keys(files).some(f => f.includes('/com/company/system/')),false);
  assert.deepEqual(updateSystem(file, output), {created:[], updated:[]});
  manifest.factory = false;
  save();
  assert.throws(() => updateSystem(file,output), /不能移除已启用/);
});
