import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync } from 'node:fs';
import path from 'node:path';

const require = createRequire(new URL('../frontend/package.json', import.meta.url));
const { chromium } = require('playwright');
const product = JSON.parse(readFileSync(new URL('../frontend/src/product.json', import.meta.url), 'utf8'));

export async function runAcceptance({ apiUrl, webUrl, restartBackend }) {
  async function request(route, { status = 200, method = 'GET', body } = {}) {
    const traceId = randomUUID();
    const response = await fetch(apiUrl + route, {
      method, body: JSON.stringify(body), signal: AbortSignal.timeout(10_000),
      headers: { 'Content-Type': 'application/json', 'X-Request-Id': traceId },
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
    return result.data;
  }

  assert.equal((await request('/api/health')).status, 'UP');
  for (const name of ['   ', '字'.repeat(81)]) {
    await request('/api/demos', { status: 400, method: 'POST', body: { name } });
  }
  await request('/api/demos/not-a-uuid', { status: 400 });
  assert.deepEqual(await request('/api/demos'), []);
  console.log('接口检查通过，已验证数据库健康、输入校验及请求追踪。');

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
    const open = async () => {
      await page.goto(webUrl);
      await page.getByTestId('health-status').filter({ hasText: '服务正常' }).waitFor();
      assert.equal(await page.title(), product.name);
    };
    const screenshot = async file => {
      const dir = process.env.VERIFY_SCREENSHOT_DIR;
      if (!dir) return;
      mkdirSync(dir, { recursive: true });
      await page.screenshot({ path: path.join(dir, file), animations: 'disabled', fullPage: true });
    };
    await open();
    await testId('create').click();
    await testId('name').fill(name);
    await testId('description').fill(description);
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
    assert.deepEqual(errors, []);
    console.log('重启后回读、移动端删除及删除后的 404 检查通过。');
  } finally {
    await browser.close();
  }
}
