import { ApiError, request } from './api'

export const actionNames = {
  submit: '提交审批', approve: '审批通过', reject: '驳回',
  report: '上报异常', resolve: '解决异常', assign: '调整负责人和计划', progress: '更新生产进度',
}
export type Action = keyof typeof actionNames

export const stages = ['接单', '确认', '材料准备', '采购', '生产', '质检', '包装', '出货']

export interface OrderLine {
  id: string
  orderNo: string
  lineNo: string
  customerCode: string
  customerName: string
  productCode: string
  productName: string
  quantity: number
  amount: string | null
  currency: string
  orderedOn: string
  dueOn: string
  stage: string
  progress: number
  assignee: string
  plannedOn: string
  source: string
  sourceRow: number
  batchId: string
  importedAt: string
  version: number
  risk: '延期' | '预警' | '正常' | '已出货'
  nextStage: string | null
  approval: '未提交' | '待审批' | '已驳回' | '已通过'
  issue: string | null
  actions: Action[]
  materialCodes: string[]
}

export interface Material {
  id: string
  code: string
  name: string
  unit: string
  stock: string
  reserved: string
  available: string
  demand: string
  shortage: string
  demand7: string
  shortage7: string
  suggested: string
  leadDays: number
  needOn: string | null
  buyOn: string | null
  orderNos: string[]
  usage: { lineId: string; orderNo: string; lineNo: string; sourceRow: number; perUnit: string; demand: string; shortage: string }[]
  source: string
  sourceRow: number
  batchId: string
}

export interface Customer {
  code: string
  name: string
  orders: number
  lastOrderDate: string
  orderNos: string[]
  productCodes: string[]
  amounts: { currency: string; total: string }[]
}

export interface Task {
  id: string
  lineId: string
  orderNo: string
  lineNo: string
  stage: string
  assignee: string
  plannedOn: string
  kind: string
  title: string
  priority: '高' | '中' | '低'
  escalated: boolean
}

interface Change {
  id: string
  lineId: string
  orderNo: string
  lineNo: string
  version: number
  action: Action
  fromStage: string
  toStage: string
  actor: string
  note: string | null
  at: string
  assignee: string
  plannedOn: string
  progress: number
}

export interface Board {
  asOf: string
  summary: {
    orders: number
    lines: number
    newToday: number
    pending: number
    completed: number
    overdue: number
    atRisk: number
    shortages: number
    repeatCustomers: number
    openTasks: number
    amounts: { currency: string; week: string; month: string }[]
  }
  orders: OrderLine[]
  materials: Material[]
  customers: Customer[]
  tasks: Task[]
  history: Change[]
}

interface Transition {
  id: string
  version: number
  action: Action
  assignee?: string
  plannedOn?: string
  progress?: number
  note?: string
}

export interface Answer {
  answer: string
  mode: string
  sources: string[]
  asOf: string
}

export interface Preview {
  digest: string
  baseId: string
  rows: number
  orders: number
  lines: number
  materials: number
  duplicate: boolean
  warnings: string[]
  sample: { orderNo: string; customer: string; product: string; quantity: number; dueOn: string }[]
}

async function upload(file: File, source: string, preview?: Preview): Promise<Preview> {
  const body = new FormData()
  body.set('file', file)
  body.set('source', source)
  if (preview) {
    body.set('digest', preview.digest)
    body.set('baseId', preview.baseId || 'none')
  }
  const path = import.meta.env.BASE_URL + 'api/factory/import/' + (preview ? 'commit' : 'preview')
  const signal = AbortSignal.timeout(60_000)
  const response = await fetch(path, {
    method: 'POST', body, credentials: 'same-origin', headers: { 'X-Requested-With': 'XMLHttpRequest' }, signal,
  }).catch(() => {
    throw new Error(signal.aborted ? '请求超时，请刷新页面核对导入结果。' : '无法连接服务，请检查网络。')
  })
  const result = await response.json().catch(() => null)
  if (response.status === 401) window.dispatchEvent(new Event('session-expired'))
  if (response.status === 403) window.dispatchEvent(new Event('access-denied'))
  if (!response.ok || result?.code !== 'OK') {
    const trace = result?.traceId || response.headers.get('X-Request-Id')
    const message = result?.message || '导入请求失败（HTTP ' + response.status + '）'
    throw new ApiError(trace ? message + ' · 请求编号 ' + trace : message, response.status)
  }
  return result.data
}

export const factory = {
  board: () => request<Board>('/factory/board'),
  act: (body: Transition) => request<{ id: string; version: number }>('/factory/action', 'POST', body),
  ask: (question: string, role: string) => request<Answer>('/factory/ask', 'POST', { question, role }),
  upload,
}

// 金额和用量按原始十进制字符串分组，避免浮点舍入。
export function format(value: string | number) {
  const [whole, fraction] = String(value).split('.')
  return whole.replace(/\B(?=(\d{3})+(?!\d))/g, ',') + (fraction ? '.' + fraction : '')
}

export function positive(value: string) {
  return !value.startsWith('-') && /[1-9]/.test(value)
}

export const lineTitle = (row: { orderNo: string; lineNo: string }) => row.orderNo + ' · ' + row.lineNo
