#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';
import { checkProject } from './template.mjs';
import { loadDefinition, root } from './validate-manifest.mjs';
import { renderFactory } from './resources/factory.mjs';
import { renderJava } from './resources/java.mjs';
import { renderFrontend } from './resources/frontend.mjs';
import { renderPermissions } from './resources/model.mjs';
import { renderDictionary } from './resources/dictionary.mjs';
import { renderSql } from './resources/sql.mjs';
import { readManaged, writeManaged } from './resources/managed.mjs';

const ignored = new Set(['target', 'dist', 'node_modules', 'coverage', 'test-results',
  'playwright-report', 'logs', '__pycache__', 'template.yaml', 'system.manifest.example.json']);
const templates = path.join(root, 'templates');
const json = data => JSON.stringify(data, null, 2) + '\n';

// 0.4.0 的三模块工程曾直接复制这些文件。仅登记已发布的原始内容摘要。
const factoryLegacy = {
  'scripts/runtime.mjs': ['c769be866c5b1bd31bbe883804df17b6c6f8a1d89ddbe3c78ce5768da968b293'],
  'scripts/acceptance.mjs': [
    '4611f546302c1233f9da4d9ae42ca327ca13e0260a13a460d0ae05a5ddf60274',
    '6fd8766872c970244077b1179c78a8f8fa71f4ee85137fb9274b9ac0fc1d0aca',
  ],
  'docs/system-manifest.schema.json': ['2a4e2c4d6cbc36e14feb5e3bcee0099bd07a7bbdfab8b956165b2f998bd97bed'],
};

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
  if (file === 'docs/api.md' && !manifest.capabilities.includes('demo-crud')) {
    text = text.replace(/## 示例业务\n[\s\S]*?(?=## 响应与追踪)/, '');
  }
  if (file === 'README.md') {
    if (manifest.template.id === 'basic_system') {
      if (manifest.factory) {
        text = text.replace('## 构建与独立验收', '[工厂经营试运行手册](docs/factory.md) · [本机发布与恢复演练](docs/ops.md)\n\n## 构建与独立验收');
      }
      text = text.replace('## 构建与独立验收', '[业务数据字典](docs/business-resources.md)列出本次生成的字段、权限、关联与接口。\n\n## 构建与独立验收');
    }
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
  const basic = manifest.template.id === 'basic_system';
  const demo = manifest.capabilities.includes('demo-crud');
  const migrations = {};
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
      if (basic) {
        if (entry.name === 'GeneratedPermissions.java' || file === 'frontend/src/generated/modules.ts') continue;
        if (!demo && ((file.startsWith('backend/') && ['demo', 'DemoWebTest.java', 'V1__create_demo.sql',
          'V3__demo_ownership.sql'].includes(entry.name)) || ['frontend/src/DemoPage.vue', 'frontend/src/DemoDialog.vue',
          'frontend/src/demo.ts', 'scripts/demo-acceptance.mjs', 'scripts/permissions.mjs'].includes(file))) continue;
      }
      if (entry.isDirectory()) {
        copy(file);
        continue;
      }
      if (!entry.isFile()) throw new Error(`模板不支持链接或特殊文件 ${file}`);
      const src = path.join(template, file);
      const dest = path.join(output, file.replace(from, to));
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      if (basic && file.includes('/db/migration/') && file.endsWith('.sql')) {
        const sql = fs.readFileSync(src, 'utf8');
        migrations[file] = !demo && entry.name === 'V2__identity_and_audit.sql'
          ? sql.replace(/,'demo\.[a-z]+'/g, '') : sql;
      } else if (file.startsWith('deploy/') || /\.(java|xml|properties|ya?ml|md)$/.test(file)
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
  if (basic) {
    generateResources(output, manifest, { migrations });
  } else {
    fs.writeFileSync(path.join(output, 'system.manifest.json'), json({ ...manifest, $schema: `./docs/${schema}` }));
  }
}

function generateResources(output, manifest, { migrations = {}, expected, dryRun }) {
  const files = {
    ...migrations,
    ...renderSql(output, manifest, expected?.manifest),
    ...renderPermissions(manifest),
    ...renderFactory(manifest),
    ...renderJava(manifest),
    ...renderFrontend(manifest),
    ...renderDictionary(manifest),
  };
  if (expected && manifest.factory) {
    files['scripts/runtime.mjs'] = fs.readFileSync(path.join(templates, 'basic_system/scripts/runtime.mjs'), 'utf8');
    files['scripts/acceptance.mjs'] = fs.readFileSync(path.join(templates, 'basic_system/scripts/acceptance.mjs'), 'utf8');
    files['docs/system-manifest.schema.json'] = fs.readFileSync(path.join(root, 'catalog/system-manifest.schema.json'), 'utf8');
  }
  return writeManaged(output, {
    manifest: { ...manifest, $schema: './docs/system-manifest.schema.json' },
    files, initial: !expected, expected, dryRun, legacy: manifest.factory ? factoryLegacy : undefined,
  });
}

export function updateSystem(file, target, { dryRun = false } = {}) {
  const output = path.resolve(target);
  const { manifest } = loadDefinition(path.resolve(file));
  if (manifest.template.id !== 'basic_system') throw new Error('只有 basic_system 支持增量生成');
  const expected = readManaged(output);
  checkSystem(output, expected.manifest);
  return generateResources(output, manifest, { expected, dryRun });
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
    const { values } = parseArgs({ options: {
      manifest: { type: 'string' }, output: { type: 'string' }, update: { type: 'string' }, 'dry-run': { type: 'boolean' },
    } });
    if (!values.manifest || !!values.output === !!values.update || (values.output && values['dry-run'])) {
      throw new Error('用法：node scripts/generate-system.mjs --manifest <file> (--output <dir> | --update <dir> [--dry-run])');
    }
    if (values.update) {
      console.log(json(updateSystem(values.manifest, values.update, { dryRun: values['dry-run'] })));
    } else {
      console.log(`已生成独立系统 ${generateSystem(values.manifest, values.output)}`);
    }
  } catch (error) {
    console.error(`生成失败：${error.message}`);
    process.exitCode = 1;
  }
}
