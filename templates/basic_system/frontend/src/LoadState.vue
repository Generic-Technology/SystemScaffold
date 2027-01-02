<script setup lang="ts">
import { ElButton, ElIcon } from 'element-plus'
import { Warning } from '@element-plus/icons-vue'

defineProps<{ error: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <section v-if="error" class="empty panel">
    <ElIcon color="var(--el-color-danger)"><Warning /></ElIcon>
    <h2>加载失败</h2>
    <p role="alert">{{ error }}</p>
    <ElButton @click="$emit('retry')">重新加载</ElButton>
  </section>
  <section v-else class="empty panel" role="status">正在加载…</section>
</template>
