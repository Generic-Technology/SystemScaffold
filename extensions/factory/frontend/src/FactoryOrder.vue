<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElDialog, ElIcon, ElMessage } from 'element-plus'
import { Check } from '@element-plus/icons-vue'
import { ApiError, localTime } from './api'
import { actionNames, factory, format, lineTitle, stages, type Action, type Board, type OrderLine } from './factory'

const props = defineProps<{ row: OrderLine; history: Board['history']; finance: boolean }>()
const emit = defineEmits<{ closed: []; refresh: [] }>()
const { row } = props
const position = stages.indexOf(row.stage)
const visible = ref(true)
const action = ref<Action>()
const assignee = ref(row.assignee)
const plannedOn = ref(row.plannedOn)
const progress = ref(String(row.progress))
const note = ref('')
const error = ref('')
const pending = ref(false)
const conflict = ref(false)
const required = computed(() => ['reject', 'report', 'resolve'].includes(action.value ?? ''))

function select(next?: Action) {
  action.value = next
  error.value = ''
  note.value = ''
}

async function submit() {
  const name = action.value
  if (!name || !row.actions.includes(name) || pending.value || conflict.value) return
  pending.value = true
  error.value = ''
  try {
    if (required.value && !note.value.trim()) throw new Error('请填写处理说明。')
    if (name === 'assign' && (!assignee.value.trim() || !plannedOn.value)) throw new Error('请填写负责人和计划完成日期。')
    await factory.act({
      id: row.id, version: row.version, action: name,
      ...(name === 'assign' ? { assignee: assignee.value.trim(), plannedOn: plannedOn.value } : {}),
      ...(name === 'progress' ? { progress: Number(progress.value) } : {}),
      ...(note.value.trim() ? { note: note.value.trim() } : {}),
    })
    ElMessage.success('已记录本次操作')
    emit('refresh')
  } catch (e) {
    conflict.value = e instanceof ApiError && [404, 409].includes(e.status)
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" :title="lineTitle(row)" align-center width="min(760px, 94vw)"
    :close-on-click-modal="false" :show-close="!pending" :close-on-press-escape="!pending" @closed="emit('closed')">
    <section data-testid="factory-order-detail" class="stack">
      <div class="headline">
        <strong>{{ row.customerName }} · {{ row.productName }}</strong>
        <span class="badge">{{ row.stage }} · {{ row.approval }}</span>
      </div>
      <p v-if="row.issue" class="issue">未解决异常 · {{ row.issue }}</p>
      <form v-if="action" id="factory-action" class="editor stack" @submit.prevent="submit">
        <strong>{{ actionNames[action] }}</strong>
        <div v-if="action === 'assign'" class="form-grid">
          <label>负责人
            <input v-model="assignee" data-testid="factory-assignee" maxlength="80" required :disabled="pending" />
          </label>
          <label>计划完成日期
            <input v-model="plannedOn" data-testid="factory-planned-on" type="date" :min="row.orderedOn"
              max="9999-12-31" required :disabled="pending" />
          </label>
        </div>
        <label v-else-if="action === 'progress'">生产进度（%）
          <input v-model="progress" data-testid="factory-progress" type="number" step="1" min="0" max="100"
            required :disabled="pending" />
        </label>
        <p v-else-if="action === 'submit'">提交后将等待审批，审批通过后进入「{{ row.nextStage }}」。</p>
        <p v-else-if="action === 'approve'">审批通过后，当前明细将从「{{ row.stage }}」进入「{{ row.nextStage }}」。</p>
        <p v-else-if="action === 'reject'">驳回后，明细将保留在当前节点，由负责人重新提交。</p>
        <div>
          <label for="factory-note">处理说明 <span v-if="required" class="required">*</span>
            <span v-else class="optional">选填</span>
          </label>
          <textarea id="factory-note" v-model="note" data-testid="factory-note" maxlength="300"
            rows="3" :required="required" :disabled="pending" />
        </div>
        <p v-if="error" role="alert">{{ error }}</p>
      </form>
      <template v-else>
        <ol aria-label="跟单节点">
          <li v-for="(label, index) in stages" :key="label"
            :class="{ done: index < position, current: index === position }"
            :aria-current="index === position ? 'step' : undefined">
            <span><ElIcon v-if="index < position"><Check /></ElIcon><template v-else>{{ index + 1 }}</template></span>
            {{ label }}
          </li>
        </ol>
        <dl class="info">
          <div><dt>产品款号</dt><dd>{{ row.productCode }}</dd></div>
          <div><dt>订单数量</dt><dd>{{ format(row.quantity) }}</dd></div>
          <div v-if="finance && row.amount != null"><dt>明细金额</dt><dd>{{ row.currency }} {{ format(row.amount) }}</dd></div>
          <div><dt>下单日期</dt><dd>{{ row.orderedOn }}</dd></div>
          <div><dt>订单交期</dt><dd>{{ row.dueOn }} · {{ row.risk }}</dd></div>
          <div><dt>生产进度</dt><dd>{{ row.progress }}%</dd></div>
          <div><dt>负责人</dt><dd>{{ row.assignee || '未分配' }}</dd></div>
          <div><dt>计划完成</dt><dd>{{ row.plannedOn || '未设置' }}</dd></div>
          <div><dt>关联物料</dt><dd>{{ row.materialCodes.join('、') || '—' }}</dd></div>
        </dl>
        <details>
          <summary>追溯来源 · {{ row.source }} · 第 {{ row.sourceRow }} 行</summary>
          <p>批次 {{ row.batchId }} · {{ localTime(row.importedAt) }} 导入</p>
        </details>
        <details v-if="history.length">
          <summary>处理记录 · {{ history.length }} 条</summary>
          <p v-for="event in history" :key="event.id">
            {{ localTime(event.at) }} · {{ event.actor }} · {{ actionNames[event.action] || event.action }}
            <span v-if="event.note"> · {{ event.note }}</span>
          </p>
        </details>
      </template>
    </section>
    <template #footer>
      <div class="buttons">
        <ElButton data-testid="factory-close" :disabled="pending" @click="visible = false">关闭</ElButton>
        <ElButton v-if="conflict" type="primary" @click="emit('refresh')">刷新列表</ElButton>
        <template v-else-if="action">
          <ElButton :disabled="pending" @click="select()">返回</ElButton>
          <ElButton native-type="submit" form="factory-action" data-testid="factory-action-confirm"
            :type="action === 'reject' ? 'danger' : 'primary'" :loading="pending">确认{{ actionNames[action] }}</ElButton>
        </template>
        <template v-else>
          <ElButton v-for="item in row.actions" :key="item" :data-testid="'factory-action-' + item"
            :type="['approve', 'submit', 'progress', 'resolve'].includes(item) ? 'primary' : 'default'"
            @click="select(item)">{{ actionNames[item] }}</ElButton>
        </template>
      </div>
    </template>
  </ElDialog>
</template>

<style scoped>
.headline, .buttons { display: flex; align-items: center; justify-content: space-between; gap: 9px; flex-wrap: wrap; }
.headline strong { font-size: 16px; color: var(--ink); }
.issue { padding: 10px 14px; background: #fff3f1; color: #a03934; border-radius: 8px; }
.editor, ol { background: #f5f9fa; padding: 16px; border-radius: 8px; }
.editor strong { color: var(--el-color-primary); }
ol { margin: 0; display: grid; grid-template-columns: repeat(8, 1fr); list-style: none; gap: 12px 0; }
li { font-size: 13px; text-align: center; color: var(--muted); }
li span { display: grid; place-items: center; width: 26px; height: 26px; border-radius: 50%; margin: 0 auto 7px;
  background: white; border: 1px solid var(--line); }
li.done span { background: #e0f4ee; color: var(--el-color-primary); border-color: transparent; }
li.current { color: var(--el-color-primary); font-weight: 600; }
li.current span { background: var(--el-color-primary); color: white; border-color: transparent; }
.info { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
dt { color: var(--muted); font-size: 13px; }
dd { margin-top: 2px; color: var(--ink); font-weight: 550; }
details { color: var(--muted); font-size: 13px; border-top: 1px solid var(--line); padding-top: 12px; }
details p { margin-top: 6px; }
summary { cursor: pointer; }
.buttons { justify-content: flex-end; }
.buttons .el-button { margin-left: 0; }
@media (max-width: 600px) {
  ol { grid-template-columns: repeat(4, 1fr); padding: 10px; }
  .info { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
