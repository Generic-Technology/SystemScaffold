<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import { ElButton } from 'element-plus'
import { ChatLineRound, Upload } from '@element-plus/icons-vue'
import { localTime } from './api'
import { useLoad } from './useLoad'
import LoadState from './LoadState.vue'
import TablePanel from './TablePanel.vue'
import FactoryOverview from './FactoryOverview.vue'
import FactoryOrders from './FactoryOrders.vue'
import FactoryOrder from './FactoryOrder.vue'
import FactoryImport from './FactoryImport.vue'
import FactoryAssistant from './FactoryAssistant.vue'
import { actionNames, factory, format, lineTitle, positive, type OrderLine } from './factory'

const props = defineProps<{ can: (permission: string) => boolean; selfPermissions: string[] }>()
const tabs = {
  overview: '经营总览', orders: '订单跟单', materials: '库存预警', tasks: '待办审批',
  customers: '客户复购', history: '处理记录',
}
type Tab = keyof typeof tabs
const tab = ref<Tab>('overview')
const tool = ref<'import' | 'assistant'>()
const line = shallowRef<OrderLine>()
const criteria = ref<{ initial?: string; customer?: string }>({})
const { data, error, reload } = useLoad(factory.board)
const finance = props.can('factory.finance')
const repeatOnly = ref(false)
const customers = computed(() => data.value?.customers.filter(row => !repeatOnly.value || row.orders > 1)
  .map(row => ({ ...row, id: row.code })) ?? [])
const hasTotals = computed(() => finance && customers.value.some(row => row.amounts.length))
const taskKind = ref('')
const shortage = ref(false)
const materialCode = ref('')
const materials = computed(() => data.value?.materials.filter(item =>
  (!shortage.value || positive(item.shortage)) && (!materialCode.value || materialCode.value === item.code)) ?? [])
const tasks = computed(() => data.value?.tasks.filter(task => !taskKind.value || task.kind === taskKind.value) ?? [])
const taskTypes = computed(() => [...new Set(data.value?.tasks.map(task => task.kind))])

function open(next: Tab, query: typeof criteria.value = {}) {
  tab.value = next
  criteria.value = query
  tool.value = undefined
  taskKind.value = ''
  shortage.value = repeatOnly.value = false
  materialCode.value = ''
}

function drillDown(next: 'tasks' | 'customers' | 'materials') {
  open(next)
  shortage.value = next === 'materials'
  repeatOnly.value = next === 'customers'
}

function inspect(id: string) {
  tool.value = undefined
  line.value = data.value?.orders.find(row => row.id === id)
}

function refresh() {
  line.value = undefined
  tool.value = undefined
  taskKind.value = ''
  reload()
}
</script>

