import fs from 'node:fs';
import path from 'node:path';

const directory = new URL('../../extensions/factory/', import.meta.url);

export function factorySql() {
  return ['import.sql', 'factory.sql'].map(name =>
    fs.readFileSync(new URL('backend/' + name, directory), 'utf8')).join('\n');
}

// 可信扩展随生成器安装。清单只开启已登记的扩展，不能指定路径、命令或远端地址。
export function renderFactory(manifest) {
  const files = {};
  if (!manifest.factory) return files;
  const group = manifest.package.group;
  function copy(relative) {
    for (const item of fs.readdirSync(new URL(relative + '/', directory), { withFileTypes: true })) {
      const file = path.posix.join(relative, item.name);
      if (item.name.startsWith('.') || ['target', 'dist', 'node_modules'].includes(item.name)) continue;
      if (item.isDirectory()) copy(file);
      else if (item.isFile() && /\.(java|mjs|vue|ts|css|csv|md|sh)$/.test(file)) {
        const dest = file.replace('/com/company/system/', '/' + group.replaceAll('.', '/') + '/');
        const content = fs.readFileSync(new URL(file, directory), 'utf8');
        files[dest] = file.endsWith('.java') ? content.replaceAll('com.company.system', group) : content;
      }
    }
  }
  for (const folder of ['backend', 'frontend', 'scripts', 'docs']) copy(folder);
  for (const key of ['scripts/factory-acceptance.mjs', 'frontend/src/FactoryPage.vue', 'docs/factory.md']) {
    if (!files[key]) throw new Error('工厂经营扩展不完整，缺少 ' + key);
  }
  return files;
}
