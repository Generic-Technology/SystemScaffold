#!/usr/bin/env node

import fs from 'node:fs';
import path from 'node:path';
import process from 'node:process';
import { fileURLToPath } from 'node:url';
import { validateResources } from './resources/model.mjs';
import { readTemplate, checkProject } from './template.mjs';

export const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

function readJson(relativePath) {
  const absolutePath = path.resolve(root, relativePath);
  try {
    return JSON.parse(fs.readFileSync(absolutePath, 'utf8'));
  } catch (error) {
    throw new Error(`无法读取 JSON 文件 ${relativePath}：${error.message}`);
  }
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
  const seen = new Set();
  for (const value of values) {
    assert(!seen.has(value), `${field} 存在重复项 ${value}`);
    seen.add(value);
  }
}

function validateCatalog(catalog) {
  assert(catalog && typeof catalog === 'object' && !Array.isArray(catalog), '能力目录必须是对象');
  assertSemver(catalog.catalogVersion, 'catalogVersion');
  assertSemver(catalog.scaffoldVersion, 'scaffoldVersion');
  assert(Array.isArray(catalog.capabilities) && catalog.capabilities.length > 0, '能力目录不能为空');
  const capabilities = new Map();
  for (const capability of catalog.capabilities) {
    assert(capability && typeof capability === 'object' && !Array.isArray(capability), '能力目录中的每项必须为对象');
    assert(typeof capability.id === 'string' && /^[a-z][a-z0-9-]*$/.test(capability.id), `能力 id 无效：${capability.id}`);
    assert(!capabilities.has(capability.id), `能力目录 id 重复 ${capability.id}`);
    capabilities.set(capability.id, capability);
    assert(typeof capability.name === 'string' && capability.name.trim().length > 0, `能力 ${capability.id}.name 不能为空`);
    assertSemver(capability.version, `能力 ${capability.id}.version`);
    assert(['available', 'planned', 'deprecated'].includes(capability.status), `能力 ${capability.id}.status 无效`);
    assert(typeof capability.scope === 'string' && capability.scope.trim().length > 0, `能力 ${capability.id}.scope 不能为空`);
    assert(typeof capability.description === 'string' && capability.description.trim().length > 0, `能力 ${capability.id}.description 不能为空`);
    assert(Array.isArray(capability.dependencies), `能力 ${capability.id}.dependencies 必须是数组`);
    assertUnique(capability.dependencies, `能力 ${capability.id}.dependencies`);
  }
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
    const capability = capabilities.get(id);
    for (const dependency of capability.dependencies) {
      const target = capabilities.get(dependency);
      assert(target, `能力 ${id} 依赖未声明：${dependency}`);
      assert(capability.status !== 'available' || target.status === 'available',
        `能力 ${id} 依赖的 ${dependency} 当前状态为 ${target.status}`);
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

// 仅实现仓库本地清单 schema 使用的约束。
// 清单的 $schema 是编辑器提示，不能覆盖校验规则或触发网络请求。
function validateShape(value, schema, field) {
  if (schema.type === 'object') {
    assert(value && typeof value === 'object' && !Array.isArray(value), `${field} 必须是对象`);
    for (const key of schema.required) {
      assert(Object.hasOwn(value, key), `缺少 ${field}.${key}`);
    }
    for (const [key, child] of Object.entries(value)) {
      if (!Object.hasOwn(schema.properties, key)) {
        assert(schema.additionalProperties !== false, `未知字段 ${field}.${key}`);
        continue;
      }
      validateShape(child, schema.properties[key], `${field}.${key}`);
    }
  } else if (schema.type === 'array') {
    assert(Array.isArray(value) && value.length >= (schema.minItems ?? 0), `${field} 必须是非空数组`);
    if (schema.maxItems) assert(value.length <= schema.maxItems, `${field} 最多 ${schema.maxItems} 项`);
    value.forEach((item, i) => validateShape(item, schema.items, `${field}[${i}]`));
    if (schema.uniqueItems) assertUnique(value, field);
  } else if (schema.type === 'boolean') {
    assert(typeof value === 'boolean', `${field} 必须是布尔值`);
  } else if (schema.type === 'integer') {
    assert(Number.isInteger(value) && value >= schema.minimum && value <= schema.maximum,
      `${field} 必须是 ${schema.minimum} 到 ${schema.maximum} 的整数`);
  } else {
    assert(schema.type === 'string', `不支持的清单字段类型 ${field} ${schema.type}`);
    assert(typeof value === 'string' && value.length >= (schema.minLength ?? 0), `${field} 必须为有效字符串`);
    if (schema.maxLength) assert(value.length <= schema.maxLength, `${field} 过长`);
    if (schema.enum) assert(schema.enum.includes(value), `${field} 取值不支持 ${value}`);
    if (schema.pattern) assert(new RegExp(schema.pattern).test(value), `${field} 格式无效 ${value}`);
  }
}

function validateSelection(ids, capabilities, field, offered) {
  for (const id of ids) {
    const capability = capabilities.get(id);
    assert(capability, `${field} 引用了未登记的能力 ${id}`);
    assert(capability.status === 'available', `${field} 能力 ${id} 当前状态为 ${capability.status}`);
    assert(!offered || offered.includes(id), `${field} 选择的能力 ${id} 未在当前模板的 capabilities 中提供`);
    for (const dependency of capability.dependencies) {
      assert(ids.includes(dependency), `${field} 中的能力 ${id} 缺少依赖 ${dependency}`);
    }
  }
}

function validateTemplate(id, scaffoldVersion, capabilities) {
  const directory = path.join(root, 'templates', id);
  const template = readTemplate(directory);
  const field = `${id}/template.yaml`;
  assert(template.id === id, `${field} 的 id ${template.id} 与模板目录不一致`);
  assertSemver(template.version, `${field}.version`);
  assertSemver(template.scaffold_version, `${field}.scaffold_version`);
  assert(template.scaffold_version === scaffoldVersion,
    `${field} 的 scaffold_version ${template.scaffold_version} 与能力目录 scaffoldVersion ${scaffoldVersion} 不一致`);
  if (template.kind === 'business_template') {
    const base = template.base_template;
    assert(base && /^[a-z][a-z0-9_]*$/.test(base) && base !== id, `${field}.base_template 无效 ${base}`);
  } else {
    assert(template.kind === 'system_template', `${field}.kind 无效 ${template.kind}`);
    assert(!template.base_template, `${field} 基础模板不能声明 base_template`);
  }

  const required = template.required_modules;
  assertUnique(required, `${field}.required_modules`);
  assert(required.includes('frontend') && required.some(name => name.startsWith('sys-')),
    `${field}.required_modules 必须包含 frontend 和后端模块`);
  for (const name of required) {
    assert(name === 'frontend' || /^sys-[a-z][a-z0-9-]*$/.test(name), `${field}.required_modules 中的模块无效 ${name}`);
  }
  assertUnique(template.extension_points, `${field}.extension_points`);
  assertUnique(template.capabilities, `${field}.capabilities`);
  validateSelection(template.capabilities, capabilities, `${field}.capabilities`);
  assertUnique(template.required_capabilities, `${field}.required_capabilities`);
  for (const name of template.required_capabilities) {
    assert(template.capabilities.includes(name), `${field}.required_capabilities 包含未提供的能力 ${name}`);
  }
  const { coordinates, frontend } = checkProject(directory, required);
  assert([template.version, `${template.version}-SNAPSHOT`].includes(coordinates.version),
    `${id}/backend/pom.xml 版本 ${coordinates.version} 与模板版本 ${template.version} 不一致`);
  assert(frontend.version === template.version,
    `${id}/frontend/package.json 版本 ${frontend.version} 与模板版本 ${template.version} 不一致`);
  return { ...template, coordinates };
}

// package.group 也是生成项目的 Java 根包，必须能直接写入 package 语句。
const reserved = new Set((
  'abstract assert boolean break byte case catch char class const continue default do double else enum ' +
  'extends final finally float for goto if implements import instanceof int interface long native new ' +
  'package private protected public return short static strictfp super switch synchronized this throw ' +
  'throws transient try void volatile while true false null _'
).split(' '));

function validateManifest(manifest, catalog) {
  const capabilities = validateCatalog(catalog);
  validateShape(manifest, readJson('catalog/system-manifest.schema.json'), 'manifest');
  const parts = manifest.package.group.split('.');
  assert(parts[0] !== 'java' && parts.every(part => !reserved.has(part)),
    'manifest.package.group 不能使用 java 根包或 Java 保留字');
  assert(!manifest.modules.includes(manifest.package.name), 'manifest.package.name 与子模块重名');
  const { id, version } = manifest.template;
  const template = validateTemplate(id, catalog.scaffoldVersion, capabilities);
  assert(version === template.version, `template.version 为 ${version}，${id} 当前提供 ${template.version}`);
  const scaffoldVersion = manifest.scaffold_version;
  assert(scaffoldVersion === template.scaffold_version,
    `manifest.scaffold_version 为 ${scaffoldVersion}，模板要求 ${template.scaffold_version}`);

  if (template.base_template) {
    const base = validateTemplate(template.base_template, scaffoldVersion, capabilities);
    assert(base.kind === 'system_template', `base_template ${base.id} 必须是基础模板`);
  }
  for (const name of template.required_modules) {
    assert(manifest.modules.includes(name), `manifest.modules 缺少模板必需模块 ${name}`);
  }
  for (const name of manifest.modules) {
    assert(template.required_modules.includes(name), `manifest.modules 包含模板未提供的模块 ${name}`);
  }
  validateSelection(manifest.capabilities, capabilities, 'manifest.capabilities', template.capabilities);
  const missing = template.required_capabilities.filter(id => !manifest.capabilities.includes(id));
  assert(!missing.length, `manifest.capabilities 缺少 ${id} 的必需能力 ${missing.join(', ')}`);
  validateResources(manifest);
  return { manifest, coordinates: template.coordinates };
}

export function loadDefinition(file, catalogFile = 'catalog/capabilities.json') {
  return validateManifest(readJson(file), readJson(catalogFile));
}

if (process.argv[1] && fs.existsSync(process.argv[1]) && fs.realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    const file = process.argv[2] ?? 'templates/basic_system/system.manifest.example.json';
    const { manifest } = loadDefinition(file, process.argv[3]);
    console.log(`Manifest valid: ${manifest.id}`);
    console.log(`Template: ${manifest.template.id}@${manifest.template.version}`);
    console.log(`Scaffold: ${manifest.scaffold_version}`);
    console.log(`Modules: ${manifest.modules.length}`);
    console.log(`Capabilities: ${manifest.capabilities.join(', ')}`);
  } catch (error) {
    console.error(`Manifest invalid: ${error.message}`);
    process.exitCode = 1;
  }
}
