# Demo 接口

开发时从页面所在域名访问 `/api`，Vite 代理到后端。默认服务监听 `127.0.0.1:8080`。接口没有身份认证，仅用于本机开发和验收。

| 请求 | 成功响应 | data |
| --- | --- | --- |
| GET /api/health | 200 | 数据库可用时返回 `{"status":"UP"}` |
| GET /api/demos | 200 | 记录数组，按更新时间降序排列 |
| POST /api/demos | 201 | 创建后的记录 |
| GET /api/demos/{id} | 200 | 指定记录 |
| PUT /api/demos/{id} | 200 | 完整替换名称、描述后的记录 |
| DELETE /api/demos/{id} | 200 | `null` |

每条记录包含服务端分配的 UUID `id`、`name`、`description` 和 UTC 时间 `updatedAt`。新增和更新使用 JSON 请求体，名称去除两端空白后须为 1 至 80 个字符，描述可省略，最长 500 个字符。省略描述时写入空串。示例页面在浏览器内筛选和分页，适用于小规模演示数据。

```bash
curl -i -H 'Content-Type: application/json' -H 'X-Request-Id: sample-1' \
  -d '{"name":"样品入库","description":"核对款号与数量"}' \
  http://127.0.0.1:8080/api/demos
```

每次响应包含 `code`、`message`、`data`、`traceId`。成功时 `code` 为 `OK`，失败时 `data` 为 `null`。无效参数返回 400，记录不存在返回 404，无法连接数据库的健康检查返回 503。意外异常返回 500，响应不包含 Java 堆栈。

`X-Request-Id` 接受 1 至 64 位英文字母、数字、点、下划线或连字符。缺失或无效时由服务端生成编号，响应头、响应体与请求日志共用该编号。选择 `structured-logging` 时控制台使用 Logstash JSON 格式，未选择时使用普通文本。
