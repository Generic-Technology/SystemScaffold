import { request } from './api'

export interface Resource {
  id: string
  name: string
  fields: Field[]
}

export interface Field {
  name: string
  label: string
  type: 'string' | 'decimal' | 'integer' | 'boolean' | 'date' | 'reference'
  required?: boolean
  unique?: boolean
  sensitive?: boolean
  length?: number
  references?: string
}

type Value = string | number | boolean | null
type Input = Record<string, Value>
export interface ResourceRow {
  id: string
  updatedAt: string
  editable: boolean
  deletable: boolean
  values: Input
  visibleFields: string[]
}

export function resourceApi(id: string) {
  const path = '/resources/' + encodeURIComponent(id)
  const item = (key: string) => path + '/' + encodeURIComponent(key)
  return {
    list: () => request<ResourceRow[]>(path),
    get: (key: string) => request<ResourceRow>(item(key)),
    create: (input: Input) => request<ResourceRow>(path, 'POST', input),
    update: (key: string, input: Input) => request<ResourceRow>(item(key), 'PUT', input),
    remove: (key: string) => request<null>(item(key), 'DELETE'),
  }
}

export type References = Map<string, Map<string, string>>

function referenceLabel(resource: Resource, row: ResourceRow) {
  const fields = resource.fields.filter(field => field.type === 'string'
    && row.visibleFields.includes(field.name) && row.values[field.name])
  const title = fields.find(field => field.name === 'name') ?? fields[0]
  if (!title) return '记录 ' + row.id.slice(0, 8)
  const code = fields.find(field => field.unique && field !== title)
  return String(row.values[title.name]) + (code ? ' · ' + row.values[code.name] : '')
}

// 仅通过已授权的列表接口加载关联项。多个字段引用同一资源时复用一次查询。
export async function loadReferences(fields: Field[], definitions: Resource[]): Promise<References> {
  const targets = definitions.filter(target => fields.some(field => field.references === target.id))
  const references: References = new Map()
  await Promise.all(targets.map(async target => {
    const rows = await resourceApi(target.id).list()
    references.set(target.id, new Map(rows.map(row => [row.id, referenceLabel(target, row)])))
  }))
  return references
}

export function fieldText(field: Field, row: ResourceRow, references: References) {
  if (!row.visibleFields.includes(field.name)) return '无权限'
  const value = row.values[field.name]
  if (value == null || value === '') return '—'
  if (field.references) return references.get(field.references)?.get(String(value)) ?? '关联记录不可用'
  if (field.type === 'boolean') return value ? '是' : '否'
  return String(value)
}

export function recordTitle(fields: Field[], row: ResourceRow, references: References) {
  const first = fields[0]
  if (!first || !row.visibleFields.includes(first.name) || row.values[first.name] == null) {
    return '记录 ' + row.id.slice(0, 8)
  }
  return fieldText(first, row, references)
}

export function parseField(field: Field, input: string): Value {
  const value = input.trim()
  if (!value) {
    if (field.required) throw new Error('请填写' + field.label + '。')
    return null
  }
  switch (field.type) {
    case 'boolean':
      return value === 'true'
    case 'integer': {
      const n = Number(value)
      if (!/^-?\d+$/.test(value) || n < -2147483648 || n > 2147483647) {
        throw new Error(field.label + '应为 -2147483648 到 2147483647 范围内的整数。')
      }
      return n
    }
    case 'decimal':
      if (!/^-?\d{1,14}(\.\d{1,2})?$/.test(value)) throw new Error(field.label + '最多为 14 位整数和 2 位小数。')
      // 保持十进制文本，避免经过浮点数丢失精度。
      return value
    default:
      return value
  }
}
