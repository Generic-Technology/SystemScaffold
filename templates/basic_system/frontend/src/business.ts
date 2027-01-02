import type { Component } from 'vue'
import type { Resource } from './resources'

export interface BusinessPage {
  id: string
  title: string
  component: Component
  props?: { resource: Resource; definitions: Resource[] }
  permissions: Record<string, string>
  actions: Record<string, string>
}

export function resourcePages(component: Component, definitions: Resource[]): BusinessPage[] {
  return definitions.map(resource => {
    const { id, name, fields } = resource
    const entity = name.replace(/管理$/, '') || name
    const path = '/api/resources/' + id
    const permissions: Record<string, string> = {
      [id + '.read']: '查看' + entity,
      [id + '.create']: '新增' + entity,
      [id + '.update']: '编辑' + entity,
      [id + '.delete']: '删除' + entity,
    }
    for (const field of fields) {
      if (field.sensitive) permissions[id + '.field.' + field.name] = entity + ' · ' + field.label
    }
    return {
      id,
      title: name,
      component,
      props: { resource, definitions },
      permissions,
      actions: {
        ['GET ' + path]: '查询' + entity + '列表',
        ['GET ' + path + '/{id}']: '查看' + entity + '详情',
        ['POST ' + path]: '新增' + entity,
        ['PUT ' + path + '/{id}']: '编辑' + entity,
        ['DELETE ' + path + '/{id}']: '删除' + entity,
      },
    }
  })
}
