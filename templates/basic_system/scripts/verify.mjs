import { randomBytes } from 'node:crypto';
import { readdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { runAcceptance } from './acceptance.mjs';
import { freePort, host, withRuntime } from './runtime.mjs';

const root = fileURLToPath(new URL('../', import.meta.url));
const target = join(root, 'backend/sys-server/target');
const frontend = join(root, 'frontend');

async function verify({ database, launch }) {
  const jars = readdirSync(target).filter(file => file.endsWith('.jar'));
  if (jars.length !== 1) throw new Error('请先执行后端 clean verify，确保 sys-server 中只有一个可执行 JAR');
  const { db, sql } = await database();
  console.log('已初始化独立的临时 PostgreSQL 实例。');
  const apiPort = await freePort();
  const apiUrl = `http://${host}:${apiPort}`;
  const password = randomBytes(24).toString('hex');
  let backend;
  async function restartBackend() {
    console.log(backend ? '正在重启后端，保留本次验收数据。' : '正在启动后端并检查数据库连接。');
    await backend?.stop();
    backend = launch('Spring Boot', 'java', ['-jar', join(target, jars[0])], {
      ...db, APP_ADMIN_PASSWORD: backend ? '' : password, SERVER_ADDRESS: host, SERVER_PORT: String(apiPort),
    });
    await backend.ready(apiUrl + '/api/health', async response => {
      const body = await response.json();
      return body.code === 'OK' && body.data?.status === 'UP';
    });
  }
  await restartBackend();

  const webPort = await freePort();
  const webUrl = `http://${host}:${webPort}`;
  const web = launch('Vite', process.execPath, [
    'node_modules/vite/bin/vite.js', 'preview', '--host', host, '--port', String(webPort), '--strictPort',
  ], { API_PROXY_TARGET: apiUrl }, frontend);
  await web.ready(webUrl);
  console.log('前后端已就绪，开始接口和浏览器验收。');
  await runAcceptance({ apiUrl, webUrl, restartBackend, password, sql });
}

try {
  await withRuntime(verify);
  console.log('独立系统端到端验收通过，临时服务和数据库已清理。');
} catch (error) {
  console.error(error);
  process.exit(1);
}
