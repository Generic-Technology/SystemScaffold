import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

function client(apiUrl) {
  let cookie;
  return async (method, route, body, expected = 200) => {
    const traceId = randomUUID();
    const response = await fetch(apiUrl + route, {
      method, body: JSON.stringify(body), signal: AbortSignal.timeout(10_000),
      headers: {
        'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest',
        'X-Request-Id': traceId, ...(cookie && { Cookie: cookie }),
      },
    });
    const result = await response.json();
    assert.equal(response.status, expected, `${method} ${route} ${response.status} ${result.message}`);
    assert.equal(result.traceId, traceId);
    if (expected < 400) assert.equal(result.code, 'OK');
    else assert.equal(result.data, null);
    const session = response.headers.get('set-cookie');
    if (session) cookie = session.split(';')[0];
    return result.data;
  };
}

function sample(field, rows, edited = false) {
  switch (field.type) {
    case 'string': return (edited ? 'B-复核' : 'A-样品').slice(0, field.length ?? 120);
    case 'integer': return edited ? 0 : 12;
    case 'boolean': return !edited;
    case 'date': return edited ? '2026-03-01' : '2024-02-29';
    case 'decimal': return edited ? '-0.01' : '99999999999999.99';
    case 'reference': return rows.get(field.references).id;
    default: throw new Error('未知字段类型 ' + field.type);
  }
}

function invalid(field) {
  switch (field.type) {
    case 'string': return '字'.repeat((field.length ?? 120) + 1);
    case 'integer': return 2147483648;
    case 'boolean': return 1;
    case 'date': return '2026-02-29';
    case 'decimal': return '0.001';
    case 'reference': return randomUUID();
  }
}

// 仅在 verify 创建的临时系统中运行。使用独立的两套会话，所有业务数据均通过 API 写入和删除。
export async function runResourceApi({ apiUrl, password, restartBackend, sql }, resources) {
  if (!resources.length) return;
  const admin = client(apiUrl);
  const staff = client(apiUrl);
  const route = id => '/api/resources/' + id;
  await staff('GET', route(resources[0].id), undefined, 401);
  const profile = await admin('POST', '/api/auth/login', { username: 'admin', password });
  const role = (name, scope, permissions) => ({ name, scope, permissions, departmentIds: [] });
  const own = await admin('POST', '/api/admin/roles', role('业务验收本人', 'SELF',
    resources.flatMap(({ id, fields }) => [id + '.read', ...fields.filter(f => f.sensitive).map(f => id + '.field.' + f.name)])));
  const extra = permissions => role('业务验收授权', 'ALL', permissions);
  const access = await admin('POST', '/api/admin/roles', extra([]));
  const grant = id => admin('PUT', '/api/admin/roles/' + access.id, extra([id + '.read', id + '.update']));
  const username = 'resource.check';
  const secret = randomUUID();
  await admin('POST', '/api/admin/users', {
    username, displayName: '业务验收员', departmentId: profile.departmentId, positionId: null,
    roleIds: [own.id, access.id], enabled: true, password: secret,
  });
  await staff('POST', '/api/auth/login', { username, password: secret });

  const rows = new Map();
  for (const { id, fields } of resources) {
    const path = route(id);
    const values = Object.fromEntries(fields.map(field => [field.name, sample(field, rows)]));
    await admin('POST', path, { ...values, owner_id: randomUUID() }, 400);
    if (fields.some(field => field.required)) await admin('POST', path, {}, 400);
    for (const field of new Map(fields.map(f => [f.type, f])).values()) {
      await admin('POST', path, { ...values, [field.name]: invalid(field) }, 400);
    }
    // 仅在第一个模块上模拟事务内审计失败，验证写入随审计回滚。
    if (!rows.size) {
      sql(`ALTER TABLE sys_audit ADD CONSTRAINT resource_audit_fault
           CHECK (action NOT LIKE 'POST /api/resources/%' OR status <> 201)`);
      try {
        await admin('POST', path, values, 500);
        assert.deepEqual(await admin('GET', path), []);
        assert.ok((await admin('GET', '/api/audit')).some(e => e.action === 'POST ' + path && e.status === 500));
      } finally {
        sql('ALTER TABLE sys_audit DROP CONSTRAINT resource_audit_fault');
      }
    }
    const row = await admin('POST', path, values, 201);
    rows.set(id, row);
    assert.equal(row.ownerId, profile.id);
    assert.equal(row.departmentId, profile.departmentId);
    assert.deepEqual(row.values, values);
    assert.deepEqual(row.visibleFields.toSorted(), Object.keys(values).sort());
    assert.ok(row.editable && row.deletable);
    assert.deepEqual(await admin('GET', path), [row]);
    if (fields.some(field => field.unique)) await admin('POST', path, values, 409);
    for (const target of new Set(fields.map(f => f.references).filter(Boolean))) {
      await admin('DELETE', route(target) + '/' + rows.get(target).id, undefined, 409);
    }

    const item = path + '/' + row.id;
    await staff('POST', path, values, 403);
    assert.deepEqual(await staff('GET', path), []);
    await staff('GET', item, undefined, 404);
    // 该角色可以读写本资源的全部行，但敏感字段和关联目标仍限本人范围。
    await grant(id);
    const visible = fields.filter(f => !f.sensitive && !f.references);
    const masked = await staff('GET', item);
    assert.deepEqual(masked.visibleFields.toSorted(), visible.map(f => f.name).sort());
    assert.deepEqual(masked.values, Object.fromEntries(visible.map(f => [f.name, values[f.name]])));
    assert.ok(masked.editable && !masked.deletable);
    await staff('DELETE', item, undefined, 403);
    for (const f of fields.filter(f => f.sensitive || f.references)) {
      await staff('PUT', item, { [f.name]: values[f.name] }, 403);
    }
    const field = visible[0] ?? fields[0];
    const edit = visible.length ? staff : admin;
    values[field.name] = sample(field, rows, true);
    await edit('PUT', item, { [field.name]: values[field.name] });
    assert.deepEqual((await admin('GET', item)).values, values);
    const optional = fields.find(f => !f.required);
    if (optional) {
      const cleared = await admin('PUT', item, { [optional.name]: null });
      assert.deepEqual(cleared.values, { ...values, [optional.name]: null });
      await admin('PUT', item, { [optional.name]: values[optional.name] });
    }
    const events = await admin('GET', '/api/audit');
    assert.ok(events.some(e => e.action === 'POST ' + path && e.target === row.id && e.status === 201));
    assert.ok(events.some(e => e.target === row.id && e.status === 403));
    row.values = values;
  }

  await restartBackend();
  // 按依赖关系的逆序删除，后续浏览器验收从空列表开始。
  for (const [id, row] of [...rows].reverse()) {
    const item = route(id) + '/' + row.id;
    assert.deepEqual((await admin('GET', item)).values, row.values);
    await admin('DELETE', item);
    await admin('GET', item, undefined, 404);
    assert.deepEqual(await admin('GET', route(id)), []);
  }
  console.log(`${rows.size} 个业务模块的接口、权限、审计与重启持久化验收通过。`);
}
