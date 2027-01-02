import { spawn, spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';

export const host = '127.0.0.1';

export function freePort() {
  return new Promise((resolve, reject) => {
    const server = createServer().once('error', reject);
    server.listen(0, host, () => {
      const { port } = server.address();
      server.close(() => resolve(port));
    });
  });
}

// 仅传递运行所需的变量，隔离开发机上的 PG*、SPRING_* 和 JVM 参数。
const { PATH, HOME, JAVA_HOME, TMPDIR, LANG } = process.env;
const env = { PATH, HOME, JAVA_HOME, TMPDIR, LANG };

function command(cwd, executable, args, extra = {}) {
  const result = spawnSync(executable, args, {
    cwd, env: { ...env, ...extra }, encoding: 'utf8', timeout: 30_000,
  });
  if (result.status !== 0) {
    throw new Error(`${executable} 执行失败 ${result.error?.message ?? result.stderr + result.stdout}`);
  }
}

export async function withRuntime(verify, timeoutMs = 180_000) {
  const work = mkdtempSync(join(tmpdir(), 'system-verify-'));
  const children = new Set();
  const controller = new AbortController();
  const { signal } = controller;
  const signals = ['SIGINT', 'SIGTERM', 'SIGHUP'];
  const interrupt = name => controller.abort(new Error(`验收中断 ${name}`));
  for (const name of signals) process.on(name, interrupt);
  const timer = setTimeout(() => interrupt('超时'), timeoutMs);

  async function database() {
    const port = String(await freePort());
    signal.throwIfAborted();
    const user = 'verify_' + randomBytes(8).toString('hex');
    const password = randomBytes(24).toString('hex');
    writeFileSync(join(work, 'pw'), password + '\n', { mode: 0o600 });
    command(work, 'initdb', ['-D', 'data', '-U', user, '-A', 'scram-sha-256',
      '--pwfile=pw', '--no-locale', '--encoding=UTF8', '--no-sync']);
    // pg_ctl 等待本次初始化的实例就绪。若端口被占用则失败，绝不回退到默认实例。
    command(work, 'pg_ctl', ['-D', 'data', '-l', 'postgres.log', '-w', '-t', '20',
      '-o', `-h ${host} -p ${port} -c unix_socket_directories=`, 'start']);
    command(work, 'createdb', ['-h', host, '-p', port, '-U', user, '-w', user], { PGPASSWORD: password });
    // 只对本次创建的临时库执行故障注入，客户端配置文件不参与。
    const sql = statement => command(work, 'psql', [
      '-X', '-h', host, '-p', port, '-U', user, '-d', user, '-w', '-v', 'ON_ERROR_STOP=1', '-c', statement,
    ], { PGPASSWORD: password });
    return { sql, db: {
      SPRING_DATASOURCE_URL: `jdbc:postgresql://${host}:${port}/${user}`,
      SPRING_DATASOURCE_USERNAME: user,
      SPRING_DATASOURCE_PASSWORD: password,
    } };
  }

  function launch(name, executable, args, extra, cwd = work) {
    signal.throwIfAborted();
    const child = spawn(executable, args, { cwd, env: { ...env, ...extra }, stdio: ['ignore', 'pipe', 'pipe'] });
    let output = '';
    let exit;
    for (const stream of [child.stdout, child.stderr]) {
      stream.setEncoding('utf8').on('data', text => { output = (output + text).slice(-6000); });
    }
    const done = new Promise(resolve => {
      child.once('error', error => resolve(error.message));
      child.once('close', (code, reason) => resolve(reason ?? code));
    }).then(reason => { exit = reason; });

    async function stop() {
      if (exit === undefined) {
        child.kill('SIGTERM');
        const kill = setTimeout(() => child.kill('SIGKILL'), 5000);
        await done;
        clearTimeout(kill);
      }
      children.delete(stop);
    }
    children.add(stop);

    async function ready(url, check = () => true) {
      const end = Date.now() + 60_000;
      while (exit === undefined && Date.now() < end) {
        signal.throwIfAborted();
        try {
          const response = await fetch(url, { signal: AbortSignal.timeout(2000), redirect: 'error' });
          if (response.ok && await check(response)) return;
        } catch { /* 服务启动时端口可能尚未监听。 */ }
        await sleep(200);
      }
      throw new Error(`${name} ${exit === undefined ? '启动超时' : '已退出 ' + exit}\n${output}`);
    }
    return { ready, stop };
  }

  try {
    const interrupted = new Promise((_, reject) => signal.addEventListener('abort', () => reject(signal.reason)));
    await Promise.race([verify({ database, launch }), interrupted]);
  } catch (error) {
    const log = join(work, 'postgres.log');
    if (!signal.aborted && existsSync(log)) console.error(readFileSync(log, 'utf8').slice(-1500));
    throw error;
  } finally {
    clearTimeout(timer);
    await Promise.all([...children].map(stop => stop()));
    const pidFile = join(work, 'data', 'postmaster.pid');
    for (const mode of ['fast', 'immediate']) {
      if (!existsSync(pidFile)) break;
      try {
        command(work, 'pg_ctl', ['-D', 'data', '-m', mode, '-w', '-t', '20', 'stop']);
      } catch (error) {
        if (mode === 'immediate' && existsSync(pidFile)) {
          throw new Error(`无法停止临时数据库，保留现场 ${work}`, { cause: error });
        }
      }
    }
    rmSync(work, { recursive: true, force: true });
    for (const name of signals) process.off(name, interrupt);
  }
}
