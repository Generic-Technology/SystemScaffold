import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join } from 'node:path';

function client(apiUrl) {
  let cookie;
  return async (route, body, expected = 200) => {
    const headers = { 'X-Requested-With': 'XMLHttpRequest' };
    if (cookie) headers.Cookie = cookie;
    if (body && !(body instanceof FormData)) {
      headers['Content-Type'] = 'application/json';
      body = JSON.stringify(body);
    }
    const r = await fetch(apiUrl + '/api/' + route, {
      method: body ? 'POST' : 'GET', headers, body, signal: AbortSignal.timeout(15_000),
    });
    const result = await r.json();
    assert.equal(r.status, expected, route + ' ' + r.status + ' ' + result.message);
    if (r.headers.has('set-cookie')) cookie = r.headers.get('set-cookie').split(';')[0];
    if (expected >= 400) assert.equal(result.data, null);
    return result.data;
  };
}

function sampleData(asOf) {
  const day = offset => new Date(Date.parse(asOf) + offset * 86400000).toISOString().slice(0, 10);
  const sample = readFileSync(new URL('../frontend/public/factory-example.csv', import.meta.url), 'utf8');
  return sample.trim().split(/\r?\n/).map((row, index) => {
    if (!index) return row;
    const columns = row.split(',');
    columns[9] = day(index === 5 ? 0 : -10);
    columns[10] = day([0,-1,-1,3,0,8][index]);
    columns[14] = day(index === 5 ? 1 : -1);
    return columns.join(',');
  }).join('\n');
}

const origin = '饰品工厂 · 验收导出';
function upload(csv, preview, source = origin) {
  const form = new FormData();
  form.set('source', source);
  form.set('file', new Blob([csv], {type: 'text/csv'}), 'orders.csv');
  if (preview) {
    form.set('digest', preview.digest);
    form.set('baseId', preview.baseId);
  }
  return form;
}

// 只在 verify.mjs 新创建的临时库运行。
export async function verifyFactory({ apiUrl, webUrl, password, sql, restartBackend }) {
  const admin = client(apiUrl);
  const reader = client(apiUrl);
  const board = () => admin('factory/board');
  const preview = 'factory/import/preview';
  const commit = 'factory/import/commit';
  await reader('factory/board', undefined, 401);
  const user = await admin('auth/login', { username: 'admin', password });
  const empty = await board();
  assert.equal(empty.summary.orders, 0);
  const sample = sampleData(empty.asOf);
  await admin(preview, upload(sample.replace('1200,', '-3,')), 400);
  await admin(preview, upload(sample + '\n' + sample.split('\n')[1]), 400);
  await admin(commit, upload(sample), 409);
  const first = await admin(preview, upload(sample));
  assert.equal(first.orders, 4);
  assert.equal(first.lines, 4);
  assert.equal(first.materials, 3);
  await admin(commit, upload(sample, first, '已变更'), 409);
  await admin(commit, upload(sample.replace('7200.00','7100.00'), first), 409);
  sql("ALTER TABLE sys_audit ADD CONSTRAINT import_fault CHECK (action <> 'POST /api/factory/import/commit' OR status <> 200)");
  try {
    await admin(commit, upload(sample, first), 500);
    assert.equal((await board()).summary.orders, 0);
  } finally {
    sql('ALTER TABLE sys_audit DROP CONSTRAINT import_fault');
  }

  const { chromium } = createRequire(new URL('../frontend/package.json', import.meta.url))('playwright');
  const browser = await chromium.launch({ handleSIGINT: false, handleSIGTERM: false, handleSIGHUP: false });
  const page = await browser.newPage({ viewport: { width: 1550, height: 1030 }, locale: 'zh-CN' });
  const test = name => page.getByTestId(name);
  const shot = async name => {
    const path = process.env.VERIFY_SCREENSHOT_DIR;
    if (!path) return;
    await page.locator('.el-message').first().waitFor({state:'hidden'});
    mkdirSync(path, {recursive: true});
    await page.screenshot({path: join(path, name + '.png'), fullPage: true, animations: 'disabled'});
  };
  page.setDefaultTimeout(10_000);
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  try {
    await page.goto(webUrl);
    await test('login-username').fill('admin');
    await test('login-password').fill(password);
    await test('login-submit').click();
    await test('nav-factory').click();
    await test('factory-board').waitFor();
    await test('factory-import').click();
    await test('factory-import-source').fill(origin);
    await test('factory-import-file').setInputFiles({name: 'orders.csv', mimeType: 'text/csv', buffer: Buffer.from(sample)});
    await test('factory-import-preview').click();
    await test('factory-import-result').waitFor();
    assert.ok(await test('factory-import-commit').isDisabled());
    await test('factory-import-confirm').check();
    await test('factory-import-commit').click();
    await test('factory-revenue').waitFor();
    await test('factory-import-result').waitFor({state:'hidden'});
    await shot('factory-dashboard');
    await page.setViewportSize({width:390, height:844});
    await shot('factory-mobile');
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await page.setViewportSize({width:1550,height:1030});
    await test('factory-assistant').click();
    await test('factory-role').selectOption('采购');
    await test('factory-question').fill('未来七天哪些材料短缺？');
    await test('factory-ask').click();
    await test('factory-answer').waitFor();
    assert.match(await test('factory-answer').innerText(), /1300/);
    assert.match(await test('factory-sources').innerText(), /SO-3101/);
    await shot('factory-assistant');
    await test('factory-sources').getByRole('button').filter({hasText:'SO-3101'}).click();
    await test('factory-order-detail').waitFor();
    assert.match(await test('factory-order-detail').innerText(), /琥珀耳环/);
    await test('factory-close').last().click();
    await test('factory-order-detail').waitFor({state:'hidden'});
    await test('factory-tab-orders').click();
    await test('factory-order-search').fill('SO-3102');
    await test('factory-order-view').filter({ hasText: 'SO-3102' }).click();
    await test('factory-action-report').click();
    await test('factory-note').fill('待核对材料交期');
    await shot('factory-order');
    await test('factory-action-confirm').click();
    await test('factory-order-detail').waitFor({state:'hidden'});
    assert.deepEqual(errors, []);
  } catch (err) {
    console.error((await page.locator('body').innerText()).slice(-650), errors);
    await shot('factory-error');
    throw err;
  } finally {
    await browser.close();
  }
  await verifyActions({user, sample, admin, reader, restartBackend, board});
}

