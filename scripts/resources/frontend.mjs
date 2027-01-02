// 只写入生成目录。用户输入作为数据序列化，不将名称或字段标签插入 Vue 模板。
export function renderFrontend(manifest) {
  const generated = 'frontend/src/generated';
  const files = {};
  const imports = ["import type { BusinessPage } from '../business'"];
  const pages = [];

  if (manifest.capabilities.includes('demo-crud')) {
    imports.push("import DemoPage from '../DemoPage.vue'", "import { demoPage } from '../demo'");
    pages.push('  { ...demoPage, component: DemoPage },');
  }

  if (manifest.factory) {
    imports.push("import FactoryPage from '../FactoryPage.vue'");
    pages.push(`  {
    id: 'factory', title: '经营驾驶舱', component: FactoryPage,
    permissions: {
      'factory.read': '经营数据', 'factory.finance': '订单金额', 'factory.import': '导入经营快照（全部范围）',
      'factory.advance': '提交跟单', 'factory.approve': '人工审批（全部范围）', 'factory.ask': '岗位问答',
    },
    actions: {
      'GET /api/factory/board': '查询经营驾驶舱', 'POST /api/factory/action': '跟单与审批',
      'POST /api/factory/import/preview': '预览经营数据', 'POST /api/factory/import/commit': '确认导入经营数据',
      'POST /api/factory/ask': '经营问答',
    },
  },`);
  }
  const resources = manifest.resources ?? [];
  if (resources.length) {
    imports.push("import ResourcePage from '../ResourcePage.vue'", "import { resourcePages } from '../business'");
    const definitions = resources.map((resource, index) => {
      const variable = 'resource' + index;
      imports.push(`import ${variable} from './resources/${resource.id}'`);
      files[`${generated}/resources/${resource.id}.ts`] =
        "import type { Resource } from '../../resources'\n\n" +
        `export default ${JSON.stringify(resource, null, 2)} satisfies Resource\n`;
      return variable;
    });
    pages.push(`  ...resourcePages(ResourcePage, [${definitions.join(', ')}]),`);
  }
  files[`${generated}/modules.ts`] = [...imports, '', 'export const modules: BusinessPage[] = [',
    ...pages, ']', ''].join('\n');
  return files;
}
