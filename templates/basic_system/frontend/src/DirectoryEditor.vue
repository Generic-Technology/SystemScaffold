<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElButton, ElDialog, ElMessage } from 'element-plus'
import { api, checkPassword, scopes, type Directory, type Role } from './api'
import { departmentTree, entityLabels, grantGroups, type Editor } from './directory'

const props = defineProps<Editor & { directory: Directory }>()
const emit = defineEmits<{ saved: []; closed: [] }>()
const { kind, id, directory } = props
const visible = ref(true)
const pending = ref(false)
const error = ref('')
const title = (id ? '编辑' : '新增') + entityLabels[kind]
const user = directory.users.find(u => u.id === id)
const role = directory.roles.find(r => r.id === id)
const department = directory.departments.find(d => d.id === id)
const position = directory.positions.find(p => p.id === id)
const used = position && directory.users.some(u => u.positionId === id)
const departments = departmentTree(directory.departments, department?.id)
const assignable = directory.roles.filter(r => !r.builtIn)
const form = reactive({
  name: kind === 'organization' ? directory.organization.name
    : user?.displayName ?? role?.name ?? department?.name ?? position?.name ?? '',
  parentId: department?.parentId ?? null,
  departmentId: position?.departmentId ?? user?.departmentId ?? '',
  positionId: user?.positionId ?? null,
  username: user?.username ?? '',
  password: '',
  enabled: user?.enabled ?? true,
  roleIds: user?.roleIds.slice() ?? [],
  scope: role?.scope ?? ('SELF' as Role['scope']),
  departmentIds: role?.departmentIds.slice() ?? [],
  permissions: role?.permissions.slice() ?? [],
})
const positions = computed(() => directory.positions.filter(p => p.departmentId === form.departmentId))
watch(() => form.departmentId, () => { form.positionId = null })

function toggleGrant(permission: string) {
  const prefix = permission.split('.')[0] + '.'
  const readPermission = prefix + 'read'
  const selected = new Set(form.permissions)
  if (selected.has(permission)) {
    selected.delete(permission)
    if (permission === readPermission) {
      for (const key of selected) if (key.startsWith(prefix)) selected.delete(key)
    }
  } else {
    selected.add(permission)
    selected.add(readPermission)
  }
  form.permissions = [...selected]
}

