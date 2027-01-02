import { request } from './api'

export interface DemoInput {
  name: string
  description: string
  cost?: number | null
  profit?: number | null
}

export interface Demo extends DemoInput {
  id: string
  updatedAt: string
  editable: boolean
  deletable: boolean
  costVisible: boolean
  profitVisible: boolean
}

export const demoPage = {
  id: 'demo',
  title: '示例管理',
  permissions: {
    'demo.read': '查看示例',
    'demo.create': '新增示例',
    'demo.update': '编辑示例',
    'demo.delete': '删除示例',
    'demo.cost': '成本字段',
    'demo.profit': '利润字段',
  },
  actions: {
    'GET /api/demos': '查询示例列表',
    'GET /api/demos/{id}': '查看示例详情',
    'POST /api/demos': '新增示例',
    'PUT /api/demos/{id}': '编辑示例',
    'DELETE /api/demos/{id}': '删除示例',
  },
}

const itemPath = (id: string) => '/demos/' + encodeURIComponent(id)

export const demoApi = {
  list: () => request<Demo[]>('/demos'),
  get: (id: string) => request<Demo>(itemPath(id)),
  create: (data: DemoInput) => request<Demo>('/demos', 'POST', data),
  update: (id: string, data: DemoInput) => request<Demo>(itemPath(id), 'PUT', data),
  remove: (id: string) => request<null>(itemPath(id), 'DELETE'),
}

const decimal = new Intl.NumberFormat('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export function amount(value?: number | null) {
  return value == null ? '—' : decimal.format(value)
}
