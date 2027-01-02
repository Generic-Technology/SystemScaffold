<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElButton, ElDialog, ElMessage } from 'element-plus'
import { localTime } from './api'
import {
  fieldText, parseField, recordTitle, resourceApi, type Field, type References, type Resource, type ResourceRow,
} from './resources'

const props = defineProps<{
  mode: 'create' | 'view' | 'edit' | 'delete'
  resource: Resource
  row?: ResourceRow
  title: string
  fields: Field[]
  references: References
}>()
const emit = defineEmits<{
  saved: [row: ResourceRow]
  removed: [id: string]
  closed: []
}>()
const { title, resource: { id }, mode } = props
const api = resourceApi(id)
const titles = { create: '新增' + title, view: title + '详情', edit: '编辑' + title, delete: '删除' + title }
const visible = ref(true)
const pending = ref(false)
const error = ref('')
const detail = ref<ResourceRow>()
const form = reactive<Record<string, string>>(Object.fromEntries(props.fields.map(field => [field.name, ''])))
const fields = computed(() => mode === 'create' ? props.fields
  : props.fields.filter(field => detail.value?.visibleFields.includes(field.name)))
const ready = computed(() => mode === 'create' || (mode === 'edit' && detail.value?.editable))
// 只提交可见且已修改的字段，避免覆盖其他人的修改或提交未授权的值。
const changed = computed(() => fields.value.filter(field =>
  !detail.value || form[field.name] !== String(detail.value.values[field.name] ?? '')))
const fieldId = (field: Field) => id + '-field-' + field.name

onMounted(async () => {
  if (!props.row || mode === 'delete') return
  try {
    detail.value = await api.get(props.row.id)
    if (mode === 'edit') {
      if (!detail.value.editable || !fields.value.length) throw new Error('当前记录不可编辑，请刷新列表。')
      for (const field of fields.value) form[field.name] = String(detail.value.values[field.name] ?? '')
    }
  } catch (e) {
    error.value = (e as Error).message
  }
})

async function submit() {
  if (pending.value) return
  error.value = ''
  pending.value = true
  try {
    if (mode === 'delete' && props.row) {
      await api.remove(props.row.id)
      emit('removed', props.row.id)
      ElMessage.success('已删除' + title)
    } else if (ready.value && changed.value.length) {
      const input = Object.fromEntries(changed.value.map(field => [field.name, parseField(field, form[field.name])]))
      const saved = detail.value ? await api.update(detail.value.id, input) : await api.create(input)
      emit('saved', saved)
      ElMessage.success(detail.value ? '已保存修改' : '已新增' + title)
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
  <ElDialog v-model="visible" :title="titles[mode]" align-center width="min(560px, 92vw)"
    :close-on-click-modal="false" :show-close="!pending" :close-on-press-escape="!pending"
    @closed="emit('closed')">
    <p v-if="mode === 'delete' && row">
      确定要删除「<strong>{{ recordTitle(fields, row, references) }}</strong>」吗？删除后无法恢复。
    </p>
    <dl v-else-if="mode === 'view' && detail" class="detail" :data-testid="id + '-detail'">
      <template v-for="field in fields" :key="field.name">
        <dt>{{ field.label }}</dt>
        <dd :data-testid="id + '-detail-' + field.name">{{ fieldText(field, detail, references) }}</dd>
      </template>
      <dt>更新时间</dt><dd>{{ localTime(detail.updatedAt) }}</dd>
      <dt>记录 ID</dt><dd>{{ detail.id }}</dd>
    </dl>
    <form v-else-if="ready" :id="id + '-form'" class="form-grid" @submit.prevent="submit">
      <label v-for="field in fields" :key="field.name" :for="fieldId(field)">
        {{ field.label }} <span v-if="field.required" class="required">*</span>
        <span v-if="field.unique" class="optional">唯一</span>
        <select v-if="field.type === 'boolean' || field.type === 'reference'" :id="fieldId(field)"
          v-model="form[field.name]" :data-testid="fieldId(field)" :required="field.required" :disabled="pending">
          <option value="" :disabled="field.required">
            {{ field.references && !references.get(field.references)?.size ? '暂无可选记录' : '请选择' }}
          </option>
          <template v-if="field.type === 'boolean'">
            <option value="true">是</option>
            <option value="false">否</option>
          </template>
          <template v-else-if="field.references">
            <option v-for="[key, label] in references.get(field.references)" :key="key" :value="key">{{ label }}</option>
          </template>
        </select>
        <input v-else-if="field.type === 'date'" :id="fieldId(field)" v-model="form[field.name]"
          :data-testid="fieldId(field)" type="date" min="0001-01-01" max="9999-12-31"
          :required="field.required" :disabled="pending" />
        <input v-else :id="fieldId(field)" v-model="form[field.name]" :data-testid="fieldId(field)"
          :maxlength="field.type === 'string' ? field.length ?? 120 : undefined"
          :inputmode="field.type === 'integer' ? 'numeric' : field.type === 'decimal' ? 'decimal' : 'text'"
          :placeholder="field.type === 'integer' ? '请输入整数' : field.type === 'decimal' ? '最多 2 位小数' : '请输入' + field.label"
          :required="field.required" :disabled="pending" />
      </label>
    </form>
    <p v-else-if="!error" role="status">正在加载详情…</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <template #footer>
      <ElButton :data-testid="id + '-cancel'" :disabled="pending" @click="visible = false">
        {{ mode === 'view' ? '关闭' : '取消' }}
      </ElButton>
      <ElButton v-if="mode === 'delete'" :data-testid="id + '-confirm-delete'" type="danger"
        :loading="pending" @click="submit">确认删除</ElButton>
      <ElButton v-else-if="ready" :data-testid="id + '-submit'" type="primary"
        native-type="submit" :form="id + '-form'" :disabled="!changed.length" :loading="pending">保存</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.form-grid { align-items: end; gap: 16px; }
.form-grid label:only-child { grid-column: 1 / -1; }
.detail { grid-template-columns: fit-content(36%) minmax(0, 1fr); }
</style>