<template>
  <div class="factory">
    <div class="heading">
      <div>
        <h1>经营驾驶舱</h1>
        <small v-if="data" class="muted">业务日期 {{ data.asOf }} · 当前授权范围
          <span v-if="data.orders.length">数据导入于 {{ localTime(data.orders[0].importedAt) }}</span>
        </small>
      </div>
      <div class="tools">
        <ElButton v-if="can('factory.import')" :icon="Upload" data-testid="factory-import"
          @click="tool = 'import'">导入数据</ElButton>
        <ElButton v-if="can('factory.ask')" :icon="ChatLineRound" data-testid="factory-assistant"
          type="primary" :disabled="!data" @click="tool = 'assistant'">岗位助手</ElButton>
      </div>
    </div>
    <LoadState v-if="!data" :error="error" @retry="reload" />
    <div v-else data-testid="factory-board">
      <nav aria-label="经营管理" class="tabs">
        <button v-for="(title, key) in tabs" :key="key" :aria-current="key === tab ? 'page' : undefined"
          :data-testid="'factory-tab-' + key" @click="open(key)">
          {{ title }} <span v-if="key === 'tasks' && data.summary.openTasks">{{ data.summary.openTasks }}</span>
        </button>
      </nav>
      <p v-if="!data.orders.length && tab === 'overview'" class="hint">
        暂无可见订单。{{ can('factory.import') ? '点击「导入数据」预览 ERP 导出文件，确认后即可查看经营分析。' : '请核对数据来源和账号权限。' }}
      </p>
      <FactoryOverview v-if="tab === 'overview'" :board="data" :finance="finance"
        @orders="open('orders', { initial: $event })" @open="drillDown" @line="inspect" />
      <FactoryOrders v-else-if="tab === 'orders'" :key="JSON.stringify(criteria)" :rows="data.orders" :finance="finance"
        v-bind="criteria" @line="inspect" />
      <template v-else-if="tab === 'materials'">
        <div class="filters">
          <button v-if="materialCode" class="badge" @click="materialCode = ''">{{ materialCode }} ×</button>
          <label class="check"><input v-model="shortage" type="checkbox" />只看缺料</label>
          <span class="muted">按交期分配可用库存，7 天需求包含已逾期的未完工用量。采购建议需人工确认。</span>
        </div>
        <TablePanel :key="String(shortage) + materialCode" :rows="materials" title="物料" prefix="factory-material"
          placeholder="搜索物料编码、名称或订单号" :search-text="row => [row.code, row.name, ...row.orderNos].join(' ')">
          <template #columns>
            <th>物料 / 单位</th><th>库存 / 预留</th><th>可用</th><th>7 天需求 / 缺口</th>
            <th>未完工需求</th><th>建议采购</th><th>采购日 / 需求日</th><th>订单与来源</th>
          </template>
          <template #default="{ row }">
            <td>{{ row.name }}<small>{{ row.code }} · {{ row.unit }}</small></td>
            <td data-label="库存 / 预留">{{ format(row.stock) }} / {{ format(row.reserved) }}</td>
            <td data-label="可用">{{ format(row.available) }}</td>
            <td data-label="7 天需求 / 缺口">
              <div>{{ format(row.demand7) }} / <b :class="{ danger: positive(row.shortage7) }">{{ format(row.shortage7) }}</b></div>
            </td>
            <td data-label="未完工需求">{{ format(row.demand) }}</td>
            <td data-label="建议采购">
              <div><b :class="{ danger: positive(row.suggested) }">{{ format(row.suggested) }}</b>
                <small>周期 {{ row.leadDays }} 天</small></div>
            </td>
            <td data-label="采购日 / 需求日">
              <div><time>{{ row.buyOn || '—' }}</time><small>{{ row.needOn || '—' }}</small></div>
            </td>
            <td data-label="订单与来源">
              <details>
                <summary>{{ row.orderNos.length }} 张订单</summary>
                <small>{{ row.source }} · 第 {{ row.sourceRow }} 行</small>
                <button v-for="use in row.usage" :key="use.lineId" class="link" @click="inspect(use.lineId)">
                  {{ lineTitle(use) }} · 单耗 {{ use.perUnit }} · 需求 {{ use.demand }} · 缺 {{ use.shortage }}
                </button>
              </details>
            </td>
          </template>
        </TablePanel>
      </template>
      <template v-else-if="tab === 'tasks'">
        <div class="filters">
          <select v-model="taskKind" aria-label="待办类型" data-testid="factory-task-kind">
            <option value="">全部待办</option>
            <option v-for="kind in taskTypes" :key="kind">{{ kind }}</option>
          </select>
          <span class="muted">按优先级和计划日期排序。超期事项自动升级，点击订单号查看可执行操作。</span>
        </div>
        <TablePanel :key="taskKind" :rows="tasks" title="待办" prefix="factory-task"
          placeholder="搜索订单号、负责人或待办事项" :search-text="row => [row.orderNo, row.assignee, row.title, row.kind].join(' ')">
          <template #columns>
            <th>订单号 / 节点</th><th>待办事项</th><th>优先级</th><th>负责人</th><th>计划日期</th><th>操作</th>
          </template>
          <template #default="{ row }">
            <td><button class="link" data-testid="factory-task-view" @click="inspect(row.lineId)">
              {{ lineTitle(row) }}</button><small>{{ row.stage }} · {{ row.kind }}</small></td>
            <td data-label="待办事项">{{ row.title }}</td>
            <td data-label="优先级">
              <span class="badge" :class="{ failed: row.priority === '高', warn: row.priority === '中' }">
                {{ row.priority }}{{ row.escalated ? ' · 已升级' : '' }}
              </span>
            </td>
            <td data-label="负责人">{{ row.assignee }}</td><td data-label="计划日期"><time>{{ row.plannedOn }}</time></td>
            <td class="actions"><button @click="inspect(row.lineId)">查看</button></td>
          </template>
        </TablePanel>
      </template>
      <template v-else-if="tab === 'customers'">
        <div class="filters">
          <label class="check"><input v-model="repeatOnly" type="checkbox" />只看复购客户</label>
          <span class="muted">同一客户在当前可见数据中有两张及以上订单视为复购。点击客户查看订单明细。</span>
        </div>
        <TablePanel :key="String(repeatOnly)" :rows="customers" title="客户" prefix="factory-customer"
          placeholder="搜索客户、订单号或产品款号"
          :search-text="row => [row.name, row.code, ...row.orderNos, ...row.productCodes].join(' ')">
          <template #columns>
            <th>客户</th><th>订单数</th><th>最近下单</th><th>产品款号</th><th v-if="hasTotals">订单金额</th><th>复购情况</th>
          </template>
          <template #default="{ row }">
            <td><button class="link" data-testid="factory-customer-view" @click="open('orders', { customer: row.code })">
              {{ row.name }}</button><small>{{ row.code }}</small></td>
            <td data-label="订单数">{{ row.orders }} 张</td>
            <td data-label="最近下单"><time>{{ row.lastOrderDate }}</time></td>
            <td data-label="产品款号">{{ row.productCodes.join('、') }}</td>
            <td v-if="hasTotals" data-label="订单金额">
              <div v-if="row.amounts.length">
                <div v-for="value in row.amounts" :key="value.currency">{{ value.currency }} {{ format(value.total) }}</div>
              </div>
              <span v-else>—</span>
            </td>
            <td data-label="复购情况">
              <span class="badge" :class="{ inactive: row.orders < 2 }">{{ row.orders > 1 ? '已复购' : '单次下单' }}</span>
            </td>
          </template>
        </TablePanel>
      </template>
      <TablePanel v-else :rows="data.history" title="处理记录" prefix="factory-history"
        placeholder="搜索订单号、操作人或处理说明"
        :search-text="row => [row.orderNo, row.actor, actionNames[row.action], row.note].join(' ')">
        <template #columns>
          <th>订单号</th><th>处理时间</th><th>操作人</th><th>操作</th><th>节点</th><th>处理说明</th>
        </template>
        <template #default="{ row }">
          <td><button class="link" @click="inspect(row.lineId)">{{ lineTitle(row) }}</button></td>
          <td data-label="处理时间"><time>{{ localTime(row.at) }}</time></td>
          <td data-label="操作人">{{ row.actor }}</td>
          <td data-label="操作">{{ actionNames[row.action] || row.action }}</td>
          <td data-label="节点">{{ row.fromStage }}{{ row.fromStage === row.toStage ? '' : ' → ' + row.toStage }}</td>
          <td data-label="处理说明">
            <div>{{ row.note || '—' }}
              <small v-if="row.action === 'assign'">{{ row.assignee }} · {{ row.plannedOn }}</small>
              <small v-if="row.action === 'progress'">生产进度 {{ row.progress }}%</small>
            </div>
          </td>
        </template>
      </TablePanel>
      <FactoryOrder v-if="line" :row="line" :finance="finance" :history="data.history.filter(item => item.lineId === line?.id)"
        @closed="line = undefined" @refresh="refresh" />
      <FactoryAssistant v-if="tool === 'assistant'" :orders="data.orders" :materials="data.materials"
        @closed="tool = undefined" @locate="inspect" @material="open('materials'); materialCode = $event" />
    </div>
    <FactoryImport v-if="tool === 'import'" @closed="tool = undefined" @saved="refresh" />
  </div>
