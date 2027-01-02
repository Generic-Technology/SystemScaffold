# 管理后台前端

使用 Vue 3、TypeScript、Vite 和 Element Plus。生成系统时，应用名称写入 `src/product.json`，显示在登录页、页眉和浏览器标签中。

## 本地运行

按[系统说明](../README.md)启动后端。使用 Node.js 22.12+ 和 npm，在本目录安装依赖并启动开发服务器。

```bash
npm ci --include=dev
npm run dev
```

访问终端打印的前端地址，使用后端初始化的账号登录。开发和预览服务器都将同源 `/api` 代理到 `http://127.0.0.1:8080`。后端使用其他地址时，在启动命令前设置 `API_PROXY_TARGET`。

```bash
API_PROXY_TARGET=http://127.0.0.1:8090 npm run dev
```

## 首次配置

1. 在「组织架构」中编辑企业名称，按层级创建部门，在部门下设置岗位。
2. 到「角色权限」中为岗位需要的业务操作选择权限和数据范围。「指定部门」需逐个选择部门。「查看审计记录」可读取该权限范围内最近 200 条记录。部门归属以操作发生时为准。
3. 在「用户管理」创建账号，选择所属部门、岗位和角色。岗位须属于所选部门。内置管理员和内置角色只读。
4. 用普通账号登录，验证示例列表、操作按钮和金额字段符合预期。没有示例权限时，默认打开首个可用页面。
5. 在「个人中心」查看账号信息或修改密码。修改密码后，所有设备均需重新登录。

桌面端左侧显示导航，窄屏点击左上角菜单展开。右上角刷新按钮重新读取身份、健康状态和当前页面。表格在已加载的记录中搜索，每页显示 10 条。

## 构建与预览

```bash
npm run build
npm run preview
```

构建先运行 `vue-tsc --noEmit`，再将静态资源写入 `dist/`。正式部署时由 Web 服务器托管该目录，并将同源 `/api/` 请求转发至后端。`API_PROXY_TARGET` 仅在开发和预览服务器启动时生效。

## 扩展业务模块

- 在 [App.vue](src/App.vue) 的 `entries` 中登记页面、导航分组和所需权限，并在主内容区挂载对应页面。导航使用 URL 片段，手工输入无权访问的地址也只会进入已授权页面。
- [api.ts](src/api.ts) 封装请求、超时、会话过期通知和错误编号。登录依赖同源 HttpOnly Cookie，写请求统一附加 `X-Requested-With: XMLHttpRequest`。收到会话过期的 401 后返回登录页。
- [DemoPage.vue](src/DemoPage.vue) 和 [DemoDialog.vue](src/DemoDialog.vue) 演示如何结合用户权限、本人的数据范围和单条记录授权控制操作。未授权字段与未修改的金额均不提交。后端独立执行权限检查。
- [TablePanel.vue](src/TablePanel.vue) 提供搜索、分页和空列表视图。移动端表格通过单元格的 `data-label` 展示字段名。
- 替换示例时，同步更新角色权限选项、[审计操作名称](src/AuditPage.vue)和[自动化验收脚本](../scripts/acceptance.mjs)。
