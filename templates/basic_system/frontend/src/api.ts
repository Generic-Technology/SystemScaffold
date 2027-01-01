export interface Demo {
  id: string
  name: string
  description: string
  updatedAt: string
}

type DemoInput = Pick<Demo, 'name' | 'description'>

interface ResponseBody<T> {
  code: string
  data: T
  traceId?: string
  message?: string
}

async function request<T>(path: string, method = 'GET', data?: DemoInput): Promise<T> {
  const signal = AbortSignal.timeout(15000)
  let response: Response
  try {
    response = await fetch('/api' + path, {
      method,
      signal,
      headers: data ? { 'Content-Type': 'application/json' } : {},
      body: data ? JSON.stringify(data) : undefined,
    })
  } catch {
    throw new Error(signal.aborted ? '请求超时，请刷新后检查结果。' : '无法连接服务，请检查网络。')
  }

  const body: ResponseBody<T> | null = await response.json().catch(() => null)
  if (!response.ok || body?.code !== 'OK') {
    const traceId = body?.traceId || response.headers.get('X-Request-Id')
    const message = body?.message || '服务返回异常（HTTP ' + response.status + '）'
    throw new Error(traceId ? message + ' · 请求编号 ' + traceId : message)
  }
  return body.data
}

const itemPath = (id: string) => '/demos/' + encodeURIComponent(id)

export const api = {
  health: () => request<{ status: string }>('/health'),
  list: () => request<Demo[]>('/demos'),
  get: (id: string) => request<Demo>(itemPath(id)),
  create: (data: DemoInput) => request<Demo>('/demos', 'POST', data),
  update: (id: string, data: DemoInput) => request<Demo>(itemPath(id), 'PUT', data),
  remove: (id: string) => request<null>(itemPath(id), 'DELETE'),
}

const dateTime = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric', month: '2-digit', day: '2-digit',
  hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
})

export function localTime(iso: string) {
  return dateTime.format(new Date(iso))
}
