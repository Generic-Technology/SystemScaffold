<script setup lang="ts">
import { ref } from 'vue'
import { ElDialog } from 'element-plus'
import { api, localTime, type Audit } from './api'
import LoadState from './LoadState.vue'
import TablePanel from './TablePanel.vue'
import { useLoad } from './useLoad'

const { data, error, reload } = useLoad(api.audit)
const entry = ref<Audit>()
const visible = ref(false)

const actions: Record<string, string> = {
  BOOTSTRAP: '系统初始化',
  'POST /api/auth/login': '登录',
  'POST /api/auth/logout': '退出登录',
  'POST /api/auth/password': '修改密码',
  'GET /api/auth/me': '查询个人信息',
  'GET /api/audit': '查看审计记录',
  'GET /api/demos': '查询示例列表',
  'GET /api/demos/{id}': '查看示例详情',
  'POST /api/demos': '新增示例',
  'PUT /api/demos/{id}': '编辑示例',
  'DELETE /api/demos/{id}': '删除示例',
  'GET /api/admin/directory': '查看组织目录',
  'PUT /api/admin/organization': '编辑企业',
  'POST /api/admin/departments': '新增部门',
  'PUT /api/admin/departments/{id}': '编辑部门',
  'POST /api/admin/positions': '新增岗位',
  'PUT /api/admin/positions/{id}': '编辑岗位',
  'POST /api/admin/users': '新增用户',
  'PUT /api/admin/users/{id}': '编辑用户',
  'POST /api/admin/roles': '新增角色',
  'PUT /api/admin/roles/{id}': '编辑角色',
}

function show(row: Audit) {
  entry.value = row
  visible.value = true
}
</script>

<template>
  <div class="heading">
    <h1>审计记录</h1>
    <span class="muted">授权范围内最近 200 条</span>
  </div>
  <LoadState v-if="!data" :error="error" @retry="reload" />
  <TablePanel v-else :rows="data" title="审计记录" prefix="audit" placeholder="搜索账号、操作、对象或请求编号"
    :search-text="row => [row.username, row.action, actions[row.action], row.target, row.traceId, row.status].join(' ')">
    <template #columns>
      <th>操作时间</th><th>操作人</th><th>操作</th><th>对象</th><th>状态码</th><th class="actions">详情</th>
    </template>
    <template #default="{ row }">
      <td><time :datetime="row.occurredAt">{{ localTime(row.occurredAt) }}</time></td>
      <td data-label="操作人">{{ row.username || '匿名' }}</td>
      <td data-label="操作" :title="row.action">{{ actions[row.action] || row.action }}</td>
      <td data-label="对象">{{ row.target || '—' }}</td>
      <td data-label="状态码"><span class="badge" :class="{ failed: row.status >= 400 }">{{ row.status }}</span></td>
      <td class="actions"><button data-testid="audit-view" @click="show(row)">查看</button></td>
    </template>
  </TablePanel>
  <ElDialog v-model="visible" title="审计详情" align-center width="min(520px, 92vw)">
    <dl v-if="entry" class="detail" data-testid="audit-detail">
      <dt>操作时间</dt><dd>{{ localTime(entry.occurredAt) }}</dd>
      <dt>操作人</dt><dd>{{ entry.username || '匿名' }}</dd>
      <dt>身份类型</dt><dd>{{ entry.principalType }}</dd>
      <template v-if="entry.principalId"><dt>身份 ID</dt><dd>{{ entry.principalId }}</dd></template>
      <template v-if="entry.departmentId"><dt>当时部门 ID</dt><dd>{{ entry.departmentId }}</dd></template>
      <template v-if="entry.authorizedBy"><dt>授权人 ID</dt><dd>{{ entry.authorizedBy }}</dd></template>
      <dt>操作</dt><dd>{{ actions[entry.action] || entry.action }}</dd>
      <dt v-if="actions[entry.action]">请求</dt><dd v-if="actions[entry.action]">{{ entry.action }}</dd>
      <dt>对象</dt><dd>{{ entry.target || '—' }}</dd>
      <dt>状态码</dt><dd>{{ entry.status }}</dd>
      <dt>请求编号</dt><dd>{{ entry.traceId }}</dd>
      <dt>详情</dt><dd>{{ entry.detail || '—' }}</dd>
    </dl>
  </ElDialog>
</template>
