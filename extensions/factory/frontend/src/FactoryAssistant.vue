<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElDialog, ElIcon } from 'element-plus'
import { ChatLineRound, Position } from '@element-plus/icons-vue'
import { factory, type Answer, type Material, type OrderLine } from './factory'

const props = defineProps<{ orders: OrderLine[]; materials: Material[] }>()
const emit = defineEmits<{ closed: []; locate: [lineId: string]; material: [code: string] }>()
const visible = ref(true)
const roles = ['老板', '总经理', '业务员', '跟单员', '采购', '仓库', '生产主管', '设计人员', '财务']
const role = ref(roles[0])
const suggestions = [
  '目前最需要关注的三个经营问题是什么？', '哪些订单可能延期？', '未来七天哪些材料短缺？',
  '生产进度如何？', '哪些客户复购？', '哪些产品最近返单较多？', '本月哪个客户贡献最大？',
]
const question = ref('')
const answer = ref<Answer>()
const error = ref('')
const pending = ref(false)
// 只给能与本次快照逐字核对的引用提供跳转，防止同名订单、跨批次或旧版本误定位。
const locations = computed(() => (answer.value?.sources ?? []).map(source => {
  const line = props.orders.find(row => source ===
    `${row.source} 第${row.sourceRow}行 · ${row.orderNo} / ${row.lineNo} · ${row.productCode} · 批次 ${row.batchId} · v${row.version}`)
  const material = props.materials.find(row => source === `${row.source} 第${row.sourceRow}行 · ${row.code} · 批次 ${row.batchId}`)
  const label = source.replace(/(· 批次 [0-9a-f]{8})-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}(?=$| · v[0-9]+$)/i, '$1…')
  return { source, label, line, material }
}))

function reset() {
  error.value = ''
  answer.value = undefined
}

async function ask() {
  const text = question.value.trim()
  if (!text || pending.value) return
  reset()
  pending.value = true
  try {
    answer.value = await factory.ask(text, role.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="岗位助手" align-center width="min(660px, 94vw)"
    :close-on-click-modal="false" @closed="emit('closed')">
    <form id="factory-ask-form" class="stack" @submit.prevent="ask">
      <div class="role">
        <label>岗位
          <select v-model="role" data-testid="factory-role" :disabled="pending" @change="reset">
            <option v-for="name in roles" :key="name">{{ name }}</option>
          </select>
        </label>
        <span class="muted">切换岗位仅调整解答视角，不改变数据权限。</span>
      </div>
      <div class="questions">
        <button v-for="item in suggestions" :key="item" type="button" :disabled="pending"
          @click="question = item; reset()">{{ item }}</button>
      </div>
      <div>
        <label for="factory-question">经营问题</label>
        <textarea id="factory-question" v-model="question" data-testid="factory-question"
          rows="3" maxlength="500" :disabled="pending" placeholder="选择上方问题，或输入想了解的经营情况"
          @input="reset" @keydown.ctrl.enter.prevent="ask" />
      </div>
      <p v-if="error" role="alert">{{ error }}</p>
      <p v-if="pending" role="status" class="muted">正在核对经营数据…</p>
      <section v-if="answer" class="answer" aria-live="polite">
        <div class="meta">
          <ElIcon><ChatLineRound /></ElIcon>
          {{ answer.mode }} <span class="muted">截至 {{ answer.asOf }}</span>
        </div>
        <p data-testid="factory-answer">{{ answer.answer }}</p>
        <div class="sources" data-testid="factory-sources">
          <strong>数据依据</strong>
          <div v-for="(item, index) in locations" :key="index">
            <button v-if="item.line" type="button" :title="item.source" @click="emit('locate', item.line.id)">
              {{ item.label }} ↗
            </button>
            <button v-else-if="item.material" type="button" :title="item.source" @click="emit('material', item.material.code)">
              {{ item.label }} ↗
            </button>
            <span v-else :title="item.source">{{ item.label }}</span>
          </div>
          <span v-if="!locations.length">暂无可引用的数据</span>
        </div>
      </section>
    </form>
    <template #footer>
      <ElButton data-testid="factory-close" @click="visible = false">关闭</ElButton>
      <ElButton type="primary" native-type="submit" form="factory-ask-form" :icon="Position"
        data-testid="factory-ask" :disabled="!question.trim()" :loading="pending">提问</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.questions, .role, .role label, .meta { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.role label { flex-wrap: nowrap; white-space: nowrap; }
.role select { width: 120px; margin: 0 6px 0 0; }
.questions button { padding: 5px 10px; background: #f5f9fa; color: #425965;
  font-size: 13px; border-radius: 6px; border: 1px solid var(--line); }
.questions button:hover, .sources button { color: var(--el-color-primary); }
.questions button:hover { border-color: #65b9af; }
.answer { padding: 16px; background: #f4faf9; border-radius: 10px; }
.meta { color: var(--el-color-primary); font-weight: 600; }
.meta span { margin-left: auto; font-weight: 400; }
.answer p { white-space: pre-wrap; margin: 12px 0; color: var(--ink); }
.sources { border-top: 1px solid var(--line); padding-top: 10px; max-height: 17vh;
  overflow-y: auto; color: var(--muted); font-size: 13px; }
.sources strong { margin-right: 8px; }
.sources button { text-align: left; text-decoration: underline; }
</style>
