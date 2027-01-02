<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElButton, ElIcon, ElMessage } from 'element-plus'
import {
  ArrowRight, Close, DocumentChecked, Files, Fold, OfficeBuilding,
  Refresh, SwitchButton, Unlock, User, UserFilled,
} from '@element-plus/icons-vue'
import { api, ApiError, type Session } from './api'
import AuditPage from './AuditPage.vue'
import { modules } from './generated/modules'
import DirectoryPage from './DirectoryPage.vue'
import LoginPage from './LoginPage.vue'
import ProfilePage from './ProfilePage.vue'
import product from './product.json'

const entries = [
  ...modules.map(page => ({
    ...page, icon: Files, permission: page.id + '.read', group: '业务应用' as const,
  })),
  { id: 'organization', title: '组织架构', icon: OfficeBuilding, permission: 'access.manage', group: '系统管理' },
  { id: 'users', title: '用户管理', icon: UserFilled, permission: 'access.manage', group: '系统管理' },
  { id: 'roles', title: '角色权限', icon: Unlock, permission: 'access.manage', group: '系统管理' },
  { id: 'audit', title: '审计记录', icon: DocumentChecked, permission: 'audit.read', group: '系统管理' },
  { id: 'profile', title: '个人中心', icon: User, permission: null, group: '我的账号' },
] as const

const session = ref<Session>()
const checking = ref(true)
const refreshKey = ref(0)
const error = ref('')
const notice = ref('')
const health = ref<'检查中' | '服务正常' | '服务异常'>('检查中')
const pending = ref(false)
const menuOpen = ref(false)
const hash = ref(location.hash.slice(1))
const can = (permission: string) => session.value?.permissions.includes(permission) ?? false
const menu = computed(() => entries.filter(item => !item.permission || can(item.permission)))
const page = computed(() => menu.value.find(item => item.id === hash.value) || menu.value[0])

function navigate() {
  hash.value = location.hash.slice(1)
  menuOpen.value = false
}

function endSession(message: string) {
  session.value = undefined
  menuOpen.value = false
  notice.value = message
  history.replaceState(null, '', location.pathname + location.search)
  navigate()
}

function expired() {
  if (session.value) endSession('登录已失效，请重新登录。')
}

async function checkHealth() {
  health.value = '检查中'
  try {
    health.value = (await api.health()).status === 'UP' ? '服务正常' : '服务异常'
  } catch {
    health.value = '服务异常'
  }
}

function signedIn(user: Session) {
  session.value = user
  notice.value = ''
  checkHealth()
}

async function refresh() {
  if (pending.value) return
  checking.value = !session.value
  pending.value = true
  error.value = ''
  try {
    signedIn(await api.me())
    refreshKey.value++
  } catch (e) {
    if (!(e instanceof ApiError && e.status === 401)) {
      if (session.value) ElMessage.error((e as Error).message)
      else error.value = (e as Error).message
    }
  } finally {
    checking.value = pending.value = false
  }
}

// 拒绝访问时只重新读取授权，不重放用户的写请求。
let lastAccessCheck = 0
function accessDenied() {
  if (!session.value || pending.value || Date.now() - lastAccessCheck < 2000) return
  lastAccessCheck = Date.now()
  ElMessage.warning('无权执行此操作，正在刷新权限。')
  void refresh()
}

async function logout() {
  if (pending.value) return
  pending.value = true
  try {
    await api.logout()
    endSession('已退出登录。')
  } catch (e) {
    if (session.value) ElMessage.error((e as Error).message)
  } finally {
    pending.value = false
  }
}

onMounted(() => {
  window.addEventListener('session-expired', expired)
  window.addEventListener('access-denied', accessDenied)
  window.addEventListener('hashchange', navigate)
  refresh()
})
onUnmounted(() => {
  window.removeEventListener('session-expired', expired)
  window.removeEventListener('access-denied', accessDenied)
  window.removeEventListener('hashchange', navigate)
})
</script>

<template>
  <main v-if="checking" class="empty" role="status">正在检查登录状态…</main>
  <main v-else-if="error" class="empty">
    <h2>暂时无法连接系统</h2>
    <p role="alert">{{ error }}</p>
    <ElButton @click="refresh">重试</ElButton>
  </main>
  <LoginPage v-else-if="!session" :notice="notice" @logged-in="signedIn" />

  <div v-else class="workspace" @keydown.esc="menuOpen = false">
    <header class="topbar">
      <button class="menu-toggle" aria-label="切换导航" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
        <ElIcon><Close v-if="menuOpen" /><Fold v-else /></ElIcon>
      </button>
      <div class="brand">
        <img src="./logo.svg" width="29" height="32" alt="" />
        <strong class="truncate" :title="product.name">{{ product.name }}</strong>
      </div>
      <span class="organization truncate" :title="session.organizationName">{{ session.organizationName }}</span>
      <span class="health" data-testid="health-status" role="status"
        :class="{ ok: health === '服务正常', offline: health === '服务异常' }">{{ health }}</span>
      <ElButton text :icon="Refresh" :loading="pending" aria-label="刷新" title="刷新" @click="refresh" />
      <ElButton text :icon="SwitchButton" :disabled="pending" data-testid="logout"
        aria-label="退出登录" title="退出登录" @click="logout" />
    </header>
    <button v-if="menuOpen" class="scrim" aria-label="收起导航" @click="menuOpen = false"></button>
    <aside :class="{ open: menuOpen }">
      <nav aria-label="系统导航">
        <template v-for="(entry, index) in menu" :key="entry.id">
          <p v-if="entry.group !== menu[index - 1]?.group">{{ entry.group }}</p>
          <a :href="'#' + entry.id" :data-testid="'nav-' + entry.id"
            :aria-current="page.id === entry.id ? 'page' : undefined" @click="menuOpen = false">
            <ElIcon><component :is="entry.icon" /></ElIcon>
            <span class="truncate" :title="entry.title">{{ entry.title }}</span>
          </a>
        </template>
      </nav>
      <a href="#profile" class="account" @click="menuOpen = false">
        <span class="avatar">{{ session.displayName.slice(0, 1) }}</span>
        <span class="truncate">{{ session.displayName }}<small class="truncate">{{ session.username }}</small></span>
        <ElIcon><ArrowRight /></ElIcon>
      </a>
    </aside>
    <main class="content" :key="refreshKey">
      <component v-if="page.group === '业务应用'" :is="page.component" :key="page.id"
        v-bind="page.props" :can="can" :self-permissions="session.selfPermissions" />
      <ProfilePage v-else-if="page.id === 'profile'" :user="session" @changed="endSession('密码已修改，请重新登录。')" />
      <AuditPage v-else-if="page.id === 'audit'" />
      <DirectoryPage v-else :section="page.id" :title="page.title" @renamed="session.organizationName = $event" />
    </main>
  </div>
</template>
