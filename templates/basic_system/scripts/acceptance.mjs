import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { orderedResources } from './resource-order.mjs';

const file = new URL('../system.manifest.json', import.meta.url);
// 模板本身保留演示注册，独立工程仅运行所选模块的验收。
const manifest = existsSync(file) ? JSON.parse(readFileSync(file, 'utf8')) : { capabilities: ['demo-crud'] };

async function verifyConsole({ password, webUrl, restartBackend, sql }) {
  const { chromium } = createRequire(new URL('../frontend/package.json', import.meta.url))('playwright');
  const browser = await chromium.launch({ handleSIGINT: false, handleSIGTERM: false, handleSIGHUP: false });
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(10_000);
    await page.goto(webUrl);
    await page.getByTestId('login-username').fill('admin');
    await page.getByTestId('login-password').fill(password);
    await page.getByTestId('login-submit').click();
    await page.getByTestId('nav-organization').waitFor();
    assert.equal(await page.getByTestId('nav-demo').count(), 0);
    sql("DO $$ BEGIN IF to_regclass('public.demo') IS NOT NULL OR EXISTS (SELECT 1 FROM sys_role_permission WHERE permission LIKE 'demo.%') THEN RAISE EXCEPTION 'unexpected demo'; END IF; END $$;");
    await restartBackend();
    await page.reload();
    await page.getByTestId('nav-roles').click();
    await page.getByTestId('nav-audit').click();
    await page.getByTestId('health-status').filter({ hasText: '服务正常' }).waitFor();
    console.log('已验证基础后台、会话持久化和示例业务隔离。');
  } finally {
    await browser.close();
  }
}

export async function runAcceptance(runtime) {
  const resources = orderedResources(manifest.resources ?? []);
  const demo = manifest.capabilities.includes('demo-crud');
  // 先校验初始化事件，业务操作可能让该事件超出审计接口的最近 200 条。
  if (demo) {
    const demoSuite = await import('./demo-acceptance.mjs');
    await demoSuite.runAcceptance(runtime);
  }
  if (resources.length) {
    const { runResourceApi } = await import('./resource-api.mjs');
    const { runResourceBrowser } = await import('./resource-browser.mjs');
    await runResourceApi(runtime, resources);
    await runResourceBrowser(runtime, resources);
  }
  if (manifest.factory) {
    const { verifyFactory } = await import('./factory-acceptance.mjs');
    await verifyFactory(runtime);
  }
  if (!demo && !resources.length) await verifyConsole(runtime);
}
