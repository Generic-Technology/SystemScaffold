<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { Document, Plus } from '@element-plus/icons-vue'
import { localTime } from './api'
import LoadState from './LoadState.vue'
import ResourceDialog from './ResourceDialog.vue'
import TablePanel from './TablePanel.vue'
import { useLoad } from './useLoad'
import { fieldText, loadReferences, recordTitle, resourceApi, type Field, type Resource, type ResourceRow } from './resources'

const props = defineProps<{
  resource: Resource
  definitions: Resource[]
  can: (permission: string) => boolean
  selfPermissions: string[]
}>()
const { resource, can } = props
const { id, name } = resource
const title = name.replace(/管理$/, '') || name
const createLabel = title.length <= 8 ? '新增' + title : '新增'
const api = resourceApi(id)
const self = (permission: string) => can(permission) && props.selfPermissions.includes(permission)
const columns = resource.fields.filter(field => (!field.sensitive || can(id + '.field.' + field.name))
  && (!field.references || can(field.references + '.read')))
const createFields = columns.filter(field => !field.sensitive || self(id + '.field.' + field.name))
const canCreate = createFields.length > 0 && self(id + '.read') && self(id + '.create')
  && resource.fields.every(field => !field.required || createFields.includes(field))
const canUpdate = can(id + '.update')
const canDelete = can(id + '.delete')
const { data, error, reload } = useLoad(async () => {
  const rows = await api.list()
  const references = await loadReferences(columns, props.definitions)
  return { rows, references }
})
const table = ref<{ show: (row: ResourceRow) => void }>()
const dialog = ref<{ mode: 'create' | 'view' | 'edit' | 'delete'; row?: ResourceRow }>()

function render(row: ResourceRow, field: Field) {
  return fieldText(field, row, data.value!.references)
}

function editable(row: ResourceRow) {
  return canUpdate && row.editable && columns.some(field => row.visibleFields.includes(field.name))
}

function searchable(row: ResourceRow) {
  return [row.id, ...columns.filter(field => row.visibleFields.includes(field.name))
    .map(field => render(row, field))].join(' ')
}

async function saved(row: ResourceRow) {
  if (!data.value) return
  data.value = { ...data.value, rows: [row, ...data.value.rows.filter(item => item.id !== row.id)] }
  await nextTick()
  table.value?.show(row)
}

function removed(key: string) {
  if (data.value) data.value = { ...data.value, rows: data.value.rows.filter(item => item.id !== key) }
}
</script>

<template>
  <div class="heading">
    <h1>{{ name }}</h1>
    <ElButton v-if="canCreate" type="primary" :data-testid="id + '-create'" :icon="Plus" :disabled="!data"
      @click="dialog = { mode: 'create' }">{{ createLabel }}</ElButton>
  </div>
  <LoadState v-if="!data" :error="error" @retry="reload" />
  <TablePanel v-else ref="table" :rows="data.rows" :title="title" :prefix="id"
    :placeholder="'搜索' + title + '或记录 ID'" :search-text="searchable">
    <template #empty>
      <p v-if="canCreate">点击「{{ createLabel }}」创建第一条记录。</p>
    </template>
    <template #columns>
      <th v-if="!columns.length">记录</th>
      <th v-for="field in columns" :key="field.name" :class="{ amount: field.type === 'decimal' }">
        {{ field.label }}
      </th>
      <th>更新时间</th>
      <th v-if="canUpdate || canDelete" class="actions">操作</th>
    </template>
    <template #default="{ row }">
      <td>
        <button class="name" :data-testid="id + '-view'" @click="dialog = { mode: 'view', row }">
          <ElIcon><Document /></ElIcon>
          <span>{{ recordTitle(columns, row, data.references) }}</span>
        </button>
      </td>
      <td v-for="field in columns.slice(1)" :key="field.name" :data-label="field.label"
        :class="{ amount: field.type === 'decimal', muted: !row.visibleFields.includes(field.name) }">
        <span v-if="field.type === 'boolean' && row.visibleFields.includes(field.name) && row.values[field.name] != null"
          class="badge" :class="{ inactive: row.values[field.name] === false }">{{ render(row, field) }}</span>
        <span v-else>{{ render(row, field) }}</span>
      </td>
      <td data-label="更新时间"><time :datetime="row.updatedAt">{{ localTime(row.updatedAt) }}</time></td>
      <td v-if="canUpdate || canDelete" class="actions">
        <button v-if="editable(row)" :data-testid="id + '-edit'" @click="dialog = { mode: 'edit', row }">
          编辑
        </button>
        <button v-if="canDelete && row.deletable" :data-testid="id + '-delete'" class="danger"
          @click="dialog = { mode: 'delete', row }">删除</button>
      </td>
    </template>
  </TablePanel>
  <ResourceDialog v-if="dialog && data" v-bind="dialog" :resource="resource" :title="title"
    :fields="dialog.mode === 'create' ? createFields : columns" :references="data.references"
    @closed="dialog = undefined" @saved="saved" @removed="removed" />
</template>

<style scoped>
.heading h1 { overflow-wrap: anywhere; }
.name span, td[data-label] span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 18em; }
.name span { max-width: min(18em, 65vw); }
td[data-label] span { display: inline-block; vertical-align: middle; }
@media (max-width: 800px) {
  td[data-label] span { max-width: 60%; }
  td[data-label]::before { white-space: normal; text-align: left; overflow-wrap: anywhere; }
}
</style>
