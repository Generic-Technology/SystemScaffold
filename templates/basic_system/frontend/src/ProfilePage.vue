<script setup lang="ts">
import { ref } from 'vue'
import { ElButton } from 'element-plus'
import { api, checkPassword, localTime, type Session } from './api'

defineProps<{ user: Session }>()
const emit = defineEmits<{ changed: [] }>()
const current = ref('')
const password = ref('')
const confirmation = ref('')
const pending = ref(false)
const error = ref('')

async function changePassword() {
  if (pending.value) return
  error.value = ''
  pending.value = true
  try {
    checkPassword(password.value)
    if (current.value === password.value) throw new Error('新密码需与当前密码不同。')
    if (password.value !== confirmation.value) throw new Error('两次输入的新密码不一致。')
    await api.password(current.value, password.value)
    emit('changed')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <div class="heading"><h1>个人中心</h1></div>
  <div class="split">
    <section class="panel">
      <h2 class="panel-title">账号信息</h2>
      <dl class="detail padded">
        <dt>姓名</dt><dd>{{ user.displayName }}</dd>
        <dt>账号</dt><dd>{{ user.username }}</dd>
        <dt>所属企业</dt><dd>{{ user.organizationName }}</dd>
        <dt>部门</dt><dd>{{ user.departmentName || '未分配' }}</dd>
        <dt>岗位</dt><dd>{{ user.positionName || '未分配' }}</dd>
        <dt>角色</dt><dd>{{ user.roles.join('、') || '未分配' }}</dd>
        <dt>登录有效期至</dt><dd>{{ localTime(user.expiresAt) }}</dd>
      </dl>
    </section>
    <section class="panel">
      <h2 class="panel-title">修改密码</h2>
      <form class="padded stack" @submit.prevent="changePassword">
        <input type="hidden" autocomplete="username" :value="user.username" />
        <label>当前密码
          <input v-model="current" type="password" data-testid="current-password"
            autocomplete="current-password" required :disabled="pending" />
        </label>
        <label>新密码
          <input v-model="password" type="password" data-testid="new-password"
            autocomplete="new-password" placeholder="10 至 72 个 UTF-8 字节" required :disabled="pending" />
        </label>
        <label>确认新密码
          <input v-model="confirmation" type="password" data-testid="confirm-password"
            autocomplete="new-password" required :disabled="pending" />
        </label>
        <p class="muted">修改后，所有设备均需重新登录。</p>
        <p v-if="error" role="alert">{{ error }}</p>
        <div>
          <ElButton type="primary" data-testid="password-submit" :loading="pending" native-type="submit">确认修改</ElButton>
        </div>
      </form>
    </section>
  </div>
</template>
