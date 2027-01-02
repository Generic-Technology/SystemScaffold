// 把用户提供的名称作为纯文本写进表格，标识符只来自清单校验器。
function text(label) {
  return label.replace(/[&<>|`\\[\]*_!#]/g, c => `&#${c.codePointAt(0)};`);
}

export function renderDictionary({ resources = [], factory }) {
  const lines = [
    '# 业务数据字典', '',
    '由 [系统清单](../system.manifest.json) 生成。调整字段后请重新生成。接口规则见[业务资源](api.md#业务资源)。', '',
  ];
  if (factory) lines.push('经营数据的字段、审批与导入约定见[工厂经营手册](factory.md)。', '');
  if (!resources.length) lines.push('本工程未定义自有业务模块。', '');
  for (const { id, name, fields } of resources) {
    lines.push(`## ${text(name)}`, '',
      `数据表 \`biz_${id}\`，接口 \`/api/resources/${id}\`。`, '',
      `菜单与读取使用 \`${id}.read\`，新增、修改、删除分别使用 \`${id}.create\`、\`${id}.update\`、\`${id}.delete\`。`, '',
      '| 字段 | 显示名称 | 类型 | 必填 | 唯一 | 关联目标 | 敏感字段权限 |',
      '| --- | --- | --- | --- | --- | --- | --- |');
    for (const f of fields) {
      const type = f.type === 'string' ? `string(${f.length ?? 120})` : f.type === 'decimal' ? 'decimal(16,2)' : f.type;
      const target = f.references ? `\`${f.references}\`` : '—';
      const permission = f.sensitive ? `\`${id}.field.${f.name}\`` : '—';
      lines.push(`| \`${f.name}\` | ${text(f.label)} | ${type} | ${f.required ? '是' : '否'} | ${f.unique ? '是' : '否'} | ${target} | ${permission} |`);
    }
    lines.push('');
  }
  return { 'docs/business-resources.md': lines.join('\n') };
}
