# 示例管理前端

本工程使用 Vue 3、TypeScript、Vite 和 Element Plus。生成系统时，应用名称写入 `src/product.json`，显示在页眉和浏览器标签中。

## 本地运行

使用 Node.js 20.19+ 或 22.12+ 和 npm。在本目录安装依赖并启动开发服务器。

```bash
npm ci --include=dev
npm run dev
```

启动后端服务后，访问终端打印的前端地址。开发和预览服务器都将 `/api` 代理到 `http://127.0.0.1:8080`。后端使用其他地址时，在启动命令前设置 `API_PROXY_TARGET`。

```bash
API_PROXY_TARGET=http://127.0.0.1:8090 npm run dev
```

右上角显示最近一次健康检查结果。点击刷新按钮重新检查并读取列表。搜索按名称或描述在已加载的记录中实时匹配，每页展示 10 条。点击名称可查询详情。新增和编辑时，名称必填且至多 80 个字符，描述至多 500 个字符。删除前需要二次确认。

## 构建与预览

```bash
npm run build
npm run preview
```

构建先运行 `vue-tsc --noEmit`，再将静态资源写入 `dist/`。正式部署时由 Web 服务器托管该目录，并将同源 `/api/` 请求转发至后端。`API_PROXY_TARGET` 仅在开发和预览服务器启动时生效。

## 替换示例

`src/api.ts` 封装 HTTP 请求、超时和服务错误。页面使用 `GET /api/health` 检查服务、`GET /api/demos` 查询列表、`POST /api/demos` 新增记录，使用 `GET`、`PUT` 和 `DELETE /api/demos/{id}` 查看、更新和删除单条记录。发生错误时，界面显示后端提供的请求编号，便于对照日志排查。

接入业务模块时，替换 `src/App.vue` 中的示例列表、`src/DemoDialog.vue` 中的表单和对应的 API 调用，同时更新自动化验收脚本中的示例操作。
