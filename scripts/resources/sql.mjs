import fs from 'node:fs';
import path from 'node:path';
import { isDeepStrictEqual } from 'node:util';
import { permissions, factoryPermissions } from './model.mjs';
import { factorySql } from './factory.mjs';
import { orderedResources } from '../../templates/basic_system/scripts/resource-order.mjs';

const migrations = 'backend/sys-infra/src/main/resources/db/migration';
const length = field => field.length ?? 120;

function column(f) {
  const types = { string: `VARCHAR(${length(f)})`, integer: 'INTEGER', decimal: 'NUMERIC(16,2)',
    boolean: 'BOOLEAN', date: 'DATE', reference: `UUID REFERENCES biz_${f.references}(id) ON DELETE RESTRICT` };
  return `"${f.name}" ${types[f.type]}${f.required ? ' NOT NULL' : ''}${f.unique ? ' UNIQUE' : ''}`;
}

function createTable(table, fields) {
  return `CREATE TABLE ${table} (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES sys_user(id),
    department_id UUID NOT NULL REFERENCES sys_department(id),
    updated_at TIMESTAMPTZ NOT NULL,
    ${fields.map(column).join(',\n    ')}
);
CREATE INDEX ON ${table} (owner_id);
CREATE INDEX ON ${table} (department_id);
CREATE INDEX ON ${table} (updated_at DESC, id);`;
}

function alterTable(table, before, fields, statements) {
  const added = new Map(fields.map(f => [f.name, f]));
  for (const field of before.fields) {
    const next = added.get(field.name);
    const key = `${table}."${field.name}"`;
    if (!next || next.type !== field.type || next.references !== field.references ||
        !!next.unique !== !!field.unique || (!field.required && next.required) ||
        (field.sensitive && !next.sensitive) || length(next) < length(field)) {
      throw new Error(`拒绝不安全的字段变更 ${key}，请单独评审数据迁移和授权`);
    }
    const alter = `ALTER TABLE ${table} ALTER COLUMN "${field.name}"`;
    if (field.required && !next.required) statements.push(alter + ' DROP NOT NULL;');
    if (length(next) > length(field)) statements.push(`${alter} TYPE VARCHAR(${length(next)});`);
    added.delete(field.name);
  }
  for (const f of added.values()) {
    if (f.required) throw new Error(`已有模块不能直接新增必填字段 ${table}.${f.name}，需先回填数据`);
    statements.push(`ALTER TABLE ${table} ADD COLUMN ${column(f)};`);
  }
  return [...added.values()];
}

function assertCompatible(previous, manifest) {
  for (const key of ['template', 'scaffold_version', 'package', 'id', 'name', 'version', 'modules', 'capabilities']) {
    const value = m => key === 'capabilities' ? m[key].filter(c => c !== 'crud-resource').sort() : m[key];
    if (!isDeepStrictEqual(value(previous), value(manifest))) throw new Error(`增量生成不能修改 ${key}`);
  }
}

function nextVersion(root) {
  let highest = 3n;
  function scan(dir) {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      if (entry.isDirectory()) scan(path.join(dir, entry.name));
      const match = /^V(\d+)(?:[._]\d+)*__.+\.sql$/i.exec(entry.name);
      if (match && BigInt(match[1]) > highest) highest = BigInt(match[1]);
    }
  }
  scan(path.join(root, migrations));
  return highest + 1n;
}

export function renderSql(root, manifest, previous) {
  if (previous) assertCompatible(previous, manifest);
  const resources = manifest.resources ?? [];
  const prior = previous?.resources ?? [];
  const old = new Map(prior.map(r => [r.id, r]));
  const statements = [];
  for (const { id, fields } of orderedResources(resources)) {
    const table = 'biz_' + id;
    let added = fields;
    if (old.has(id)) {
      added = alterTable(table, old.get(id), fields, statements);
      old.delete(id);
    } else {
      statements.push(createTable(table, fields));
    }
    for (const f of added) {
      if (f.references && !f.unique) statements.push(`CREATE INDEX ON ${table} ("${f.name}");`);
    }
  }
  if (old.size) throw new Error(`不能移除已有模块 ${[...old.keys()].join(', ')}`);
  const existing = new Set(permissions(prior));
  const codes = permissions(resources).filter(code => !existing.has(code));
  if (previous?.factory && !manifest.factory) throw new Error('不能移除已启用的工厂经营扩展');
  if (manifest.factory && !previous?.factory) {
    statements.push(factorySql());
    codes.push(...factoryPermissions);
  }
  if (codes.length) statements.push(`INSERT INTO sys_role_permission (role_id, permission)
SELECT id, unnest(ARRAY[
    ${codes.map(code => `'${code}'`).join(',\n    ')}
]) FROM sys_role WHERE built_in ON CONFLICT DO NOTHING;`);
  if (!statements.length) return {};
  return { [`${migrations}/V${nextVersion(root)}__business_resources.sql`]: statements.join('\n\n') + '\n' };
}
