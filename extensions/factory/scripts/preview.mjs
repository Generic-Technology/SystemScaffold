// 从已构建的生成工程或本机演示包启动。账号、数据库、订单只在本次进程中有效。
import assert from 'node:assert/strict';
import { createHash, randomBytes } from 'node:crypto';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { setTimeout as sleep } from 'node:timers/promises';
import { freePort, host, withRuntime } from './runtime.mjs';

const root = fileURLToPath(new URL('../', import.meta.url));
const dist = join(root, 'frontend/dist');
const hash = path => createHash('sha256').update(readFileSync(join(root,path))).digest('hex');
function artifact() {
  if (existsSync(join(root, 'sha256.json'))) {
    const hashes = JSON.parse(readFileSync(join(root,'sha256.json')));
    for (const name of ['server.jar', 'frontend/dist/index.html', ...Object.keys(hashes)]) {
      assert.ok(name === 'server.jar' || /^frontend\/dist\/(?:assets\/)?[\w.-]+$/.test(name));
      assert.equal(hash(name), hashes[name], '演示文件校验失败 ' + name);
    }
    return join(root,'server.jar');
  }
  const target = join(root,'backend/sys-server/target');
  const jars = readdirSync(target).filter(name => name.endsWith('.jar'));
  assert.ok(jars.length === 1 && existsSync(join(dist,'index.html')), '请先完成前后端构建');
  return join(target, jars[0]);
}

async function seed(url, password) {
  const headers = {'X-Requested-With': 'XMLHttpRequest'};
  async function post(route, body) {
    const form = body instanceof FormData;
    const response = await fetch(url + '/api/' + route, {
      method: 'POST', headers: form ? headers : {...headers,'Content-Type':'application/json'},
      body: form ? body : JSON.stringify(body), redirect:'error', signal:AbortSignal.timeout(15000),
    });
    const payload = await response.json();
    if (!response.ok) throw new Error(route + ' ' + payload.message);
    if (response.headers.has('set-cookie')) headers.Cookie = response.headers.get('set-cookie').split(';')[0];
    return payload.data;
  }
  await post('auth/login',{username:'admin',password});
  const now = Date.now();
  const day = offset => new Date(now + (8 + offset * 24) * 3600000).toISOString().slice(0,10);
  const sample = readFileSync(join(dist, 'factory-example.csv'),'utf8').trim().split(/\r?\n/).map((line, i) => {
    if (!i) return line;
    const c = line.split(',');
    c[9] = day([0,-6,-6,-1,-25,0][i]);
    c[10] = day([0,-1,-1,3,-12,8][i]);
    c[14] = day([0,-1,-1,1,-13,3][i]);
    return c.join(',');
  }).join('\n');
  const form = new FormData();
  form.set('source','演示样例 · 饰品订单');
  form.set('file', new Blob([sample], {type:'text/csv'}), 'orders.csv');
  const preview = await post('factory/import/preview',form);
  assert.equal(preview.orders,4);
  form.set('digest',preview.digest);
  form.set('baseId',preview.baseId);
  await post('factory/import/commit',form);
  const supplier = await post('resources/supplier',{code:'S-15',name:'样例材料商',lead_days:5,active:true});
  for (const [code,name,offset] of [['C-101','北辰饰品',-6],['C-202','海岸商贸',-1],['C-303','锦色贸易',0]]) {
    await post('resources/customer',{code,name,last_order_date:day(offset)});
  }
  for (const [code,name,category] of [['ER-07','琥珀耳环','耳环'],['RG-11','鎏金戒指','戒指'],['NL-12','星芒项链','项链']]) {
    await post('resources/product',{code,name,category,supplier_id:supplier.id});
  }
  await post('resources/followup',{customer_code:'C-101',owner:'陈琳',next_date:day(2),styles:'ER-07',done:false});
  await post('resources/design',{code:'D-08',name:'琥珀系列延伸',stage:'打样',concept:'沿用耳环配色，试做短链',finalized:false});
  await post('auth/logout',{});
}

async function preview({ database, launch }) {
  const jar = artifact();
  const {db} = await database();
  const port = await freePort();
  const password = randomBytes(12).toString('hex');
  const url = 'http://' + host + ':' + port;
  const app = launch('演示系统', 'java', ['-jar', jar, '--spring.web.resources.static-locations=' + pathToFileURL(dist).href + '/'], {
    ...db, SERVER_ADDRESS: host, SERVER_PORT: String(port), APP_ADMIN_PASSWORD: password,
  });
  await app.ready(url + '/api/health', async res => (await res.json()).data?.status === 'UP');
  await app.ready(url + '/index.html');
  await seed(url,password);
  console.log('演示地址',url + '/index.html');
  console.log('临时账号 admin');
  console.log('临时密码',password);
  console.log('仅供本机试用。请勿录入真实数据。按 Ctrl+C 退出，两小时后自动关闭，试用数据随之清除。');
  await sleep(7200000, undefined, {ref:false});
}

try {
  await withRuntime(preview, 7_320_000);
} catch (error) {
  if (!/^验收中断 SIG/.test(error.message)) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
