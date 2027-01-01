#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';
import { checkProject } from './template.mjs';
import { loadDefinition, root } from './validate-manifest.mjs';

const ignored = new Set(['target', 'dist', 'node_modules', 'coverage', 'test-results',
  'playwright-report', 'logs', '__pycache__', 'template.yaml', 'system.manifest.example.json']);
const templates = path.join(root, 'templates');
const json = data => JSON.stringify(data, null, 2) + '\n';

// 先检查已有的父目录，避免输出经过软链接落回模板中，或复制过程中递归读到自身。
function checkDestination(output) {
  let parent = output;
  while (!fs.lstatSync(parent, { throwIfNoEntry: false })) parent = path.dirname(parent);
  const relative = path.relative(fs.realpathSync.native(templates), fs.realpathSync.native(parent));
  if (relative !== '..' && !relative.startsWith('..' + path.sep)) {
    throw new Error('输出目录不能位于 templates 内');
  }
  if (parent === output && (!fs.lstatSync(output).isDirectory() || fs.readdirSync(output).length)) {
    throw new Error(`输出路径已存在且不是空目录，拒绝覆盖 ${output}`);
  }
}

function render(file, text, manifest, source) {
  const { name, group } = manifest.package;
  const version = manifest.version;
  if (file === 'frontend/package.json' || file === 'frontend/package-lock.json') {
    const pkg = JSON.parse(text);
    const identity = { name: `${name}-frontend`, version };
    Object.assign(pkg, identity);
    if (pkg.packages?.['']) Object.assign(pkg.packages[''], identity);
    return json(pkg);
  }
  if (file === 'frontend/src/product.json') return json({ name: manifest.name });
  if (file === 'frontend/index.html') {
    const title = manifest.name.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
      .replaceAll('%', '&#37;');
    return text.replace(/<(title|h1)>([^<]*)<\/\1>/g, (match, tag, value) =>
      tag === 'title' || value === 'CRM System' || value === 'WMS System' ? `<${tag}>${title}</${tag}>` : match);
  }
  if (file.startsWith('backend/') || file.endsWith('.md')) {
    text = text.replaceAll(source.groupId, group)
      .replaceAll(source.groupId.replaceAll('.', '/'), group.replaceAll('.', '/'));
  }
  if (file === 'README.md') {
    text = text.replace(/^# .+$/m, `# ${name}`).replaceAll('system.manifest.example.json', 'system.manifest.json')
      .replace(/\n## 系统清单\n[\s\S]*$/, '\n## 系统清单\n\n[system.manifest.json](system.manifest.json) 记录生成时的模板、脚手架版本和项目能力。\n');
  }
  if (file.startsWith('deploy/')) text = text.replaceAll(source.artifactId, name);
  if (file.endsWith('/pom.xml')) {
    text = text.replaceAll(`<artifactId>${source.artifactId}</artifactId>`, `<artifactId>${name}</artifactId>`)
      .replaceAll(`<name>${source.artifactId}</name>`, `<name>${name}</name>`)
      .replaceAll(`<version>${source.version}</version>`, `<version>${version}</version>`);
  }
  if (file.endsWith('/application.properties')) {
    text = text.replace(/^spring\.application\.name=.*$/m, `spring.application.name=${name}`);
    if (!manifest.capabilities.includes('structured-logging')) {
      text = text.replace(/^logging\.structured\.format\.console=.*\n?/m, '');
    }
  }
  return text;
}

function copyTemplate(template, output, manifest, coordinates) {
  const from = '/java/' + coordinates.groupId.replaceAll('.', '/') + '/';
  const to = '/java/' + manifest.package.group.replaceAll('.', '/') + '/';

  function copy(relative) {
    const dir = path.join(template, relative);
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const file = path.posix.join(relative, entry.name);
      if (ignored.has(entry.name) || (entry.name.startsWith('.') && file !== 'deploy/.env.example')) continue;
      if (/^application-.+\.(properties|ya?ml)$/i.test(entry.name)
          || /\.(log|tsbuildinfo|pem|key|p12|jks|local|iml|dump|backup|bak|gz|zip|jar|class)$/i.test(entry.name)
          || (file.endsWith('.sql') && !file.includes('/db/migration/'))) continue;
      if (entry.isDirectory()) {
        copy(file);
        continue;
      }
      if (!entry.isFile()) throw new Error(`模板不支持链接或特殊文件 ${file}`);
      const src = path.join(template, file);
      const dest = path.join(output, file.replace(from, to));
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      if (file.startsWith('deploy/') || /\.(java|xml|properties|ya?ml|md)$/.test(file)
          || /^frontend\/(package(-lock)?\.json|src\/product\.json|index\.html)$/.test(file)) {
        fs.writeFileSync(dest, render(file, fs.readFileSync(src, 'utf8'), manifest, coordinates), { flag: 'wx' });
      } else {
        fs.copyFileSync(src, dest, fs.constants.COPYFILE_EXCL);
      }
    }
  }
  copy('');
  fs.copyFileSync(path.join(root, '.gitignore'), path.join(output, '.gitignore'));
  fs.mkdirSync(path.join(output, 'docs'), { recursive: true });
  const schema = 'system-manifest.schema.json';
  fs.copyFileSync(path.join(root, 'catalog', schema), path.join(output, 'docs', schema));
  fs.writeFileSync(path.join(output, 'system.manifest.json'), json({ ...manifest, $schema: `./docs/${schema}` }));
}

export function checkSystem(directory, manifest) {
  const { coordinates, frontend } = checkProject(directory, manifest.modules);
  const { group, name } = manifest.package;
  if (coordinates.groupId !== group || coordinates.artifactId !== name || coordinates.version !== manifest.version) {
    throw new Error('backend/pom.xml 的 Maven 坐标与清单不一致');
  }
  if (frontend.name !== `${name}-frontend` || frontend.version !== manifest.version) {
    throw new Error('frontend/package.json 的名称或版本与清单不一致');
  }
  for (const module of manifest.modules.filter(id => id !== 'frontend')) {
    const java = path.join(directory, 'backend', module, 'src/main/java', ...group.split('.'));
    if (!fs.statSync(java, { throwIfNoEntry: false })?.isDirectory()) throw new Error(`缺少 Java 根包 ${java}`);
  }
  if (manifest.template.id === 'basic_system') {
    const config = fs.readFileSync(path.join(directory, 'backend/sys-server/src/main/resources/application.properties'), 'utf8');
    if (!config.split(/\r?\n/).includes(`spring.application.name=${name}`)) {
      throw new Error('Spring 应用名称与清单不一致');
    }
    if (/^logging\.structured\.format\.console=.+/m.test(config) !== manifest.capabilities.includes('structured-logging')) {
      throw new Error('结构化日志配置与清单不一致');
    }
    const file = path.join(directory, 'frontend/src/product.json');
    if (JSON.parse(fs.readFileSync(file, 'utf8')).name !== manifest.name) {
      throw new Error('前端产品名称与清单不一致');
    }
  }
}

export function generateSystem(file, target) {
  const { manifest, coordinates } = loadDefinition(path.resolve(file));
  const output = path.resolve(target);
  checkDestination(output);
  const parent = path.dirname(output);
  fs.mkdirSync(parent, { recursive: true });
  const staging = fs.mkdtempSync(path.join(parent, '.scaffold-'));
  try {
    copyTemplate(path.join(templates, manifest.template.id), staging, manifest, coordinates);
    checkSystem(staging, manifest);
    checkDestination(output);
    fs.renameSync(staging, output);
    return output;
  } finally {
    fs.rmSync(staging, { recursive: true, force: true });
  }
}

if (process.argv[1] && fs.existsSync(process.argv[1]) && fs.realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    const { values } = parseArgs({ options: { manifest: { type: 'string' }, output: { type: 'string' } } });
    if (!values.manifest || !values.output) throw new Error('用法：node scripts/generate-system.mjs --manifest <file> --output <dir>');
    const output = generateSystem(values.manifest, values.output);
    console.log(`已生成独立系统 ${output}`);
  } catch (error) {
    console.error(`生成失败：${error.message}`);
    process.exitCode = 1;
  }
}
