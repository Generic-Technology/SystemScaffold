import assert from 'node:assert/strict';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import path from 'node:path';

const require = createRequire(new URL('../frontend/package.json', import.meta.url));
const { chromium } = require('playwright');

// 只有必填关联的模块必须换选目标才能测试编辑；唯一关联需要沿依赖链补足可选记录。
function additionalTargets(resources) {
  const extra = new Set();
  for (const { id, fields } of [...resources].reverse()) {
    if (fields.every(field => field.references && field.required)) extra.add(fields[0].references);
    if (extra.has(id)) {
      for (const field of fields) if (field.references && field.unique) extra.add(field.references);
    }
  }
  return extra;
}

function example(field, saved, previous) {
  switch (field.type) {
    case 'reference': {
      const targets = saved.get(field.references);
      return targets.find(row => row.id !== previous)?.id ?? targets[0].id;
    }
    case 'integer': return previous === 12 ? 18 : 12;
    case 'decimal': return previous === '128.50' ? '99999999999999.99' : '128.50';
    case 'boolean': return previous !== true;
    case 'date': return previous === '2028-02-29' ? '2028-03-01' : '2028-02-29';
    case 'string': {
      const choices = field.unique ? ['A001', 'B002'] : ['甲组', '乙组'];
      const [first, second] = choices.map(text => text.slice(0, field.length));
      return previous === first ? second : first;
    }
  }
}

async function fill(input, field, value) {
  if (field.references || field.type === 'boolean') await input.selectOption(String(value ?? ''));
  else await input.fill(String(value));
}

async function submit(page, button, method, route) {
  const [response] = await Promise.all([
    page.waitForResponse(r => r.request().method() === method && new URL(r.url()).pathname === route),
    button.click(),
  ]);
  const result = await response.json();
  assert.equal(response.status(), method === 'POST' ? 201 : 200, `${method} ${route}: ${result.message}`);
  assert.equal(result.code, 'OK');
  await button.waitFor({ state: 'detached' });
  return result.data;
}

async function screenshot(page, name) {
  const dir = process.env.VERIFY_SCREENSHOT_DIR;
  if (!dir) return;
  await page.locator('.el-message').first().waitFor({ state: 'hidden' });
  mkdirSync(dir, { recursive: true });
  await page.screenshot({ path: path.join(dir, name + '.png'), animations: 'disabled', fullPage: true });
}

// 调用方按依赖顺序提供已验证的资源清单。仅在验收脚本创建的临时系统中执行。
export async function runResourceBrowser({ webUrl, password }, resources) {
  if (!resources.length) return;
  const browser = await chromium.launch({ handleSIGINT: false, handleSIGTERM: false, handleSIGHUP: false });
  try {
    const desktop = { width: 1440, height: 900 };
    const page = await browser.newPage({ viewport: desktop, locale: 'zh-CN' });
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    page.setDefaultTimeout(10_000);
    await page.goto(webUrl);
    const control = key => page.getByTestId(key);
    await control('login-username').fill('admin');
    await control('login-password').fill(password);
    await control('login-submit').click();
    await control('health-status').filter({ hasText: '服务正常' }).waitFor();

    // 在角色编辑器检查权限联动，关闭弹窗时不提交角色。
    await control('nav-roles').click();
    await control('role-create').click();
    await control('role-name').waitFor();
    for (const { id, fields } of resources) {
      const read = control('role-' + id + '.read');
      const sensitive = fields.find(field => field.sensitive);
      const grant = control('role-' + id + (sensitive ? '.field.' + sensitive.name : '.update'));
      await grant.check();
      assert.ok(await read.isChecked());
      await read.uncheck();
      assert.ok(!await grant.isChecked());
    }
    await page.keyboard.press('Escape');
    await control('role-name').waitFor({ state: 'detached' });

    const saved = new Map();
    const extra = additionalTargets(resources);
    for (const { id, fields } of resources) {
      const route = '/api/resources/' + id;
      const item = key => control(id + '-' + key);
      const input = field => item('field-' + field.name);
      await control('nav-' + id).click();
      await item('search').waitFor();
      assert.equal(await item('row').count(), 0);
      const create = async previous => {
        await item('create').click();
        const values = {};
        for (const field of fields) {
          const value = example(field, saved, previous?.[field.name]);
          await fill(input(field), field, value);
          values[field.name] = value;
        }
        const row = await submit(page, item('submit'), 'POST', route);
        assert.deepEqual(row.values, values);
        return row;
      };
      const row = await create();
      await item('row').waitFor();
      await item('edit').click();
      const field = fields.find(f => !f.references) ?? fields.find(f => !f.required) ?? fields[0];
      const change = field.references && !field.required ? null : example(field, saved, row.values[field.name]);
      await fill(input(field), field, change);
      const updated = await submit(page, item('submit'), 'PUT', route + '/' + row.id);
      assert.deepEqual(updated.values, { ...row.values, [field.name]: change });

      await item('search').fill('missing-' + row.id);
      await item('row').waitFor({ state: 'detached' });
      await item('search').fill(row.id);
      await item('view').click();
      await item('detail').filter({ hasText: row.id }).waitFor();
      for (const f of fields) {
        const value = updated.values[f.name];
        const text = await item('detail-' + f.name).innerText();
        if (f.references && value) assert.ok(text && text !== value && text !== '关联记录不可用');
        else assert.equal(text, value == null ? '—' : f.type === 'boolean' ? value ? '是' : '否' : String(value));
      }
      await item('cancel').click();
      await item('cancel').waitFor({ state: 'detached' });
      await item('search').clear();
      await screenshot(page, id + '-desktop');
      await page.setViewportSize({ width: 390, height: 844 });
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth));
      await screenshot(page, id + '-mobile');
      await page.setViewportSize(desktop);
      const rows = [updated];
      if (extra.has(id)) rows.push(await create(updated.values));
      saved.set(id, rows);
    }
    for (const [id, rows] of [...saved].reverse()) {
      await control('nav-' + id).click();
      for (const row of rows) {
        await control(id + '-search').fill(row.id);
        await control(id + '-delete').click();
        await submit(page, control(id + '-confirm-delete'), 'DELETE', '/api/resources/' + id + '/' + row.id);
        await control(id + '-row').waitFor({ state: 'detached' });
      }
      await control(id + '-search').clear();
      assert.equal(await control(id + '-row').count(), 0);
    }
    assert.deepEqual(errors, []);
    console.log(`${resources.length} 个业务模块的浏览器增删改查、搜索及移动端布局检查通过。`);
  } finally {
    await browser.close();
  }
}
