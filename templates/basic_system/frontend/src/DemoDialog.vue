<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElButton, ElDialog, ElMessage } from 'element-plus'
import { localTime } from './api'
import { demoApi as api, amount, type Demo, type DemoInput } from './demo'

const titles = { create: '新增示例', edit: '编辑示例', view: '示例详情', delete: '删除示例' }
const props = defineProps<{ mode: keyof typeof titles; row?: Demo; can: (permission: string) => boolean }>()
const emit = defineEmits<{
  saved: [row: Demo]
  removed: [id: string]
  closed: []
}>()

const visible = ref(true)
const pending = ref(false)
const error = ref('')
const detail = ref<Demo>()
const name = ref(props.row?.name ?? '')
const description = ref(props.row?.description ?? '')
const cost = ref(String(props.row?.cost ?? ''))
const profit = ref(String(props.row?.profit ?? ''))
const costVisible = props.can('demo.cost') && (!props.row || props.row.costVisible)
const profitVisible = props.can('demo.profit') && (!props.row || props.row.profitVisible)
const nameField = ref<HTMLInputElement>()

onMounted(async () => {
  if (props.mode !== 'view' || !props.row) return
  try {
    detail.value = await api.get(props.row.id)
  } catch (e) {
    error.value = (e as Error).message
  }
})

function parseAmount(value: string, label: string) {
  const text = value.trim()
  if (!text) return null
  if (!/^-?\d{1,14}(\.\d{1,2})?$/.test(text)) throw new Error(label + '最多为 14 位整数和 2 位小数。')
  const result = Number(text)
  if (label === '成本' && result < 0) throw new Error('成本不能为负数。')
  // Prevent silent rounding at the precision limit of a JSON number.
  const [integer, fraction = ''] = text.split('.')
  if (BigInt(integer + fraction.padEnd(2, '0')) !== BigInt(result.toFixed(2).replace('.', ''))) {
    throw new Error(label + '超出可精确表示的范围。')
  }
  return result
}

async function submit() {
  if (pending.value || props.mode === 'view') return
  if (props.mode !== 'delete' && !name.value.trim()) {
    error.value = '请填写示例名称。'
    nameField.value?.focus()
    return
  }
  error.value = ''
  pending.value = true
  try {
    if (props.mode === 'delete' && props.row) {
      await api.remove(props.row.id)
      emit('removed', props.row.id)
      ElMessage.success('已删除示例')
    } else {
      const data: DemoInput = { name: name.value.trim(), description: description.value }
      if (costVisible && cost.value !== String(props.row?.cost ?? '')) data.cost = parseAmount(cost.value, '成本')
      if (profitVisible && profit.value !== String(props.row?.profit ?? '')) data.profit = parseAmount(profit.value, '利润')
      const result = props.row ? await api.update(props.row.id, data) : await api.create(data)
      emit('saved', result)
      ElMessage.success(props.row ? '已保存修改' : '已新增示例')
    }
    visible.value = false
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" :title="titles[mode]" align-center width="min(480px, 92vw)"
    :close-on-click-modal="false" :show-close="!pending" :close-on-press-escape="!pending"
    @opened="nameField?.focus()" @closed="emit('closed')">
    <template v-if="mode === 'view'">
      <dl v-if="detail" class="detail" data-testid="demo-detail">
        <dt>名称</dt><dd>{{ detail.name }}</dd>
        <dt>描述</dt><dd>{{ detail.description || '暂无描述' }}</dd>
        <template v-if="can('demo.cost') && detail.costVisible">
          <dt>成本</dt><dd data-testid="demo-detail-cost">{{ amount(detail.cost) }}</dd>
        </template>
        <template v-if="can('demo.profit') && detail.profitVisible">
          <dt>利润</dt><dd data-testid="demo-detail-profit">{{ amount(detail.profit) }}</dd>
        </template>
        <dt>更新时间</dt><dd>{{ localTime(detail.updatedAt) }}</dd>
        <dt>记录 ID</dt><dd>{{ detail.id }}</dd>
      </dl>
      <p v-else-if="!error" role="status">正在加载详情…</p>
    </template>
    <p v-else-if="mode === 'delete'">确定要删除「<strong>{{ row?.name }}</strong>」吗？删除后无法恢复。</p>
    <form v-else id="demo-form" @submit.prevent="submit">
      <label for="name">名称 <span class="required">*</span></label>
      <input id="name" ref="nameField" v-model="name" data-testid="demo-name" maxlength="80"
        placeholder="请输入示例名称" aria-required="true" :disabled="pending" />
      <label for="description">描述 <span class="optional">选填</span></label>
      <textarea id="description" v-model="description" data-testid="demo-description" rows="4"
        maxlength="500" placeholder="补充说明或备注" :disabled="pending"></textarea>
      <div class="limit">{{ description.length }} / 500</div>
      <div v-if="costVisible || profitVisible" class="form-grid">
        <label v-if="costVisible">成本
          <input v-model="cost" data-testid="demo-cost" inputmode="decimal" placeholder="选填" :disabled="pending" />
        </label>
        <label v-if="profitVisible">利润
          <input v-model="profit" data-testid="demo-profit" inputmode="decimal" placeholder="选填" :disabled="pending" />
        </label>
      </div>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <template #footer>
      <ElButton data-testid="demo-cancel" :disabled="pending" @click="visible = false">
        {{ mode === 'view' ? '关闭' : '取消' }}
      </ElButton>
      <ElButton v-if="mode === 'delete'" data-testid="demo-confirm-delete" type="danger"
        :loading="pending" @click="submit">确认删除</ElButton>
      <ElButton v-else-if="mode !== 'view'" data-testid="demo-submit" type="primary"
        native-type="submit" form="demo-form" :loading="pending">保存</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
#demo-form input + label { margin-top: 16px; }
</style>