async function submit() {
  if (pending.value) return
  pending.value = true
  error.value = ''
  try {
    const name = form.name.trim()
    if (!name) throw new Error('请填写' + (kind === 'user' ? '姓名' : entityLabels[kind] + '名称') + '。')
    switch (kind) {
      case 'organization':
        await api.organization(name)
        break
      case 'department':
        await api.department(id, { name, parentId: form.parentId })
        break
      case 'position':
        await api.position(id, { name, departmentId: form.departmentId })
        break
      case 'user':
        if (!id || form.password) checkPassword(form.password)
        await api.user(id, {
          username: form.username.trim(),
          displayName: name,
          password: form.password || undefined,
          departmentId: form.departmentId,
          positionId: form.positionId,
          roleIds: form.roleIds,
          enabled: form.enabled,
        })
        break
      case 'role':
        if (form.scope === 'CUSTOM' && !form.departmentIds.length) throw new Error('请至少选择一个部门。')
        await api.role(id, {
          name, scope: form.scope, permissions: form.permissions,
          departmentIds: form.scope === 'CUSTOM' ? form.departmentIds : [],
        })
        break
    }
    ElMessage.success('已保存' + entityLabels[kind])
    emit('saved')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" :title="title" width="min(510px, 94vw)" align-center
    :close-on-click-modal="false" :show-close="!pending" :close-on-press-escape="!pending"
    @closed="emit('closed')">
    <form id="directory-form" @submit.prevent="submit">
      <fieldset :disabled="pending" class="stack">
        <label>{{ kind === 'user' ? '姓名' : entityLabels[kind] + '名称' }}
          <input v-model="form.name" :data-testid="kind + '-name'" maxlength="80" required />
        </label>
        <label v-if="kind === 'department'">上级部门
          <select v-model="form.parentId" data-testid="department-parent">
            <option :value="null">无上级部门</option>
            <option v-for="d in departments" :key="d.id" :value="d.id">{{ d.path }}</option>
          </select>
        </label>
        <div v-if="kind === 'user'" class="form-grid">
          <label>账号
            <input v-model="form.username" :disabled="!!id" data-testid="user-username" autocomplete="off"
              maxlength="64" required placeholder="小写字母开头" pattern="[a-z][a-z0-9._\-]{0,63}"
              title="以小写字母开头，允许小写字母、数字、点、下划线和短横线" />
          </label>
          <label>{{ id ? '重置密码' : '初始密码' }}
            <input v-model="form.password" data-testid="user-password" autocomplete="new-password" type="password"
              :placeholder="id ? '留空则保持原密码' : '10 至 72 个 UTF-8 字节'" :required="!id" />
          </label>
        </div>
        <div v-if="kind === 'position' || kind === 'user'" class="form-grid">
          <label>所属部门
            <select v-model="form.departmentId" :data-testid="kind + '-department'" :disabled="used" required>
              <option disabled value="">请选择部门</option>
              <option v-for="d in departments" :key="d.id" :value="d.id">{{ d.path }}</option>
            </select>
            <small v-if="used" class="muted">岗位已分配，暂不能修改部门。</small>
          </label>
          <label v-if="kind === 'user'">岗位
            <select v-model="form.positionId" data-testid="user-position" :disabled="!form.departmentId">
              <option :value="null">未分配</option>
              <option v-for="p in positions" :key="p.id" :value="p.id">{{ p.name }}</option>
            </select>
          </label>
        </div>

        <template v-if="kind === 'user'">
          <fieldset>
            <legend>角色</legend>
            <div v-if="assignable.length" class="checks">
              <label v-for="r in assignable" :key="r.id">
                <input v-model="form.roleIds" type="checkbox" :value="r.id" data-testid="user-role" />
                {{ r.name }}
              </label>
            </div>
            <p v-else class="muted">暂无可分配的角色，可在「角色权限」中新增。</p>
          </fieldset>
          <label class="check">
            <input v-model="form.enabled" type="checkbox" data-testid="user-enabled" />启用账号
          </label>
        </template>

        <template v-if="kind === 'role'">
          <label>数据范围
            <select v-model="form.scope" data-testid="role-scope">
              <option v-for="(text, value) in scopes" :key="value" :value="value">{{ text }}</option>
            </select>
          </label>
          <fieldset v-if="form.scope === 'CUSTOM'">
            <legend>指定部门</legend>
            <div v-if="departments.length" class="checks">
              <label v-for="d in departments" :key="d.id">
                <input v-model="form.departmentIds" type="checkbox" :value="d.id" data-testid="role-department" />
                {{ d.path }}
              </label>
            </div>
            <p v-else class="muted">请先在组织架构中新增部门。</p>
          </fieldset>
          <fieldset>
            <legend>功能与字段权限</legend>
            <div class="grants">
              <fieldset v-for="group in grantGroups" :key="group.id" class="checks">
                <legend>{{ group.title }}</legend>
                <label v-for="(label, permission) in group.permissions" :key="permission">
                  <input type="checkbox" :data-testid="'role-' + permission" :checked="form.permissions.includes(permission)"
                    @change="toggleGrant(permission)" />
                  {{ label }}
                </label>
              </fieldset>
            </div>
            <small class="muted">选择操作或字段时自动授予该模块的查看权限。修改字段还需新增或编辑权限。</small>
          </fieldset>
        </template>
      </fieldset>
      <p v-if="error" role="alert">{{ error }}</p>
    </form>
    <template #footer>
      <ElButton :disabled="pending" @click="visible = false">取消</ElButton>
      <ElButton :data-testid="kind + '-submit'" type="primary" native-type="submit"
        form="directory-form" :loading="pending">保存</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.grants { max-height: 34vh; overflow-y: auto; margin-top: 6px; }
.grants .checks { max-height: none; padding-top: 8px; overflow: visible; }
.grants legend { color: var(--muted); font-size: 13px; font-weight: 600; }
</style>
