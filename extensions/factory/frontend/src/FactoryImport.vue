<script setup lang="ts">
import { ref } from 'vue'
import { ElButton, ElDialog, ElIcon, ElMessage } from 'element-plus'
import { Download, Warning } from '@element-plus/icons-vue'
import { factory, type Preview } from './factory'

const emit = defineEmits<{ closed: []; saved: [] }>()
const visible = ref(true)
const exampleUrl = import.meta.env.BASE_URL + 'factory-example.csv'
const source = ref('')
const file = ref<File>()
const preview = ref<Preview>()
const confirmed = ref(false)
const pending = ref(false)
const error = ref('')

function reset() {
  preview.value = undefined
  confirmed.value = false
  error.value = ''
}

function select(event: Event) {
  reset()
  file.value = (event.target as HTMLInputElement).files?.[0]
  if (!file.value) return
  if (!/\.(csv|xlsx)$/i.test(file.value.name)) error.value = '请选择 CSV 或 XLSX 文件。'
  else if (!file.value.size || file.value.size > 2 * 1024 * 1024) error.value = '文件不能为空或超过 2 MB。'
  if (error.value) file.value = undefined
}

async function submit(commit: boolean) {
  if (pending.value || !source.value.trim() || !file.value) return
  if (commit && (!preview.value || preview.value.duplicate || !confirmed.value)) return
  pending.value = true
  error.value = ''
  try {
    const result = await factory.upload(file.value, source.value.trim(), commit ? preview.value : undefined)
    if (commit) {
      ElMessage.success('已导入经营数据')
      visible.value = false
      emit('saved')
    } else {
      preview.value = result
      confirmed.value = false
    }
  } catch (e) {
    reset()
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="全量导入经营数据" align-center width="min(720px, 94vw)"
    :close-on-click-modal="false" :show-close="!pending" :close-on-press-escape="!pending" @closed="emit('closed')">
    <div class="stack">
      <div class="notice">
        <ElIcon><Warning /></ElIcon>
        <span>确认导入后，旧批次将封存，工作台切换到新批次。预览不会写入业务数据，导入不会回写 ERP。</span>
      </div>
      <label>数据来源
        <input v-model="source" data-testid="factory-import-source" placeholder="例如，宏图 ERP 月末导出"
          maxlength="80" :disabled="pending" required @input="reset" />
      </label>
      <label>订单与物料文件
        <input type="file" accept=".csv,.xlsx" data-testid="factory-import-file" :disabled="pending" @change="select" />
        <small class="muted">最大 2 MB。CSV 使用 UTF-8 编码，XLSX 的日期请填写 YYYY-MM-DD 格式的文本。</small>
      </label>
      <div class="sample">
        <a :href="exampleUrl" download><ElIcon><Download /></ElIcon>下载 CSV 样例</a>
        <span class="muted">样例仅供联调，请勿导入正式环境。</span>
      </div>
      <section v-if="preview" data-testid="factory-import-result" class="stack">
        <div class="counts">
          <span>文件 {{ preview.rows }} 行</span><span>{{ preview.orders }} 张订单</span>
          <span>{{ preview.lines }} 条明细</span><span>{{ preview.materials }} 种物料</span>
        </div>
        <div v-if="preview.sample.length" class="scroll">
          <table aria-label="订单样本">
            <thead><tr><th>订单号</th><th>客户</th><th>产品</th><th>数量</th><th>交期</th></tr></thead>
            <tbody>
              <tr v-for="(row, index) in preview.sample" :key="index">
                <td>{{ row.orderNo }}</td>
                <td data-label="客户">{{ row.customer }}</td><td data-label="产品">{{ row.product }}</td>
                <td data-label="数量">{{ row.quantity }}</td><td data-label="交期">{{ row.dueOn }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-if="preview.warnings.length" class="warnings">
          <p v-for="(warning, index) in preview.warnings" :key="index">{{ warning }}</p>
        </div>
        <p v-if="preview.duplicate" role="status">该文件已导入，请核对来源和文件后重试。</p>
        <label v-else class="check">
          <input v-model="confirmed" type="checkbox" data-testid="factory-import-confirm" :disabled="pending" />
          我已核对数据和来源，同意封存旧批次并全量导入。
        </label>
      </section>
      <p v-if="error" role="alert">{{ error }}</p>
    </div>
    <template #footer>
      <ElButton :disabled="pending" data-testid="factory-close" @click="visible = false">取消</ElButton>
      <ElButton v-if="!preview || preview.duplicate" type="primary" data-testid="factory-import-preview"
        :loading="pending" :disabled="!source.trim() || !file" @click="submit(false)">预览数据</ElButton>
      <ElButton v-else type="primary" data-testid="factory-import-commit" :loading="pending"
        :disabled="!confirmed" @click="submit(true)">确认导入</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.notice, .warnings { padding: 12px; border-radius: 8px; background: #fff7e7; color: #895515; }
.notice, .sample, a, .counts { display: flex; align-items: center; gap: 8px; }
.notice .el-icon { font-size: 18px; flex-shrink: 0; }
.sample, .counts { flex-wrap: wrap; gap: 8px 16px; }
a { color: var(--el-color-primary); font-weight: 600; }
.counts { border-top: 1px solid var(--line); padding-top: 14px; font-weight: 600; }
.scroll { max-height: 26vh; border: 1px solid var(--line); border-radius: 8px; }
.warnings { max-height: 18vh; overflow-y: auto; }
input[type="file"] { height: auto; padding: 10px; }
input::file-selector-button { cursor: pointer; border: 0; background: #e5f5f2; color: #00645a;
  border-radius: 5px; padding: 6px 12px; margin-right: 12px; }
@media (min-width: 801px) {
  th, td { padding: 9px 12px; }
}
</style>
