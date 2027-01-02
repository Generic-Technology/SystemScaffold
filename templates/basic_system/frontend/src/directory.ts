import type { Department } from './api'
import { modules } from './generated/modules'

export const grantGroups = [
  ...modules.map(page => ({ id: page.id, title: page.title, permissions: page.permissions })),
  { id: 'audit', title: '系统管理', permissions: { 'audit.read': '查看审计记录' } },
]

export const permissions: Record<string, string> = { 'access.manage': '管理组织与权限' }
for (const group of grantGroups) Object.assign(permissions, group.permissions)

export const entityLabels = {
  organization: '企业',
  department: '部门',
  position: '岗位',
  user: '用户',
  role: '角色',
}
export interface Editor { kind: keyof typeof entityLabels; id?: string }

// A parent selector must exclude the edited node and its whole subtree.
export function departmentTree(departments: Department[], exclude?: string) {
  const rows: (Department & { depth: number; path: string })[] = []
  function append(parentId: string | null, depth: number, path: string) {
    for (const item of departments) {
      if ((item.parentId ?? null) !== parentId || item.id === exclude) continue
      rows.push({ ...item, depth, path: path + item.name })
      append(item.id, depth + 1, path + item.name + ' / ')
    }
  }
  append(null, 0, '')
  return rows
}
