<script setup lang="ts">
import { computed } from 'vue'
import { ElIcon } from 'element-plus'
import { ArrowRight, Bell, Box, Calendar, DocumentChecked, User } from '@element-plus/icons-vue'
import { format, lineTitle, positive, stages, type Board } from './factory'

const props = defineProps<{ board: Board; finance: boolean }>()
const emit = defineEmits<{
  orders: [filter?: string]
  open: [tab: 'tasks' | 'customers' | 'materials']
  line: [id: string]
}>()
const { summary, orders, materials, tasks, customers } = props.board
const distribution = computed(() => {
  const counts = new Map<string, number>()
  for (const line of orders) counts.set(line.stage, (counts.get(line.stage) || 0) + 1)
  return stages.map(name => {
    const count = counts.get(name) ?? 0
    return { name, count, width: (orders.length ? count / orders.length * 100 : 0) + '%' }
  })
})
const fulfillment = summary.orders ? Math.round(100 * summary.completed / summary.orders) : null
const urgent = materials.filter(item => positive(item.shortage7))
const focus = tasks.slice(0, 4)
</script>

<template>
  <section class="stack">
    <div class="metrics">
      <button class="panel metric" @click="emit('orders')">
        <span>订单总数</span><ElIcon><DocumentChecked /></ElIcon>
        <strong>{{ format(summary.orders) }}</strong><small>今日新增 {{ summary.newToday }} 张</small>
      </button>
      <button class="panel metric blue" @click="emit('orders', '待交付')">
        <span>待交付订单</span><ElIcon><Calendar /></ElIcon>
        <strong>{{ format(summary.pending) }}</strong><small>已完成 {{ summary.completed }} 张</small>
      </button>
      <button class="panel metric red" @click="emit('orders', '风险')">
        <span>风险订单</span><ElIcon><Bell /></ElIcon>
        <strong>{{ format(summary.overdue + summary.atRisk) }}</strong>
        <small>延期 {{ summary.overdue }} · 预警 {{ summary.atRisk }}</small>
      </button>
      <button class="panel metric amber" @click="emit('open', 'materials')">
        <span>缺料品种</span><ElIcon><Box /></ElIcon>
        <strong>{{ format(summary.shortages) }}</strong><small>未来 7 天短缺 {{ urgent.length }} 种</small>
      </button>
      <button class="panel metric violet" @click="emit('open', 'customers')">
        <span>复购客户</span><ElIcon><User /></ElIcon>
        <strong>{{ format(summary.repeatCustomers) }}</strong><small>共 {{ customers.length }} 位客户</small>
      </button>
    </div>
    <section v-if="finance && summary.amounts.length" class="panel revenue" data-testid="factory-revenue">
      <h2>订单金额</h2>
      <div v-for="amount in summary.amounts" :key="amount.currency" class="currency">
        <b>{{ amount.currency }}</b>
        <span>本周 <strong>{{ format(amount.week) }}</strong></span>
        <span>本月 <strong>{{ format(amount.month) }}</strong></span>
      </div>
    </section>
    <div class="split">
      <section class="panel">
        <div class="panel-title"><h2>交付进度</h2><span class="muted">{{ summary.lines }} 条订单明细</span></div>
        <div class="delivery">
          <div class="rate">
            <div class="ring" :style="{ '--rate': (fulfillment ?? 0) + '%' }">
              <strong>{{ fulfillment === null ? '—' : fulfillment + '%' }}</strong>
            </div>
            <b>订单完成率</b>
            <span class="muted">{{ summary.completed }} / {{ summary.orders }} 张</span>
          </div>
          <div class="stages">
            <button v-for="stage in distribution" :key="stage.name" :disabled="!stage.count"
              @click="emit('orders', stage.name)">
              {{ stage.name }}
              <span><i :style="{ width: stage.width }"></i></span>
              <b>{{ stage.count }}</b>
            </button>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-title">
          <h2>优先待办</h2><button class="more" @click="emit('open', 'tasks')">
            全部 {{ summary.openTasks }} 项 <ElIcon><ArrowRight /></ElIcon>
          </button>
        </div>
        <div v-if="!focus.length" class="quiet">暂无待处理事项</div>
        <button v-for="task in focus" :key="task.id" class="task" @click="emit('line', task.lineId)">
          <span class="badge" :class="{ failed: task.priority === '高', warn: task.priority === '中' }">
            {{ task.escalated ? '已升级' : task.priority + '优先' }}
          </span>
          <span class="truncate">{{ task.title }}
            <small class="truncate muted">{{ lineTitle(task) }} · {{ task.assignee || '未分配' }}</small>
          </span>
          <time>{{ task.plannedOn || '—' }}</time>
        </button>
      </section>
    </div>
    <section v-if="urgent.length" class="panel">
      <div class="panel-title">
        <h2>未来 7 天缺料</h2><button class="more" @click="emit('open', 'materials')">
          查看库存 <ElIcon><ArrowRight /></ElIcon>
        </button>
      </div>
      <div class="scroll">
        <table aria-label="七日缺料">
          <thead><tr><th>物料</th><th>可用库存</th><th>七日需求</th><th>预计缺口</th><th>建议采购日</th></tr></thead>
          <tbody>
            <tr v-for="item in urgent.slice(0, 5)" :key="item.id">
              <td>{{ item.name }} · {{ item.code }}</td>
              <td data-label="可用库存">{{ format(item.available) }} {{ item.unit }}</td>
              <td data-label="七日需求">{{ format(item.demand7) }} {{ item.unit }}</td>
              <td data-label="预计缺口" class="danger">{{ format(item.shortage7) }} {{ item.unit }}</td>
              <td data-label="建议采购日">{{ item.buyOn || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>
</template>

<style scoped>
.metrics { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 14px; }
.metric { position: relative; padding: 18px; text-align: left; --paint: #047c71; --wash: #e5f5f1; }
.metric.blue { --paint: #316ba7; --wash: #eaf3ff; }
.metric.red { --paint: #ba4943; --wash: #fff0ee; }
.metric.amber { --paint: #a4671d; --wash: #fff5df; }
.metric.violet { --paint: #715ca4; --wash: #f1edfb; }
.metric:hover { border-color: var(--paint); }
.metric span { color: #435d69; font-weight: 550; }
.metric .el-icon { position: absolute; right: 14px; top: 14px; color: var(--paint);
  background: var(--wash); border-radius: 8px; width: 32px; height: 32px; font-size: 18px; }
.metric strong { display: block; font-size: 30px; font-weight: 650; margin-top: 10px; }
.metric small { color: var(--muted); font-size: 13px; }
.revenue, .currency, .more { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 24px; }
.revenue { padding: 16px 22px; }
.currency { color: var(--muted); }
.currency b { color: var(--el-color-primary); }
.currency strong { color: var(--ink); margin-left: 5px; font-size: 17px; }
.split { align-items: stretch; gap: 16px; }
.delivery { display: grid; grid-template-columns: 38% 1fr; align-items: center; padding: 16px 22px; gap: 16px; }
.rate, .ring { display: grid; justify-items: center; align-items: center; gap: 5px; }
.ring { width: min(112px, 100%); aspect-ratio: 1; border-radius: 50%; margin-bottom: 6px;
  background: conic-gradient(#077d71 var(--rate), #e8f1f1 var(--rate)); }
.ring strong { width: 83%; aspect-ratio: 1; border-radius: 50%; background: white; display: grid;
  place-items: center; font-size: 21px; color: var(--el-color-primary); }
.stages button { width: 100%; display: grid; grid-template-columns: 56px 1fr minmax(24px, auto);
  align-items: center; text-align: left; gap: 10px; line-height: 30px; font-size: 13px; }
.stages button:hover:not(:disabled) { color: var(--el-color-primary); text-decoration: underline; }
.stages button:disabled { cursor: default; color: var(--muted); }
.stages span, .stages i { display: block; height: 6px; border-radius: 5px; background: #eaf1f1; }
.stages i { background: #22a897; }
.stages b { text-align: right; }
.more { color: var(--el-color-primary); gap: 4px; }
.quiet { min-height: 210px; display: grid; place-items: center; color: var(--muted); }
.task { display: grid; width: 100%; grid-template-columns: auto 1fr auto; text-align: left;
  padding: 12px 22px; align-items: center; gap: 14px; }
.task + .task { border-top: 1px solid #e8eef0; }
.task:hover { background: #f5faf9; }
.warn { background: #fff5df; color: #915811; }
@media (max-width: 1220px) {
  .metrics { grid-template-columns: repeat(auto-fit, minmax(155px, 1fr)); }
  .metric { padding: 14px; }
  .metric .el-icon { top: 9px; right: 10px; }
}
@media (max-width: 800px) {
  .metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .metric:last-child { grid-column: 1 / -1; display: flex; align-items: center; gap: 14px; }
  .metric:last-child strong { margin: 0; }
  .metric strong { font-size: 25px; }
  .metric .el-icon { width: 26px; height: 26px; font-size: 15px; }
  .delivery { padding: 12px; grid-template-columns: 33% 1fr; }
  .ring strong { font-size: 17px; }
  .revenue { padding: 15px; gap: 12px; }
  .currency { width: 100%; gap: 10px 18px; }
  .currency strong { font-size: 15px; }
  .task { padding: 12px; gap: 9px; }
}
</style>
