<script setup lang="ts">
import { computed, ref } from 'vue'
import TablePanel from './TablePanel.vue'
import { format, lineTitle, stages, type OrderLine } from './factory'

const props = defineProps<{
  rows: OrderLine[]
  finance: boolean
  initial?: string
  customer?: string
}>()
defineEmits<{ line: [id: string] }>()

const status = ref(stages.includes(props.initial ?? '') ? '' : props.initial || '')
const stage = ref(stages.includes(props.initial ?? '') ? props.initial : '')
const customer = ref(props.customer || '')
const due = ref('')
const customers = computed(() => new Map(props.rows.map(row => [row.customerCode, row.customerName])))
const filtered = computed(() => props.rows.filter(row =>
  (!customer.value || row.customerCode === customer.value)
  && (!stage.value || row.stage === stage.value)
  && (!due.value || row.dueOn <= due.value)
  && (!status.value || row.risk === status.value
    || (status.value === '风险' && ['延期', '预警'].includes(row.risk))
    || (status.value === '待交付' && row.risk !== '已出货'))))
const finance = computed(() => props.finance && props.rows.some(row => row.amount != null))

function reset() {
  status.value = stage.value = customer.value = due.value = ''
}
</script>

<template>
  <div class="filters">
    <select v-model="customer" aria-label="客户" data-testid="factory-order-customer">
      <option value="">所有客户</option>
      <option v-for="[code, name] in customers" :key="code" :value="code">{{ name }} · {{ code }}</option>
    </select>
    <select v-model="stage" aria-label="跟单节点" data-testid="factory-order-stage">
      <option value="">全部节点</option>
      <option v-for="item in stages" :key="item">{{ item }}</option>
    </select>
    <select v-model="status" aria-label="交付状态" data-testid="factory-order-risk">
      <option value="">全部状态</option>
      <option v-for="item in ['待交付', '风险', '延期', '预警', '正常', '已出货']" :key="item">{{ item }}</option>
    </select>
    <label>交期截至
      <input v-model="due" type="date" data-testid="factory-order-due" min="0001-01-01" max="9999-12-31" />
    </label>
    <button v-if="customer || stage || status || due" class="link" @click="reset">重置筛选</button>
  </div>
  <TablePanel :key="[customer, stage, status, due].join()" :rows="filtered"
    title="订单明细" prefix="factory-order" placeholder="搜索订单号、客户、产品款号或负责人"
    :search-text="row => [row.orderNo, row.lineNo, row.customerCode, row.customerName,
      row.productCode, row.productName, row.assignee].join(' ')">
    <template #columns>
      <th>订单号 / 客户</th><th>产品 / 数量</th><th v-if="finance" class="amount">明细金额</th>
      <th>交期 / 状态</th><th>跟单节点</th><th>生产进度</th><th>负责人 / 计划完成</th><th>操作</th>
    </template>
    <template #default="{ row }">
      <td>
        <button class="link" data-testid="factory-order-view" @click="$emit('line', row.id)">{{ lineTitle(row) }}</button>
        <small>{{ row.customerName }}</small>
      </td>
      <td data-label="产品 / 数量">
        <div>{{ row.productName }}<small>{{ row.productCode }} · {{ format(row.quantity) }}</small></div>
      </td>
      <td v-if="finance" class="amount" data-label="明细金额">
        <span v-if="row.amount != null" data-testid="factory-amount">{{ row.currency }} {{ format(row.amount) }}</span>
        <span v-else>—</span>
      </td>
      <td data-label="交期 / 状态">
        <div><time>{{ row.dueOn }}</time>
          <small><span class="badge" :class="{ failed: row.risk === '延期', warn: row.risk === '预警' }">
            {{ row.risk }}</span></small>
        </div>
      </td>
      <td data-label="跟单节点">
        <div>{{ row.stage }}<small :class="{ danger: row.issue || row.approval === '已驳回' }">
          {{ row.issue ? '异常待处理' : row.approval }}</small></div>
      </td>
      <td data-label="生产进度">
        <div class="progress">
          <progress :value="row.progress" max="100" aria-label="生产进度"></progress>{{ row.progress }}%
        </div>
      </td>
      <td data-label="负责人 / 计划完成">
        <div>{{ row.assignee }}<small><time>{{ row.plannedOn }}</time></small></div>
      </td>
      <td class="actions">
        <button @click="$emit('line', row.id)">{{ row.actions.length ? '处理' : '查看' }}</button>
      </td>
    </template>
  </TablePanel>
</template>

<style scoped>
.filters { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; align-items: center; }
.filters select { width: auto; max-width: min(100%, 200px); }
.filters label { display: flex; align-items: center; gap: 8px; color: var(--muted); white-space: nowrap; }
.filters input { margin: 0; width: auto; }
.link { color: var(--el-color-primary); text-align: left; overflow-wrap: anywhere; }
.link:hover { text-decoration: underline; }
.warn { color: #925a13; background: #fff4dd; }
.progress { display: flex; align-items: center; gap: 6px; font-variant-numeric: tabular-nums; }
progress { width: 54px; height: 7px; accent-color: var(--el-color-primary); }
@media (min-width: 801px) {
  td, th { padding: 12px; }
  td:first-child { min-width: 135px; }
  td:nth-child(2) { min-width: 120px; }
}
@media (max-width: 800px) {
  .filters select:first-child { width: 100%; max-width: 100%; }
}
</style>