</template>

<style scoped>
.factory { font-variant-numeric: tabular-nums; }
.heading, .tabs, .filters { display: flex; align-items: center; }
.heading { flex-wrap: wrap; }
.heading small span::before { content: ' · '; }
.tools { display: flex; }
.tabs { gap: 25px; margin-bottom: 20px; border-bottom: 1px solid #d4e1e5; overflow-x: auto; }
.tabs button { color: #526976; padding: 10px 0 12px; white-space: nowrap; border-bottom: 3px solid transparent; }
.tabs button:hover, .tabs [aria-current], .link, summary { color: var(--el-color-primary); }
.tabs [aria-current] { border-color: var(--el-color-primary); font-weight: 600; }
.tabs span { background: #dfefec; color: #007266; padding: 2px 6px; border-radius: 5px; font-size: 12px; }
.hint { padding: 14px 18px; background: #e4f4ef; color: #11635d; margin-bottom: 14px; border-radius: 8px; }
.filters { gap: 12px; margin-bottom: 14px; flex-wrap: wrap; }
.filters select { width: auto; }
.link { text-align: left; overflow-wrap: anywhere; }
.link:hover { text-decoration: underline; }
.warn { background: #fff4dd; color: #915811; }
summary { cursor: pointer; white-space: nowrap; }
details button { display: block; margin: 10px 0; }
@media (min-width: 801px) {
  th, td { padding: 14px; }
}
@media (max-width: 800px) {
  .tabs { gap: 20px; }
  td[data-label]::before { max-width: 42%; text-align: left; white-space: normal; }
}
@media (max-width: 560px) {
  .tabs { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 4px;
    border-bottom: 0; background: #e7eeef; border-radius: 8px; padding: 4px; margin-bottom: 14px; }
  .tabs button { border-bottom: 0; border-radius: 6px; padding: 8px 0; font-size: 13px; }
  .tabs [aria-current] { background: white; box-shadow: 0 1px 3px #133d3b14; }
  .heading small span { display: block; }
  .heading small span::before { content: none; }
}
</style>
