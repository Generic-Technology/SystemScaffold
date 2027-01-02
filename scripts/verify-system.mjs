#!/usr/bin/env node
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { generateSystem, checkSystem } from './generate-system.mjs';
import { loadDefinition, root } from './validate-manifest.mjs';

async function run(cwd, command, ...args) {
  const child = spawn(command, args, { cwd, stdio: 'inherit' });
  const stop = signal => child.kill(signal);
  const signals = ['SIGINT', 'SIGTERM', 'SIGHUP'];
  for (const signal of signals) process.on(signal, stop);
  try {
    await new Promise((resolve, reject) => {
      child.once('error', reject);
      child.once('close', (code, signal) => {
        if (code === 0) resolve();
        else reject(new Error(`${command} ${args.join(' ')} 执行失败 (${signal ?? code})`));
      });
    });
  } finally {
    for (const signal of signals) process.off(signal, stop);
  }
}

async function verify(directory) {
  const { manifest } = loadDefinition(path.join(directory, 'system.manifest.json'));
  checkSystem(directory, manifest);
  console.log(`验证 ${manifest.id}，模板 ${manifest.template.id}，Java 根包 ${manifest.package.group}`);
  await run(directory, 'mvn', '-B', '-ntp', '-itr', '-f', 'backend/pom.xml', 'clean', 'verify');
  const frontend = path.join(directory, 'frontend');
  const basic = manifest.template.id === 'basic_system';
  if (basic) {
    await run(frontend, 'npm', 'ci', '--prefer-offline', '--include=dev', '--no-audit', '--no-fund');
  }
  await run(frontend, 'npm', 'run', 'build');
  if (basic) {
    await run(directory, process.execPath, 'scripts/verify.mjs');
  } else {
    console.log('业务模板通过工程检查、后端测试及前端构建。数据库和浏览器端到端验收仅适用于 basic_system。');
  }
}

let temp;
try {
  const { values } = parseArgs({ options: { system: { type: 'string' }, manifest: { type: 'string' } } });
  if ((values.system !== undefined && values.manifest !== undefined) || values.system === '' || values.manifest === '') {
    throw new Error('用法：node scripts/verify-system.mjs [--system <dir> | --manifest <file>]');
  }
  if (values.system) {
    await verify(path.resolve(values.system));
  } else {
    temp = fs.mkdtempSync(path.join(os.tmpdir(), 'scaffold-check-'));
    const file = values.manifest ?? path.join(root, 'examples/factory-ai-system.json');
    await verify(generateSystem(file, path.join(temp, 'system')));
  }
} catch (error) {
  console.error(`验证失败：${error.message}`);
  process.exitCode = 1;
} finally {
  if (temp) fs.rmSync(temp, { recursive: true, force: true });
}