async function verifyActions({user, sample, admin, reader, restartBackend, board}) {
  const state = await board();
  const {orders, lines, completed, overdue, shortages, repeatCustomers} = state.summary;
  assert.deepEqual([orders,lines,completed,overdue,shortages,repeatCustomers], [4,4,1,1,1,1]);
  assert.equal(+state.materials.find(m => m.code === 'M-15').shortage7, 1300);
  const ask = (who, question) => who('factory/ask', {role: '财务', question});
  for (const [question, expected] of [
    ['哪些订单可能延期？', /SO-3101/], ['生产进度如何？', /50%/], ['客户复购', /北辰饰品/],
    ['哪些款式返单较多', /ER-07/], ['本月贡献最高的客户', /6400/], ['经营问题', /优先级/],
  ]) {
    const answer = await ask(admin, question);
    assert.match(answer.answer, expected);
    assert.ok(answer.sources.some(s => s.includes(origin)));
  }
  assert.match((await ask(admin, '订单利润')).answer, /无法计算/);
  const {id,version} = state.orders.find(o => o.orderNo === 'SO-3102');
  assert.equal(version, 1);
  const role = await admin('admin/roles', {name: '经营查询', scope: 'ALL',
    permissions: ['factory.read','factory.ask'], departmentIds: []});
  const account = {username:'factory.check', password:randomUUID()};
  await admin('admin/users', {...account, displayName: '经营查询验收', departmentId: user.departmentId,
    positionId:null, roleIds:[role.id], enabled:true});
  await reader('auth/login', account);
  const visible = await reader('factory/board');
  assert.equal(visible.orders.length, 4);
  assert.ok(visible.orders.every(o => o.amount === null && !o.actions.length));
  assert.equal(visible.summary.amounts.length, 0);
  assert.ok(visible.customers.every(c => !c.amounts.length));
  assert.match((await ask(reader, '本月贡献最高的客户')).answer, /无权/);
  await reader('factory/import/preview', upload(sample), 403);
  await reader('factory/action',{id,version,action:'resolve',note:'尝试'},403);
  let rev = version;
  const act = async (action, params = {}, status = 200) => {
    const result = await admin('factory/action',{id,version:rev,action,...params},status);
    if (status === 200) assert.equal(result.version, ++rev);
  };
  const changed = sample.replace('7200.00','7100.00');
  const next = () => admin('factory/import/preview', upload(changed));
  const blocked = token => admin('factory/import/commit', upload(changed,token),409);
  await blocked(await next());
  await act('submit',{},409);
  await act('resolve',{},400);
  await act('resolve',{note:'供应商已确认'});
  const stale = await next();
  await act('assign',{assignee:'林晓',plannedOn:state.asOf});
  await blocked(stale);
  await act('submit');
  await reader('factory/action',{id,version:rev,action:'approve'},403);
  await blocked(await next());
  await act('approve',{version},409);
  await act('reject',{note:'请复核交期'});
  for (const stage of ['材料准备','采购','生产','质检','包装','出货']) {
    if (stage === '质检') {
      await act('submit',{},409);
      await act('progress',{progress:100});
    }
    await act('submit');
    await act('approve');
    assert.equal((await board()).orders.find(o => o.id === id).stage,stage);
  }
  await act('submit',{},409);
  const duplicate = await admin('factory/import/preview',upload(sample));
  assert.equal(duplicate.duplicate, true);
  await admin('factory/import/commit',upload(sample,duplicate),409);
  await restartBackend();
  const reloaded = await board();
  assert.equal(reloaded.history.filter(e => e.lineId === id).length, rev);
  assert.equal(reloaded.summary.completed, 2);
  assert.ok((await admin('audit')).some(e => e.action === 'POST /api/factory/ask' && e.status === 200));
  const updated = changed.replace('确认,0,林晓', '出货,100,林晓');
  const token = await admin('factory/import/preview',upload(updated));
  await admin('factory/import/commit',upload(updated,token));
  assert.equal((await board()).orders.some(o => o.id === id), false);
  await act('submit',{},404);
  console.log('经营版已通过快照确认与回滚、缺料计算、问答证据、授权隔离、浏览器报异常、逐级审批、重启及换批验收。');
}
