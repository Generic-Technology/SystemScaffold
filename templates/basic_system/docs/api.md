# 管理后台与业务接口

本机开发由 Vite 将同源 `/api` 代理到 `http://127.0.0.1:8080`。除健康检查和登录外均需要会话。写请求使用 JSON，须携带 `X-Requested-With: XMLHttpRequest`，包括登录和退出。浏览器保存服务端签发的 `app_session` Cookie。不要在前端存储口令或读取会话值。

## 身份与审计

| 请求 | 输入 | 返回的 data |
| --- | --- | --- |
| GET /api/health | 无 | 数据库可用时为 `{"status":"UP"}` |
| POST /api/auth/login | `username`、`password` | 当前用户资料，响应头设置 Cookie |
| GET /api/auth/me | 无 | 当前用户资料和会话到期时间 |
| POST /api/auth/password | `currentPassword`、`newPassword` | `null`，该账号所有会话失效 |
| POST /api/auth/logout | 无 | `null`，当前会话失效 |
| GET /api/audit | 需要 `audit.read` | 在授权范围内最近 200 条审计记录 |

用户资料含 `id`、`principalType`、`username`、`displayName`、`organizationName`、`departmentId`、`departmentName`、`positionName`、`roles`、`permissions`、`selfPermissions` 和 `expiresAt`。`roles` 为角色名称。`permissions` 控制导航和可用功能。`selfPermissions` 表示适用于本人在当前部门新建记录的权限。已有记录以每行返回的权限为准。

## 企业目录

所有 `/api/admin` 路由都需要 `access.manage`。GET `/api/admin/directory` 返回 `organization`、`departments`、`positions`、`users`、`roles`。各对象带 UUID `id`，内置用户和角色有 `builtIn` 标志。目录不返回密码或密码哈希。

| 资源 | 请求 | JSON 字段 |
| --- | --- | --- |
| 企业 | PUT /api/admin/organization | `name` |
| 部门 | POST /api/admin/departments、PUT /api/admin/departments/{id} | `name`、`parentId`，顶层传 `null` |
| 岗位 | POST /api/admin/positions、PUT /api/admin/positions/{id} | `name`、`departmentId` |
| 用户 | POST /api/admin/users、PUT /api/admin/users/{id} | `username`、`displayName`、`departmentId`、`positionId`、`roleIds`、`enabled`、`password` |
| 角色 | POST /api/admin/roles、PUT /api/admin/roles/{id} | `name`、`scope`、`departmentIds`、`permissions` |

写入目录成功返回 200 和 `{"id":"…"}`。更新传入完整配置，用户编辑时可省略密码，传入新的非空密码会撤销全部会话。`enabled` 仅接受布尔值。岗位可为 `null`，角色和指定部门用 UUID 数组。用户名匹配 `[a-z][a-z0-9._-]{0,63}`，创建后不可更名。名称去除两端空白后长度为 1 至 80。参见[权限规则](identity.md)。

## 业务资源

每个 `resources` 模块拥有独立的 `/api/resources/{模块}` 路由。以下路径均相对于该路由。未选模块没有对应的接口。

| 请求 | 模块权限 | 成功结果 |
| --- | --- | --- |
| GET | `read` | 200，按更新时间降序返回当前可见记录。页面在浏览器中筛选和分页 |
| GET /{id} | `read` | 200，指定记录 |
| POST | `create` 和 `read` | 201，新建后的记录 |
| PUT /{id} | `update` 和 `read` | 200，修改后的记录 |
| DELETE /{id} | `delete` 和 `read` | 200，`null` |

请求体是业务字段组成的 JSON 对象，不接受系统列或未知字段。更新只修改提交的字段。显式 `null` 清除可空值。整数采用 32 位有符号数，日期采用 `YYYY-MM-DD`，布尔值使用 JSON 布尔类型，关联传可读目标的 UUID。十进制数最多 14 位整数、2 位小数，建议用十进制字符串提交，响应以字符串保留两位小数。唯一约束冲突或删除被引用记录返回 409。

单行响应包含 `id`、`ownerId`、`departmentId`、`updatedAt`、`editable`、`deletable`、`visibleFields` 和 `values`。敏感字段使用 `{模块}.field.{字段}` 权限。未授权字段和不可读关联从 `values` 及 `visibleFields` 中移除，提交这类字段会被拒绝。

## 示例业务

下列路由仅在选择 `demo-crud` 后提供。

| 请求 | 所需权限 | 成功结果 |
| --- | --- | --- |
| GET /api/demos | `demo.read` | 200，按更新时间降序的可见记录数组 |
| POST /api/demos | `demo.create` | 201，新建记录 |
| GET /api/demos/{id} | `demo.read` | 200，指定记录 |
| PUT /api/demos/{id} | `demo.update` | 200，更新后的记录 |
| DELETE /api/demos/{id} | `demo.delete` | 200，`null` |

新增和编辑接受 `name`、`description`、`cost`、`profit`。名称去除两端空白后长度为 1 至 80。描述最长 500，省略时写入空串。金额为最多 14 位整数和 2 位小数的 JSON 数值，成本不能为负。更新时省略金额保留原值，显式传 `null` 清空。未经授权提交任一金额字段会被拒绝，包括显式清空。

服务端确定 `id`、`ownerId`、`departmentId` 和 UTC 时间 `updatedAt`。每行带 `editable`、`deletable`、`costVisible` 和 `profitVisible`。无权读取的金额返回 `null`。示例页面在浏览器内筛选和分页，适用于小规模演示数据。

## 响应与追踪

每次响应包含 `code`、`message`、`data`、`traceId`。成功时 `code` 为 `OK`，失败时 `data` 为 `null`。无效参数返回 400，缺失或失效会话返回 401，权限不足返回 403。记录不存在或超出可读范围返回 404。登录尝试过多返回 429。数据库不可用时健康检查返回 503。意外异常返回 500。

`X-Request-Id` 接受 1 至 64 位英文字母、数字、点、下划线或连字符。缺失或无效时服务端生成编号，响应头、响应体、请求日志与审计共用该编号。选择 `structured-logging` 时控制台使用 Logstash JSON 格式，未选择时使用普通文本。
