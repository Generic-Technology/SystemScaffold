export interface Session {
  id: string
  username: string
  displayName: string
  departmentId: string
  departmentName: string
  positionName: string | null
  organizationName: string
  roles: string[]
  permissions: string[]
  selfPermissions: string[]
  principalType: string
  expiresAt: string
}

export interface Organization { id: string; name: string }
export interface Department extends Organization { parentId: string | null }
export interface Position extends Organization { departmentId: string }
export interface User {
  id: string
  username: string
  displayName: string
  departmentId: string
  positionId: string | null
  enabled: boolean
  roleIds: string[]
  builtIn: boolean
}

export const scopes = {
  SELF: '仅本人',
  DEPARTMENT: '本部门',
  CUSTOM: '指定部门',
  ALL: '全部数据',
}

export interface Role extends Organization {
  scope: keyof typeof scopes
  departmentIds: string[]
  permissions: string[]
  builtIn: boolean
}

export interface Directory {
  organization: Organization
  departments: Department[]
  positions: Position[]
  users: User[]
  roles: Role[]
}

export interface Audit {
  id: string
  occurredAt: string
  principalId: string | null
  departmentId: string | null
  authorizedBy: string | null
  principalType: string
  username: string
  action: string
  target: string
  status: number
  traceId: string
  detail: string
}

interface ResponseBody<T> {
  code: string
  data: T
  traceId?: string
  message?: string
}

export class ApiError extends Error {
  constructor(message: string, readonly status: number) { super(message) }
}

export async function request<T>(path: string, method = 'GET', data?: object): Promise<T> {
  const signal = AbortSignal.timeout(15000)
  let response: Response
  try {
    response = await fetch(import.meta.env.BASE_URL + 'api' + path, {
      method,
      signal,
      credentials: 'same-origin',
      headers: method === 'GET' ? {} : {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
      },
      body: data ? JSON.stringify(data) : undefined,
    })
  } catch {
    throw new Error(signal.aborted ? '请求超时，请刷新后检查结果。' : '无法连接服务，请检查网络。')
  }

  const body: ResponseBody<T> | null = await response.json().catch(() => null)
  if (!response.ok || body?.code !== 'OK') {
    if (response.status === 401 && path !== '/auth/login') {
      window.dispatchEvent(new Event('session-expired'))
    } else if (response.status === 403 && path !== '/auth/me') {
      window.dispatchEvent(new Event('access-denied'))
    }
    const traceId = body?.traceId || response.headers.get('X-Request-Id')
    const message = body?.message || '服务返回异常（HTTP ' + response.status + '）'
    throw new ApiError(traceId ? message + ' · 请求编号 ' + traceId : message, response.status)
  }
  return body.data
}

function save(collection: string, id: string | undefined, data: object) {
  const path = '/admin/' + collection
  return id ? request<{ id: string }>(path + '/' + encodeURIComponent(id), 'PUT', data)
    : request<{ id: string }>(path, 'POST', data)
}

export const api = {
  health: () => request<{ status: string }>('/health'),
  login: (username: string, password: string) => request<Session>('/auth/login', 'POST', { username, password }),
  me: () => request<Session>('/auth/me'),
  logout: () => request<null>('/auth/logout', 'POST', {}),
  password: (currentPassword: string, newPassword: string) =>
    request<null>('/auth/password', 'POST', { currentPassword, newPassword }),
  directory: () => request<Directory>('/admin/directory'),
  organization: (name: string) => request<{ id: string }>('/admin/organization', 'PUT', { name }),
  department: (id: string | undefined, data: Omit<Department, 'id'>) => save('departments', id, data),
  position: (id: string | undefined, data: Omit<Position, 'id'>) => save('positions', id, data),
  user: (id: string | undefined, data: Omit<User, 'id' | 'builtIn'> & { password?: string }) => save('users', id, data),
  role: (id: string | undefined, data: Omit<Role, 'id' | 'builtIn'>) => save('roles', id, data),
  audit: () => request<Audit[]>('/audit'),
}

const dateTime = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric', month: '2-digit', day: '2-digit',
  hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
})

export function localTime(iso: string) {
  return dateTime.format(new Date(iso))
}

export function checkPassword(value: string) {
  const bytes = new TextEncoder().encode(value).length
  if (bytes < 10 || bytes > 72) throw new Error('密码需为 10 到 72 个 UTF-8 字节。')
}
