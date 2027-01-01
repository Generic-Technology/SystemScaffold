#!/usr/bin/env node

import fs from 'node:fs';
import path from 'node:path';
import process from 'node:process';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const manifestPath = process.argv[2] ?? 'templates/basic_system/system.manifest.example.json';
const catalogPath = process.argv[3] ?? 'catalog/capabilities.json';

function readJson(relativePath) {
  const absolutePath = path.resolve(root, relativePath);
  try {
    return JSON.parse(fs.readFileSync(absolutePath, 'utf8'));
  } catch (error) {
    throw new Error(`无法读取 JSON 文件 ${relativePath}：${error.message}`);
  }
}

function requireFile(relativePath) {
  const stat = fs.statSync(path.resolve(root, relativePath), { throwIfNoEntry: false });
  assert(stat?.isFile(), `缺少模板文件：${relativePath}`);
}

function assert(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function assertSemver(value, field) {
  assert(typeof value === 'string' && /^\d+\.\d+\.\d+$/.test(value), `${field} 必须是 x.y.z 版本号`);
}

function assertUnique(values, field) {
  assert(new Set(values).size === values.length, `${field} 存在重复项`);
}

function validateCatalog(catalog) {
  assert(catalog && typeof catalog === 'object', '能力目录必须是对象');
  assertSemver(catalog.catalogVersion, 'catalogVersion');
  assert(Array.isArray(catalog.capabilities) && catalog.capabilities.length > 0, '能力目录不能为空');
  const ids = catalog.capabilities.map((capability) => capability.id);
  assertUnique(ids, '能力目录 id');
  for (const capability of catalog.capabilities) {
    assert(typeof capability.id === 'string' && /^[a-z][a-z0-9-]*$/.test(capability.id), `能力 id 无效：${capability.id}`);
    assert(typeof capability.name === 'string' && capability.name.length > 0, `能力 ${capability.id}.name 不能为空`);
    assertSemver(capability.version, `能力 ${capability.id}.version`);
    assert(['available', 'planned', 'deprecated'].includes(capability.status), `能力 ${capability.id}.status 无效`);
    assert(typeof capability.scope === 'string' && capability.scope.length > 0, `能力 ${capability.id}.scope 不能为空`);
    assert(typeof capability.description === 'string' && capability.description.length > 0, `能力 ${capability.id}.description 不能为空`);
    assert(Array.isArray(capability.dependencies), `能力 ${capability.id}.dependencies 必须是数组`);
    for (const dependency of capability.dependencies) {
      assert(ids.includes(dependency), `能力 ${capability.id} 依赖未声明：${dependency}`);
    }
  }
  const capabilities = new Map(catalog.capabilities.map((capability) => [capability.id, capability]));
  const visiting = new Set();
  const visited = new Set();
  function visit(id) {
    if (visiting.has(id)) {
      throw new Error(`能力依赖存在循环：${id}`);
    }
    if (visited.has(id)) {
      return;
    }
    visiting.add(id);
    for (const dependency of capabilities.get(id).dependencies) {
      visit(dependency);
    }
    visiting.delete(id);
    visited.add(id);
  }
  for (const id of capabilities.keys()) {
    visit(id);
  }
  return capabilities;
}

function validateManifest(manifest, catalog) {
  assert(manifest && typeof manifest === 'object', '系统清单必须是对象');
  assert(typeof manifest.id === 'string' && /^[a-z][a-z0-9-]*$/.test(manifest.id), 'manifest.id 无效');
  assert(typeof manifest.name === 'string' && manifest.name.length > 0, 'manifest.name 不能为空');
  assertSemver(manifest.version, 'manifest.version');
  assert(manifest.template && typeof manifest.template === 'object', 'manifest.template 必须存在');
  assert(typeof manifest.template.id === 'string' && /^[a-z][a-z0-9_]*$/.test(manifest.template.id), 'manifest.template.id 无效');
  assertSemver(manifest.template.version, 'manifest.template.version');
  const templateDirectory = path.join('templates', manifest.template.id);
  assert(fs.statSync(path.resolve(root, templateDirectory), { throwIfNoEntry: false })?.isDirectory(),
    `模板目录不存在：${templateDirectory}`);
  assert(manifest.package && typeof manifest.package === 'object', 'manifest.package 必须存在');
  assert(typeof manifest.package.group === 'string' && /^[a-z][a-z0-9_.]*$/.test(manifest.package.group), 'manifest.package.group 无效');
  assert(typeof manifest.package.name === 'string' && /^[a-z][a-z0-9-]*$/.test(manifest.package.name), 'manifest.package.name 无效');
  assert(Array.isArray(manifest.modules) && manifest.modules.length > 0, 'manifest.modules 不能为空');
  assertUnique(manifest.modules, 'manifest.modules');
  // modules 记录逻辑模块名。backend 是 Maven 聚合工程所在的目录。
  for (const module of manifest.modules) {
    assert(typeof module === 'string' && /^[a-z][a-z0-9-]*$/.test(module), `模块 id 无效：${module}`);
    if (module === 'frontend') {
      requireFile(path.join(templateDirectory, 'frontend', 'package.json'));
    } else {
      assert(module.startsWith('sys-'), `模板未提供模块：${module}`);
      requireFile(path.join(templateDirectory, 'backend', module, 'pom.xml'));
    }
  }
  if (manifest.modules.some(module => module.startsWith('sys-'))) {
    requireFile(path.join(templateDirectory, 'backend', 'pom.xml'));
  }
  assert(Array.isArray(manifest.capabilities) && manifest.capabilities.length > 0, 'manifest.capabilities 不能为空');
  assertUnique(manifest.capabilities, 'manifest.capabilities');
  for (const capabilityId of manifest.capabilities) {
    const capability = catalog.get(capabilityId);
    assert(capability, `manifest 引用了未登记的能力：${capabilityId}`);
    assert(capability.status === 'available', `能力 ${capabilityId} 当前状态为 ${capability.status}，不可用于生成`);
    for (const dependency of capability.dependencies) {
      assert(manifest.capabilities.includes(dependency), `能力 ${capabilityId} 缺少依赖：${dependency}`);
    }
  }
}

try {
  const catalog = validateCatalog(readJson(catalogPath));
  const manifest = readJson(manifestPath);
  validateManifest(manifest, catalog);
  console.log(`Manifest valid: ${manifest.id}`);
  console.log(`Template: ${manifest.template.id}@${manifest.template.version}`);
  console.log(`Modules: ${manifest.modules.length}`);
  console.log(`Capabilities: ${manifest.capabilities.join(', ')}`);
} catch (error) {
  console.error(`Manifest invalid: ${error.message}`);
  process.exitCode = 1;
}
