<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { Document, Plus } from '@element-plus/icons-vue'
import { localTime } from './api'
import { demoApi as api, amount, type Demo } from './demo'
import DemoDialog from './DemoDialog.vue'
import LoadState from './LoadState.vue'
import TablePanel from './TablePanel.vue'
import { useLoad } from './useLoad'

const props = defineProps<{ can: (permission: string) => boolean; selfPermissions: string[] }>()
const canCreate = (permission: string) => props.can(permission) && props.selfPermissions.includes(permission)
const { data: rows, error, reload } = useLoad(api.list)
const table = ref<{ show: (row: Demo) => void }>()
const dialog = ref<{ mode: 'create' | 'view' | 'edit' | 'delete'; row?: Demo }>()
const actions = computed(() => props.can('demo.update') || props.can('demo.delete'))

async function saved(row: Demo) {
  rows.value = [row, ...(rows.value ?? []).filter(item => item.id !== row.id)]
  await nextTick()
  table.value?.show(row)
}

function removed(id: string) {
  rows.value = rows.value?.filter(item => item.id !== id)
}
</script>

<template>
  <div class="heading">
    <h1>示例管理</h1>
    <ElButton v-if="canCreate('demo.create')" type="primary" data-testid="demo-create" :icon="Plus" :disabled="!rows"
      @click="dialog = { mode: 'create' }">新增示例</ElButton>
  </div>
  <LoadState v-if="!rows" :error="error" @retry="reload" />
  <TablePanel v-else ref="table" :rows="rows" title="示例" prefix="demo" placeholder="搜索名称或描述"
    :search-text="row => row.name + ' ' + (row.description ?? '')">
    <template #empty>
      <p v-if="canCreate('demo.create')">点击「新增示例」创建第一条记录。</p>
    </template>
    <template #columns>
      <th>名称</th><th>描述</th>
      <th v-if="can('demo.cost')" class="amount">成本</th>
      <th v-if="can('demo.profit')" class="amount">利润</th>
      <th>更新时间</th><th v-if="actions" class="actions">操作</th>
    </template>
    <template #default="{ row }">
      <td>
        <button class="name" data-testid="demo-view" :title="row.name" @click="dialog = { mode: 'view', row }">
          <ElIcon><Document /></ElIcon><span>{{ row.name }}</span>
        </button>
      </td>
      <td data-label="描述" class="description">{{ row.description || '—' }}</td>
      <td v-if="can('demo.cost')" data-label="成本" class="amount">{{ row.costVisible ? amount(row.cost) : '无权限' }}</td>
      <td v-if="can('demo.profit')" data-label="利润" class="amount">{{ row.profitVisible ? amount(row.profit) : '无权限' }}</td>
      <td data-label="更新时间"><time :datetime="row.updatedAt">{{ localTime(row.updatedAt) }}</time></td>
      <td v-if="actions" class="actions">
        <button v-if="can('demo.update') && row.editable" data-testid="demo-edit"
          @click="dialog = { mode: 'edit', row }">编辑</button>
        <button v-if="can('demo.delete') && row.deletable" data-testid="demo-delete" class="danger"
          @click="dialog = { mode: 'delete', row }">删除</button>
      </td>
    </template>
  </TablePanel>
  <DemoDialog v-if="dialog" v-bind="dialog" :can="dialog.mode === 'create' ? canCreate : can" @closed="dialog = undefined"
    @saved="saved" @removed="removed" />
</template>
