<script setup lang="ts">
import { ref } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { Hide, Lock, User, View } from '@element-plus/icons-vue'
import { api, type Session } from './api'
import product from './product.json'

defineProps<{ notice: string }>()
const emit = defineEmits<{ loggedIn: [user: Session] }>()
const username = ref('')
const password = ref('')
const show = ref(false)
const pending = ref(false)
const error = ref('')

async function login() {
  if (pending.value) return
  error.value = ''
  pending.value = true
  try {
    emit('loggedIn', await api.login(username.value.trim(), password.value))
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <main class="login">
    <form class="login-card panel" @submit.prevent="login">
      <img src="./logo.svg" width="42" height="48" alt="" />
      <h1>{{ product.name }}</h1>
      <p v-if="notice && !error" role="status">{{ notice }}</p>
      <label for="username">账号</label>
      <div class="with-icon">
        <ElIcon><User /></ElIcon>
        <input id="username" v-model="username" data-testid="login-username" autocomplete="username"
          autofocus autocapitalize="none" placeholder="请输入账号" required :disabled="pending" />
      </div>
      <label for="password">密码</label>
      <div class="with-icon">
        <ElIcon><Lock /></ElIcon>
        <input id="password" v-model="password" :type="show ? 'text' : 'password'" data-testid="login-password"
          autocomplete="current-password" placeholder="请输入密码" required :disabled="pending" />
        <button class="toggle" type="button" :aria-label="show ? '隐藏密码' : '显示密码'" @click="show = !show">
          <ElIcon><Hide v-if="show" /><View v-else /></ElIcon>
        </button>
      </div>
      <p v-if="error" role="alert">{{ error }}</p>
      <ElButton type="primary" native-type="submit" data-testid="login-submit" :loading="pending">登录</ElButton>
    </form>
  </main>
</template>

<style scoped>
.login {
  display: grid;
  place-items: center;
  min-height: 100dvh;
  padding: 24px;
  background:
    radial-gradient(ellipse at 18% 12%, #dbf4ee 0%, transparent 46%),
    radial-gradient(ellipse at 92% 108%, #cfede9 0%, transparent 48%),
    radial-gradient(#c4dcd86e 1px, transparent 1px) center / 20px 20px, #f4f9f8;
}
.login-card {
  width: min(100%, 420px);
  padding: clamp(24px, 6vw, 42px);
  box-shadow: 0 24px 64px -16px #073c381a;
  border-radius: 18px;
  min-width: 0;
}
img { display: block; margin-inline: auto; }
h1 { margin: 14px 0 32px; text-align: center; overflow-wrap: anywhere; }
label { font-weight: 550; }
.with-icon + label { margin-top: 20px; }
input { height: 44px; }
#password { padding-right: 44px; }
.toggle {
  position: absolute;
  right: 0;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  color: var(--muted);
  font-size: 18px;
}
.el-button { width: 100%; height: 44px; margin-top: 28px; font-size: 16px; }
[role="status"] { color: var(--el-color-primary); margin-bottom: 20px; }
</style>
