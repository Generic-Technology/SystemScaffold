import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

// 模板采用有限的 YAML 格式，只接受顶层文本和单层文本列表。
const requiredFields = ['id', 'name', 'description', 'version', 'scaffold_version', 'kind'];
const lists = ['required_modules', 'capabilities', 'required_capabilities', 'extension_points'];

export function readTemplate(directory) {
  const file = path.join(directory, 'template.yaml');
  const metadata = {};
  let list;
  const lines = fs.readFileSync(file, 'utf8').split(/\r?\n/);
  for (const [index, raw] of lines.entries()) {
    const line = raw.replace(/(?:^|\s+)#.*$/, '').trimEnd();
    if (!line) continue;
    const item = /^  - ([a-z][a-z0-9_-]*)$/.exec(line);
    if (item && list) {
      list.push(item[1]);
      continue;
    }
    const match = /^([a-z_]+):(?: +(.+))?$/.exec(line);
    const location = `${file}:${index + 1}`;
    if (!match) throw new Error(`${location} 无法解析 ${line}`);
    const [, key, value] = match;
    if (Object.hasOwn(metadata, key)) throw new Error(`${location} 重复定义 ${key}`);
    list = undefined;
    if (lists.includes(key) && !value) {
      list = [];
      metadata[key] = list;
    } else if ((requiredFields.includes(key) || key === 'base_template') && value) {
      metadata[key] = value;
    } else {
      throw new Error(`${location} 字段或格式无效 ${key}`);
    }
  }
  for (const key of [...requiredFields, ...lists]) {
    if (!metadata[key]?.length) throw new Error(`${file} 缺少或未填写 ${key}`);
  }
  return metadata;
}

export function checkProject(directory, modules) {
  const backend = path.join(directory, 'backend');
  const check = fileURLToPath(new URL('./check-template-poms.py', import.meta.url));
  const result = spawnSync('python3', [check, backend, ...modules.filter(id => id !== 'frontend')], {
    encoding: 'utf8',
  });
  if (result.error) throw new Error(`无法启动 python3 检查 Maven 工程，${result.error.message}`);
  if (result.status !== 0) throw new Error(result.stderr.trim() || 'Maven 工程检查失败');

  const file = path.join(directory, 'frontend', 'package.json');
  let pkg;
  try {
    pkg = JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (error) {
    throw new Error(`无法读取 ${file}，${error.message}`);
  }
  if (typeof pkg?.scripts?.build !== 'string' || !pkg.scripts.build.trim()) {
    throw new Error(`${file} 缺少 scripts.build`);
  }
  return { coordinates: JSON.parse(result.stdout), frontend: pkg };
}
