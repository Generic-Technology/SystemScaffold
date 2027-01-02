import { orderedResources } from '../../templates/basic_system/scripts/resource-order.mjs';

const menu = new Set(['organization', 'users', 'roles', 'audit', 'profile', 'demo', 'access', 'constructor', 'prototype']);
const columns = new Set(['id', 'owner_id', 'department_id', 'updated_at', 'tableoid', 'oid', 'xmin', 'cmin',
  'xmax', 'cmax', 'ctid', 'constructor', 'prototype']);

export function validateResources({ resources = [], capabilities, template, factory }) {
  if (factory && (template.id !== 'basic_system' || !['customer', 'supplier', 'product', 'followup', 'design']
      .every(id => resources.some(r => r.id === id)))) {
    throw new Error('工厂经营版需要基础模板与全部五个业务模块');
  }
  if (factory && resources.some(r => r.id === 'factory')) throw new Error('factory 是经营驾驶舱保留名称');
  if (resources.length && (template.id !== 'basic_system' || !capabilities.includes('crud-resource'))) {
    throw new Error('resources 需要 basic_system 的 crud-resource 能力');
  }
  if (!resources.length && capabilities.includes('crud-resource')) throw new Error('crud-resource 缺少 resources');
  const ids = new Set(menu);
  const names = new Set();
  let total = 0;
  for (const { id, name, fields } of resources) {
    if ([name, ...fields.map(f => f.label)].some(label => /[\p{Cc}\p{Cs}\p{Zl}\p{Zp}]/u.test(label))) {
      throw new Error(`模块名称与字段标签不能包含控制字符或换行 ${id}`);
    }
    if (ids.has(id) || names.has(name.trim())) throw new Error(`业务模块重复或保留 ${id} ${name}`);
    ids.add(id);
    names.add(name.trim());
    const keys = new Set(columns);
    for (const f of fields) {
      const key = id + '.' + f.name;
      if (keys.has(f.name)) throw new Error(`字段重复或保留 ${key}`);
      keys.add(f.name);
      if (f.type !== 'string' && f.length !== undefined) throw new Error(`只有字符串可设置 length ${key}`);
      if ((f.type === 'reference') !== !!f.references) throw new Error(`关联字段和 references 必须同时声明 ${key}`);
      total++;
    }
  }
  if (total > 1024) throw new Error('业务字段总数不能超过 1024');
  orderedResources(resources);
}

export function permissions(resources) {
  return resources.flatMap(({ id, fields }) => [
    ...['read', 'create', 'update', 'delete'].map(action => id + '.' + action),
    ...fields.filter(f => f.sensitive).map(f => id + '.field.' + f.name),
  ]);
}

export const factoryPermissions = ['read', 'finance', 'import', 'advance', 'approve', 'ask'].map(p => 'factory.' + p);

export function renderPermissions(manifest) {
  const group = manifest.package.group + '.application.security';
  const codes = ['audit.read', ...permissions(manifest.resources ?? [])];
  if (manifest.factory) codes.push(...factoryPermissions);
  if (manifest.capabilities.includes('demo-crud')) {
    codes.push('demo.read', 'demo.create', 'demo.update', 'demo.delete', 'demo.cost', 'demo.profit');
  }
  const file = `backend/sys-application/src/main/java/${group.replaceAll('.', '/')}/GeneratedPermissions.java`;
  return { [file]: `package ${group};

import java.util.Set;

final class GeneratedPermissions {
    private GeneratedPermissions() {}

    static final Set<String> CODES = Set.of(
            ${codes.map(code => JSON.stringify(code)).join(',\n            ')});
}
` };
}
