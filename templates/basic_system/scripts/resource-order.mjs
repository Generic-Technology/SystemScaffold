// 建表与验收使用依赖顺序，菜单仍按清单顺序展示。
export function orderedResources(resources) {
  const definitions = new Map(resources.map(r => [r.id, r]));
  const visiting = new Set();
  const sorted = new Map();
  function visit(id) {
    if (sorted.has(id)) return;
    if (visiting.has(id)) throw new Error(`业务关联存在循环 ${id}`);
    const resource = definitions.get(id);
    if (!resource) throw new Error(`关联目标不存在 ${id}`);
    visiting.add(id);
    for (const field of resource.fields) if (field.references) visit(field.references);
    visiting.delete(id);
    sorted.set(id, resource);
  }
  for (const { id } of resources) visit(id);
  return [...sorted.values()];
}
