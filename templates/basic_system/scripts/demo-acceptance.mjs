import { verifyPermissions } from './permissions.mjs';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync } from 'node:fs';
import path from 'node:path';

const require = createRequire(new URL('../frontend/package.json', import.meta.url));
const { chromium } = require('playwright');
const product = JSON.parse(readFileSync(new URL('../frontend/src/product.json', import.meta.url), 'utf8'));

export async function runAcceptance({ apiUrl, webUrl, restartBackend, password, sql }) {
  const admin = {};
  async function request(route, { status = 200, method = 'GET', body, client = admin, withHeader = true } = {}) {
    const traceId = randomUUID();
    const response = await fetch(apiUrl + route, {
      method, body: JSON.stringify(body), signal: AbortSignal.timeout(10_000),
      headers: { 'Content-Type': 'application/json', 'X-Request-Id': traceId,
        ...(client.cookie && { Cookie: client.cookie }),
        ...(withHeader && { 'X-Requested-With': 'XMLHttpRequest' }) },
    });
    const result = await response.json();
    assert.equal(response.status, status, `${method} ${route} ${JSON.stringify(result)}`);
    assert.equal(response.headers.get('X-Request-Id'), traceId);
    assert.equal(result.traceId, traceId);
    if (status < 400) {
      assert.equal(result.code, 'OK');
    } else {
      assert.ok(result.code && result.code !== 'OK' && result.message);
      assert.equal(result.data, null);
    }
    const cookie = response.headers.get('set-cookie');
    if (cookie) {
      assert.match(cookie, /HttpOnly/i);
      assert.match(cookie, /SameSite=Strict/i);
      client.cookie = cookie.split(';')[0];
    }
    return result.data;
  }

  assert.equal((await request('/api/health')).status, 'UP');
  await request('/api/demos', { status: 401 });
  const login = (client, username, password, status = 200) =>
    request('/api/auth/login', { method: 'POST', body: { username, password }, client, status });
  await login({}, 'admin', randomUUID(), 401);
  const profile = await login(admin, 'admin', password);
  assert.ok(profile.permissions.includes('access.manage'));
  assert.ok((await request('/api/audit')).some(e => e.principalType === 'SYSTEM' && e.action === 'BOOTSTRAP'));
  await request('/api/demos', { method: 'POST', body: { name: '未携带请求头' }, status: 403, withHeader: false });
  for (const name of ['   ', '字'.repeat(81)]) {
    await request('/api/demos', { status: 400, method: 'POST', body: { name } });
  }
  await request('/api/demos/not-a-uuid', { status: 400 });
  assert.deepEqual(await request('/api/demos'), []);
  console.log('接口检查通过，已验证数据库健康、输入校验及请求追踪。');

  // 模拟成功审计无法持久化。业务写入也必须回滚，失败事件仍可查询。
  sql("ALTER TABLE sys_audit ADD CONSTRAINT test_audit_fault CHECK (action <> 'POST /api/demos' OR status <> 201)");
  try {
    await request('/api/demos', { status: 500, method: 'POST', body: { name: '审计故障回滚' } });
    assert.deepEqual(await request('/api/demos'), []);
    assert.ok((await request('/api/audit')).some(e => e.action === 'POST /api/demos' && e.status === 500));
  } finally {
    sql('ALTER TABLE sys_audit DROP CONSTRAINT test_audit_fault');
  }
  console.log('已验证审计写入失败时业务回滚。');

  const browser = await chromium.launch({ handleSIGINT: false, handleSIGTERM: false, handleSIGHUP: false });
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, locale: 'zh-CN' });
    page.setDefaultTimeout(10_000);
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    const testId = id => page.getByTestId(`demo-${id}`);
    const row = testId('row');
    const name = '样品入库';
    const updated = '饰品样品复核';
    const description = '核对耳环款号、颜色与数量';
    const open = async (username, secret) => {
      await page.goto(webUrl);
      if (username) {
        await page.getByTestId('login-username').waitFor();
        if (username === 'admin') await screenshot('login.png');
        await page.getByTestId('login-username').fill(username);
        await page.getByTestId('login-password').fill(secret);
        await page.getByTestId('login-submit').click();
      }
      await page.getByTestId('health-status').filter({ hasText: '服务正常' }).waitFor();
      assert.equal(await page.title(), product.name);
    };
    const screenshot = async file => {
      const dir = process.env.VERIFY_SCREENSHOT_DIR;
      if (!dir) return;
      await page.locator('.el-message').first().waitFor({ state: 'hidden' });
      mkdirSync(dir, { recursive: true });
      await page.screenshot({ path: path.join(dir, file), animations: 'disabled', fullPage: true });
    };
    await open('admin', password);
    await testId('create').click();
    await testId('name').fill(name);
    await testId('description').fill(description);
    await testId('cost').fill('128.5');
    await testId('profit').fill('56.25');
    await testId('submit').click();
    await row.filter({ hasText: name }).waitFor();
    const records = await request('/api/demos');
    assert.equal(records.length, 1);
    const [record] = records;
    assert.equal(record.name, name);
    assert.equal(record.description, description);
    const route = '/api/demos/' + record.id;
    await testId('edit').click();
    await testId('name').fill(updated);
    await testId('submit').click();
    await row.filter({ hasText: updated }).waitFor();
    await testId('search').fill('不存在的示例');
    await row.waitFor({ state: 'detached' });
    await testId('search').fill('耳环');
    await row.waitFor();
    await testId('view').click();
    await testId('detail').filter({ hasText: record.id }).waitFor();
    await testId('cancel').click();
    await testId('cancel').waitFor({ state: 'detached' });
    const saved = await request(route);
    assert.equal(saved.name, updated);
    assert.equal(saved.cost, 128.5);
    assert.equal(saved.profit, 56.25);
    assert.ok(Number.isFinite(Date.parse(saved.updatedAt)));
    await request(route, { status: 400, method: 'PUT', body: { name, description: 'x'.repeat(501) } });
    console.log('浏览器新增、编辑、筛选和详情通过，正在重启后端。');
    await restartBackend();
    assert.deepEqual(await request(route), saved);
    await open();
    await row.filter({ hasText: updated }).waitFor();
    await screenshot('desktop.png');
    await page.setViewportSize({ width: 390, height: 844 });
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth));
    await screenshot('mobile.png');
    await testId('delete').click();
    await testId('confirm-delete').click();
    await row.waitFor({ state: 'detached' });
    await request(route, { status: 404 });
    assert.deepEqual(await request('/api/demos'), []);
    console.log('重启后回读、移动端删除及删除后的 404 检查通过。');
    await verifyPermissions({ request, login, page, open, screenshot });
    assert.deepEqual(errors, []);
  } finally {
    await browser.close();
  }
}
