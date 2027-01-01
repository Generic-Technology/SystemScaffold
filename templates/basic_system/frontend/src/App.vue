<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { ArrowLeft, ArrowRight, Back, Document, Plus, Refresh, Search, Warning } from '@element-plus/icons-vue'
import { api, localTime, type Demo } from './api'
import DemoDialog from './DemoDialog.vue'
import product from './product.json'

const rows = ref<Demo[]>([])
const query = ref('')
const page = ref(1)
const pageSize = 10
const dialog = ref<{ mode: 'create' | 'view' | 'edit' | 'delete'; row?: Demo }>()
const health = ref<'检查中' | '服务正常' | '服务异常'>('检查中')
const loading = ref(false)
const error = ref('')

const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  if (!term) return rows.value
  return rows.value.filter(row =>
    row.name.toLowerCase().includes(term) || row.description?.toLowerCase().includes(term))
})
const pages = computed(() => Math.max(1, Math.ceil(results.value.length / pageSize)))
const displayed = computed(() => results.value.slice((page.value - 1) * pageSize, page.value * pageSize))
watch(query, () => { page.value = 1 })
watch(pages, total => { page.value = Math.min(page.value, total) })

async function refresh() {
  if (loading.value) return
  loading.value = true
  health.value = '检查中'
  error.value = ''
  const [status, list] = await Promise.allSettled([api.health(), api.list()])
  health.value = status.status === 'fulfilled' && status.value?.status === 'UP' ? '服务正常' : '服务异常'
  if (list.status === 'fulfilled') {
    rows.value = list.value
  } else {
    error.value = list.reason.message
  }
  loading.value = false
}

function saved(row: Demo) {
  rows.value = [row, ...rows.value.filter(item => item.id !== row.id)]
  if (!results.value.some(item => item.id === row.id)) query.value = ''
  page.value = 1
}

onMounted(refresh)
</script>

<template>
  <header class="topbar">
    <div class="frame">
      <img src="./logo.svg" width="32" height="36" alt="" />
      <strong :title="product.name">{{ product.name }}</strong>
      <span class="health" data-testid="health-status" role="status"
        :class="{ ok: health === '服务正常', offline: health === '服务异常' }">{{ health }}</span>
      <ElButton text :icon="Refresh" :loading="loading" aria-label="刷新" title="刷新" @click="refresh" />
    </div>
  </header>

  <main class="frame">
    <div class="heading">
      <h1>示例管理</h1>
      <ElButton type="primary" data-testid="demo-create" :icon="Plus" :disabled="loading || !!error"
        @click="dialog = { mode: 'create' }">新增示例</ElButton>
    </div>
    <section class="panel" aria-label="示例列表" :aria-busy="loading">
      <div class="toolbar">
        <label class="search">
          <ElIcon><Search /></ElIcon>
          <input v-model="query" type="search" data-testid="demo-search" placeholder="搜索名称或描述"
            aria-label="搜索名称或描述" :disabled="!!error" />
        </label>
        <span v-if="!loading && !error" role="status" class="count">
          {{ query.trim() ? '匹配' : '共' }} {{ results.length }} 条
        </span>
      </div>

      <div v-if="error" class="empty">
        <ElIcon color="var(--el-color-danger)"><Warning /></ElIcon>
        <h2>无法加载示例</h2>
        <p role="alert">{{ error }}</p>
        <ElButton @click="refresh">重新加载</ElButton>
      </div>
      <div v-else-if="loading" class="empty" role="status">正在加载示例…</div>
      <div v-else-if="!results.length && query.trim()" class="empty">
        <ElIcon><Search /></ElIcon>
        <h2>没有匹配的示例</h2>
        <ElButton :icon="Back" text type="primary" @click="query = ''">显示全部</ElButton>
      </div>
      <div v-else-if="!results.length" class="empty">
        <img src="./empty.svg" alt="" width="144" height="112" />
        <h2>暂无示例</h2>
        <p>点击「新增示例」创建第一条记录。</p>
      </div>

      <table v-else>
        <thead>
          <tr><th>名称</th><th>描述</th><th>更新时间</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="row in displayed" :key="row.id" data-testid="demo-row">
            <td>
              <button class="name" data-testid="demo-view" :title="row.name" @click="dialog = { mode: 'view', row }">
                <ElIcon><Document /></ElIcon><span>{{ row.name }}</span>
              </button>
            </td>
            <td class="description" :title="row.description">{{ row.description || '—' }}</td>
            <td><time :datetime="row.updatedAt">{{ localTime(row.updatedAt) }}</time></td>
            <td class="actions">
              <button data-testid="demo-edit" @click="dialog = { mode: 'edit', row }">编辑</button>
              <button data-testid="demo-delete" @click="dialog = { mode: 'delete', row }">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
      <nav v-if="pages > 1 && !loading && !error" aria-label="翻页">
        <ElButton aria-label="上一页" :icon="ArrowLeft" :disabled="page <= 1" @click="page--" />
        {{ page }} / {{ pages }}
        <ElButton aria-label="下一页" :icon="ArrowRight" :disabled="page >= pages" @click="page++" />
      </nav>
    </section>
  </main>

  <DemoDialog v-if="dialog" v-bind="dialog" @closed="dialog = undefined"
    @saved="saved" @removed="id => rows = rows.filter(item => item.id !== id)" />
</template>
