<script setup lang="ts" generic="T extends { id: string }">
import { computed, ref, watch } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { ArrowLeft, ArrowRight, Back, Search } from '@element-plus/icons-vue'

const props = defineProps<{
  rows: T[]
  title: string
  prefix: string
  placeholder: string
  searchText: (item: T) => string
}>()

const query = ref('')
const page = ref(1)
const pageSize = 10
const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  return !term ? props.rows : props.rows.filter(item => props.searchText(item).toLowerCase().includes(term))
})
const pages = computed(() => Math.max(1, Math.ceil(results.value.length / pageSize)))
const displayed = computed(() => results.value.slice((page.value - 1) * pageSize, page.value * pageSize))
watch(query, () => { page.value = 1 })
watch(pages, total => { page.value = Math.min(page.value, total) })

function show(item: T) {
  if (!results.value.some(row => row.id === item.id)) query.value = ''
  page.value = 1
}
defineExpose({ show })
</script>

<template>
  <section class="panel" :aria-label="title + '列表'">
    <div class="toolbar">
      <label class="with-icon search">
        <ElIcon><Search /></ElIcon>
        <input v-model="query" type="search" :data-testid="prefix + '-search'" :placeholder="placeholder"
          :aria-label="placeholder" />
      </label>
      <span role="status" class="muted">
        {{ query.trim() ? '匹配' : '共' }} {{ results.length }} 条
      </span>
    </div>

    <div v-if="!results.length && query.trim()" class="empty">
      <ElIcon><Search /></ElIcon>
      <h2>没有匹配的{{ title }}</h2>
      <ElButton :icon="Back" text type="primary" @click="query = ''">显示全部</ElButton>
    </div>
    <div v-else-if="!results.length" class="empty">
      <img src="./empty.svg" alt="" width="144" height="112" />
      <h2>暂无{{ title }}</h2>
      <slot name="empty" />
    </div>
    <div v-else class="scroll">
      <table>
        <thead><tr><slot name="columns" /></tr></thead>
        <tbody>
          <tr v-for="row in displayed" :key="row.id" :data-testid="prefix + '-row'">
            <slot :row="row" />
          </tr>
        </tbody>
      </table>
    </div>
    <nav v-if="pages > 1" class="pagination" aria-label="翻页">
      <ElButton aria-label="上一页" :icon="ArrowLeft" :disabled="page <= 1" @click="page--" />
      {{ page }} / {{ pages }}
      <ElButton aria-label="下一页" :icon="ArrowRight" :disabled="page >= pages" @click="page++" />
    </nav>
  </section>
</template>
