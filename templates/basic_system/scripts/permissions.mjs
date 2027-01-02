import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

// 仅在 verify.mjs 创建的临时系统内运行。每个客户端独立保存 Cookie。
export async function verifyPermissions({ request, login, page, open, screenshot }) {
  const control = id => page.getByTestId(id);
  const click = id => control(id).click();
  const fill = (id, value) => control(id).fill(value);
  const submit = async id => {
    await click(id + '-submit');
    await control(id + '-submit').waitFor({ state: 'hidden' });
  };
  const directory = () => request('/api/admin/directory');
  const create = async (kind, body) =>
    (await request('/api/admin/' + kind, { method: 'POST', body })).id;
  const update = (kind, id, body, status = 200) =>
    request('/api/admin/' + kind + '/' + id, { method: 'PUT', body, status });
  const { departments: [root], roles: [adminRole] } = await directory();
  const sales = await create('departments', { name: '业务部', parentId: root.id });
  await update('departments', root.id, { name: root.name, parentId: sales }, 400);
  const craft = await create('departments', { name: '生产部', parentId: root.id });
  const post = await create('positions', { name: '跟单员', departmentId: sales });
  const createRole = (name, scope, permissions, departmentIds = []) =>
    create('roles', { name, scope, permissions, departmentIds });
  const fullRead = await createRole('经营查看', 'ALL', ['demo.read']);
  const author = await createRole('记录维护', 'SELF', ['demo.read', 'demo.create', 'demo.update', 'demo.cost']);
  const department = await createRole('部门主管', 'DEPARTMENT', ['demo.read', 'demo.profit']);
  const custom = await createRole('生产复核', 'CUSTOM', ['demo.read', 'demo.create'], [craft]);
  await update('roles', author, { name: '记录维护', scope: 'ALL', permissions: ['access.manage'], departmentIds: [] }, 400);

  const secret = randomUUID();
  const staff = (username, displayName, departmentId, roleIds) => ({
    username, displayName, departmentId, positionId: departmentId === sales ? post : null, roleIds, enabled: true,
  });
  const alice = staff('alice', '李佳', sales, [author]);
  const bob = staff('bob', '周明', craft, [author]);
  const lead = staff('lead', '林主管', sales, [department]);
  const aliceId = await create('users', { ...alice, password: secret });
  const bobId = await create('users', { ...bob, password: secret });
  const leadId = await create('users', { ...lead, password: secret });
  await update('users', bobId, { ...bob, positionId: post }, 400);
  await update('users', bobId, { ...bob, enabled: 2 }, 400);
  await update('users', aliceId, { ...alice, roleIds: [adminRole.id] }, 400);
  const a = {}, b = {}, c = {};
  const salesProfile = await login(a, alice.username, secret);
  assert.equal(salesProfile.positionName, '跟单员');
  assert.equal(salesProfile.id, aliceId);
  assert.deepEqual(salesProfile.roles, ['记录维护']);
  await login(b, bob.username, secret);
  await login(c, lead.username, secret);
  await request('/api/admin/directory', { client: a, status: 403 });
  await request('/api/admin/roles', { client: a, method: 'POST', body: {}, status: 403 });
  await request('/api/audit', { client: a, status: 403 });

  const add = (client, body, status = 201) => request('/api/demos', { method: 'POST', client, body, status });
  const records = client => request('/api/demos', { client });
  const route = row => '/api/demos/' + row.id;
  const edit = (client, row, body, status = 200) => request(route(row), { method: 'PUT', client, body, status });
  await add(a, { name: '伪造归属', departmentId: craft }, 400);
  await add(a, { name: '未授权字段', profit: 1 }, 403);
  const sale = await add(a, { name: '客户打样', cost: 245.75 });
  const production = await add(b, { name: '批量生产', cost: 1200 });
  assert.equal(sale.ownerId, aliceId);
  assert.equal(sale.departmentId, sales);
  assert.equal(sale.cost, 245.75);
  assert.equal(sale.profitVisible, false);
  assert.deepEqual((await records(a)).map(row => row.id), [sale.id]);
  await request(route(production), { client: a, status: 404 });
  await edit(a, production, { name: '跨部门写入' }, 404);
  await request(route(sale), { method: 'DELETE', client: a, status: 403 });
  await edit(undefined, sale, { name: sale.name, profit: -12.5 });
  await edit(a, sale, { name: '打样复核', profit: null }, 403);
  await edit(a, sale, { name: '打样复核' });
  const managerRows = await records(c);
  assert.equal(managerRows.length, 1);
  assert.equal(managerRows[0].id, sale.id);
  assert.equal(managerRows[0].cost, null);
  assert.equal(managerRows[0].profit, -12.5);
  assert.equal((await request(route(sale))).cost, 245.75);
  assert.equal((await request(route(sale), { client: c })).costVisible, false);

  // 角色修改要在同一会话的下一次请求生效，不能将全部可读套用到编辑和成本。
  await update('users', aliceId, { ...alice, roleIds: [fullRead, author] });
  assert.equal((await records(a)).length, 2);
  const other = await request(route(production), { client: a });
  assert.equal(other.cost, null);
  assert.equal(other.editable, false);
  await edit(a, production, { name: '多角色越权' }, 403);
  await update('users', leadId, { ...lead, roleIds: [custom] });
  assert.deepEqual((await records(c)).map(row => row.id), [production.id]);
  assert.ok(!(await request('/api/auth/me', { client: c })).selfPermissions.includes('demo.create'));
  await add(c, { name: '指定范围不包含本人部门' }, 403);
  await update('roles', custom, { name: '生产复核', scope: 'CUSTOM', departmentIds: [craft], permissions: ['demo.read'] });
  assert.ok(!(await request('/api/auth/me', { client: c })).permissions.includes('demo.create'));
  // 审计也使用授予 audit.read 的角色范围，并按事件发生时的部门过滤。
  for (const [scope, departmentIds, allowed] of [
    ['SELF', [], e => e.principalId === leadId],
    ['DEPARTMENT', [], e => e.departmentId === sales],
    ['CUSTOM', [craft], e => e.departmentId === craft],
  ]) {
    await update('roles', custom, { name: '生产复核', scope, departmentIds, permissions: ['demo.read', 'audit.read'] });
    const entries = await request('/api/audit', { client: c });
    assert.ok(entries.length && entries.every(allowed), scope);
  }
  await update('roles', custom, { name: '生产复核', scope: 'CUSTOM', departmentIds: [craft], permissions: ['demo.read'] });
  console.log('多角色、四种数据范围、跨部门读写与成本利润字段权限通过。');

  await page.setViewportSize({ width: 1440, height: 900 });
  await click('nav-organization');
  await click('organization-edit');
  await fill('organization-name', '示例工厂');
  await submit('organization');
  assert.equal((await directory()).organization.name, '示例工厂');
  await control('position-row').filter({ hasText: '跟单员' }).waitFor();
  await screenshot('organization.png');
  await click('nav-roles');
  await click('role-create');
  await fill('role-name', '审计员');
  await control('role-scope').selectOption('ALL');
  await control('role-audit.read').check();
  await submit('role');
  await control('role-row').filter({ hasText: '审计员' }).waitFor();
  await screenshot('roles.png');
  await click('nav-users');
  await click('user-create');
  await fill('user-name', '陈敏');
  await fill('user-username', 'reviewer');
  await fill('user-password', secret);
  await control('user-department').selectOption(root.id);
  await page.getByRole('checkbox', { name: '审计员' }).check();
  await submit('user');
  await control('user-row').filter({ hasText: 'reviewer' }).waitFor();
  await screenshot('users.png');
  await click('logout');
  await control('login-username').waitFor();
  await open('reviewer', secret);
  await control('audit-row').first().waitFor();
  for (const id of ['nav-demo', 'nav-users', 'nav-roles', 'nav-organization']) assert.equal(await control(id).count(), 0);
  await page.goto(new URL('/#users', page.url()).href);
  await control('audit-row').first().waitFor();
  assert.equal(await control('user-create').count(), 0);
  await screenshot('audit.png');
  await click('logout');
  await control('login-username').waitFor();
  await open(lead.username, secret);
  await control('demo-row').filter({ hasText: production.name }).waitFor();
  for (const id of ['demo-edit', 'demo-delete', 'demo-create', 'nav-audit']) assert.equal(await control(id).count(), 0);
  await click('demo-view');
  await control('demo-detail').waitFor();
  assert.equal(await control('demo-detail-cost').count(), 0);
  await click('demo-cancel');
  // 角色在另一个会话里撤回。详情请求被拒绝时，刷新导航且不重试写操作。
  await update('users', leadId, { ...lead, roleIds: [] });
  await click('demo-view');
  await control('current-password').waitFor();
  assert.equal(await control('nav-demo').count(), 0);
  const replacement = randomUUID();
  await fill('current-password', secret);
  await fill('new-password', replacement);
  await fill('confirm-password', replacement);
  await click('password-submit');
  await control('login-username').waitFor();
  await request('/api/auth/me', { client: c, status: 401 });
  await login({}, lead.username, secret, 401);
  await login(c, lead.username, replacement);
  const old = { ...c };
  await request('/api/auth/logout', { client: c, method: 'POST' });
  await request('/api/auth/me', { client: old, status: 401 });
  await update('users', bobId, { ...bob, password: randomUUID() });
  await request('/api/auth/me', { client: b, status: 401 });
  await update('users', aliceId, { ...alice, enabled: false });
  await request('/api/auth/me', { client: a, status: 401 });
  await login({}, alice.username, secret, 401);
  const locked = 'login.check';
  for (let i = 0; i < 10; i++) await login({}, locked, 'short', 401);
  await login({}, locked, secret, 429);
  const audit = await request('/api/audit');
  assert.ok(audit.some(e => e.principalType === 'SYSTEM' && e.action === 'BOOTSTRAP'));
  assert.ok(audit.some(e => e.action === 'POST /api/auth/login' && e.status === 401));
  assert.ok(audit.some(e => e.principalId === aliceId && e.target === production.id && e.status === 403));
  assert.ok(audit.some(e => e.action === 'PUT /api/admin/users/{id}' && e.target === aliceId && e.detail.includes('停用')));
  const history = JSON.stringify(audit);
  for (const value of [secret, replacement, '245.75', 'password_hash', 'app_session=']) assert.ok(!history.includes(value));
  console.log('后台管理、菜单隔离、会话撤销、停用、登录及变更审计通过。');
}
