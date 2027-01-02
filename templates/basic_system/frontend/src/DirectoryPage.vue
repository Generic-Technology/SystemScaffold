<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElIcon } from 'element-plus'
import { FolderOpened, OfficeBuilding, Plus } from '@element-plus/icons-vue'
import { api, scopes, type Role, type User } from './api'
import { departmentTree, permissions, type Editor } from './directory'
import DirectoryEditor from './DirectoryEditor.vue'
import LoadState from './LoadState.vue'
import TablePanel from './TablePanel.vue'
import { useLoad } from './useLoad'

const props = defineProps<{ section: 'organization' | 'users' | 'roles'; title: string }>()
const emit = defineEmits<{ renamed: [name: string] }>()
const { data, error, reload } = useLoad(api.directory)
const editor = ref<Editor>()
const tree = computed(() => departmentTree(data.value?.departments ?? []))
const departments = computed(() => new Map(tree.value.map(d => [d.id, d.path])))
const position = (id: string | null) => data.value?.positions.find(p => p.id === id)?.name ?? '—'
const roles = (user: User) => data.value?.roles.filter(r => user.roleIds.includes(r.id)).map(r => r.name).join('、')
const grants = (role: Role) => role.permissions.map(p => permissions[p] ?? p).join('、')

watch(() => props.section, () => { editor.value = undefined })
watch(data, value => { if (value) emit('renamed', value.organization.name) })

function saved() {
  editor.value = undefined
  reload()
}
</script>

<template>
  <div class="heading">
    <h1>{{ title }}</h1>
    <ElButton v-if="section === 'users'" type="primary" :icon="Plus" :disabled="!data?.departments.length"
      data-testid="user-create" @click="editor = { kind: 'user' }">新增用户</ElButton>
    <ElButton v-if="section === 'roles'" type="primary" :icon="Plus" :disabled="!data"
      data-testid="role-create" @click="editor = { kind: 'role' }">新增角色</ElButton>
  </div>
  <LoadState v-if="!data" :error="error" @retry="reload" />
  <template v-else-if="section === 'organization'">
    <div class="panel company">
      <ElIcon><OfficeBuilding /></ElIcon>
      <strong>{{ data.organization.name }}</strong>
      <button data-testid="organization-edit" @click="editor = { kind: 'organization', id: data.organization.id }">编辑企业</button>
    </div>
    <div class="split">
      <section class="panel">
        <h2 class="panel-title">
          部门架构
          <ElButton type="primary" :icon="Plus" data-testid="department-create"
            @click="editor = { kind: 'department' }">新增部门</ElButton>
        </h2>
        <p v-if="!tree.length" class="padded muted">请先新增部门，再为部门添加岗位和用户。</p>
        <div v-for="node in tree" :key="node.id" class="tree-row" data-testid="department-row">
          <span :style="{ marginLeft: Math.min(node.depth * 18, 120) + 'px' }">
            <ElIcon><FolderOpened /></ElIcon>{{ node.name }}
          </span>
          <button data-testid="department-edit" @click="editor = { kind: 'department', id: node.id }">编辑</button>
        </div>
      </section>
      <section class="panel">
        <h2 class="panel-title">
          岗位
          <ElButton type="primary" :icon="Plus" data-testid="position-create" :disabled="!tree.length"
            @click="editor = { kind: 'position' }">新增岗位</ElButton>
        </h2>
        <p v-if="!data.positions.length" class="padded muted">暂无岗位</p>
        <div v-for="post in data.positions" :key="post.id" class="tree-row" data-testid="position-row">
          <span>{{ post.name }}<small class="muted">{{ departments.get(post.departmentId) }}</small></span>
          <button data-testid="position-edit" @click="editor = { kind: 'position', id: post.id }">编辑</button>
        </div>
      </section>
    </div>
  </template>

  <template v-else-if="section === 'users'">
    <p v-if="!tree.length" class="muted">请先在组织架构中新增部门。</p>
    <TablePanel :rows="data.users" title="用户" prefix="user" placeholder="搜索姓名、账号、部门或角色"
      :search-text="u => [u.displayName, u.username, departments.get(u.departmentId), roles(u)].join(' ')">
      <template #columns>
        <th>姓名 / 账号</th><th>部门</th><th>岗位</th><th>角色</th><th>状态</th><th class="actions">操作</th>
      </template>
      <template #default="{ row }">
        <td><strong>{{ row.displayName }}</strong><small class="muted">{{ row.username }}</small></td>
        <td data-label="部门">{{ departments.get(row.departmentId) || '—' }}</td>
        <td data-label="岗位">{{ position(row.positionId) }}</td>
        <td data-label="角色">{{ roles(row) || '—' }}</td>
        <td data-label="状态"><span class="badge" :class="{ inactive: !row.enabled }">{{ row.enabled ? '启用' : '停用' }}</span></td>
        <td class="actions">
          <span v-if="row.builtIn" class="muted">系统内置</span>
          <button v-else data-testid="user-edit" @click="editor = { kind: 'user', id: row.id }">编辑</button>
        </td>
      </template>
    </TablePanel>
  </template>

  <TablePanel v-else :rows="data.roles" title="角色" prefix="role" placeholder="搜索角色、权限或数据范围"
    :search-text="r => [r.name, scopes[r.scope], grants(r)].join(' ')">
    <template #columns>
      <th>角色名称</th><th>数据范围</th><th>功能与字段权限</th><th class="actions">操作</th>
    </template>
    <template #default="{ row }">
      <td><strong>{{ row.name }}</strong></td>
      <td data-label="数据范围">
        {{ scopes[row.scope] }}
        <small v-if="row.scope === 'CUSTOM'" class="muted">{{ row.departmentIds.map(id => departments.get(id)).join('、') }}</small>
      </td>
      <td data-label="权限">{{ grants(row) || '暂无权限' }}</td>
      <td class="actions">
        <span v-if="row.builtIn" class="muted">系统内置</span>
        <button v-else data-testid="role-edit" @click="editor = { kind: 'role', id: row.id }">编辑</button>
      </td>
    </template>
  </TablePanel>
  <DirectoryEditor v-if="editor && data" v-bind="editor" :directory="data"
    @closed="editor = undefined" @saved="saved" />
</template>

<style scoped>
.company, .tree-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 22px;
  overflow-wrap: anywhere;
}
.company { margin-bottom: 20px; padding-block: 18px; }
.company > .el-icon { font-size: 22px; }
.company strong { font-size: 16px; }
.tree-row + .tree-row { border-top: 1px solid var(--line); }
.tree-row .el-icon { font-size: 17px; vertical-align: -3px; margin-right: 8px; }
.company > button, .tree-row > button { flex: none; margin-left: auto; }
.company > button, .tree-row > button, .el-icon { color: var(--el-color-primary); }
</style>
