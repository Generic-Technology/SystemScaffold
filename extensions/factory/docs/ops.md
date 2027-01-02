# 经营版的本机发布与恢复演练

在生成工程的根目录使用 `scripts/ops-release.mjs`。脚本只操作本机目录和回环端口，不管理远程主机、系统服务或生产数据库。只运行可信源码、制品及本机生成的可信备份。运行账号应为普通用户。准备 JDK 21、Maven、Node.js、npm、PostgreSQL 服务端和客户端工具，并确保这些命令均在 PATH 内。

## 一次隔离演练

先完成工程构建。如果已有同一次构建的 JAR 和 `frontend/dist`，只需运行最后一行。

```bash
mvn -f backend/pom.xml clean verify
npm --prefix frontend ci
npm --prefix frontend run build
node scripts/ops-release.mjs drill
```

演练忽略现有数据库环境变量和部署目录，创建临时发布目录及随机端口的 PostgreSQL 实例。脚本把同一份构建产物登记为 v1 和 v2，依次启用 v1、启用 v2、切回 v1。每次均启动 JAR 并检查 `/api/health`。首次启动后写入随机测试记录并备份。演练随后在另一临时实例恢复，校验迁移记录和测试记录，退出时清理进程和目录。失败时返回非零状态。

这项演练验证版本切换机制和备份可恢复性。实际跨版本升级前，还要用两份真实构建和隔离的数据副本验证数据库兼容性。

## 本机应用目录与切换

将 `OPS_ROOT` 指向源码外的专用绝对目录。父目录需已存在。运行目录归部署账号所有，组和其他账号不可写。版本编号只使用字母、数字、点、下划线和短横线，以字母或数字开头。不要复用编号。

```bash
export OPS_ROOT="$HOME/factory-local"
node scripts/ops-release.mjs stage release-001
node scripts/ops-release.mjs activate release-001
node scripts/ops-release.mjs verify
```

- `stage` 要求 `backend/sys-server/target` 下恰好一个 Spring Boot JAR。它校验前端入口和引用的构建资源，在 `releases/<编号>` 写入 `server.jar`、`frontend/dist` 及 SHA-256 清单。清单用于发现内容变化，不提供发行者身份认证。
- `activate` 在校验目标版本后原子切换 `current` 链接，上一版本由 `previous` 指向。首次发布没有上一版本。`verify` 复核当前文件清单与摘要。禁止并发切换。
- 根据 [systemd 样例](../deploy/application.service.example) 把工作目录和 JAR 改为实际的绝对路径，分别指向 `$OPS_ROOT/current` 与 `$OPS_ROOT/current/server.jar`。按 [Nginx 样例](../deploy/nginx.conf.example) 将静态根目录指向 `$OPS_ROOT/current/frontend/dist`。配置文件里填写展开后的路径。服务账号需要只读和目录遍历权限。前端和 API 保持同源，代理入口及 TLS 由本机管理员配置。
- 在发布目录之外准备受限的环境文件，参照 [环境样例](../deploy/.env.example)。只连接单独授权的本机库，首次启动时设置管理员密码，初始化完成后移除。首次启动会执行 Flyway 迁移。不要把机密放入前端、发布目录或版本库。

切换文件指针不会重启已运行的 Java 进程。可以在配置好环境变量后，使用单独终端以前台方式启动本机服务。

```bash
java -jar "$OPS_ROOT/current/server.jar"
```

使用 systemd 时由管理员按本机流程重启对应服务。待服务就绪后在另一终端指定实际端口检查健康状态。检查要求 API 返回成功且数据库状态为 UP。另用浏览器访问配置好的同源入口，核对业务页面和登录。

```bash
SERVER_PORT=8080 node scripts/ops-release.mjs health
```

## 备份和独立恢复

在更新前将 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME` 和 `SPRING_DATASOURCE_PASSWORD` 显式注入当前进程环境。脚本不会自动加载文件。备份只接受形如 `jdbc:postgresql://127.0.0.1:55432/factory_dev` 的本机地址，数据库名限字母、数字及下划线。确认所选库及数据范围已获授权。数据库工具与服务端版本需兼容。

```bash
backup_id="$(node scripts/ops-release.mjs backup)" &&
  node scripts/ops-release.mjs restore-test "$backup_id"
```

`backup` 调用 `pg_dump` 生成自定义格式逻辑备份，验证备份目录清单并记录 SHA-256。文件保存在 `$OPS_ROOT/backups/<备份编号>`，备份目录仅所有者可访问。当前脚本按小型本机数据库设计，单条命令超时 120 秒。只使用成功返回的备份编号。

`restore-test` 校验摘要后在独立临时实例执行事务式 `pg_restore`，核对 Flyway 迁移记录。它不接受目标库地址，退出时销毁临时实例。恢复演练不还原原有角色、所有者和授权。正式备份另需涵盖数据库角色、机密、文件和配置，制定保留周期、加密、异地存储和定期抽样复核方案。

## 回滚与数据库兼容性

应用回滚只切换前端文件和 JAR，不撤销迁移或回写数据。旧 JAR 可能拒绝新迁移，旧代码也可能不理解新增字段、权限或状态。先暂停写入，保存当前备份，再在隔离环境核实旧应用可读取升级后的数据库。确认兼容后执行以下命令。

```bash
node scripts/ops-release.mjs rollback
node scripts/ops-release.mjs verify
```

重启相应服务，重新执行健康检查并核对关键订单、权限和操作记录，再恢复流量。若不兼容，维持停写并评估向前修复或另行恢复到独立数据库。先核对备份时间之后的新增业务数据和差异，再决定切换，禁止直接覆盖现库。

## 与其他应用共用 HTTPS 站点

默认部署在站点根目录。在同一主机上使用独立路径时，先确认该前缀未被其他业务占用。在完成独立验收后，以实际入口重新构建前端，例如 `npm --prefix frontend run build -- --base=/factory/`。单独保留该构建，重新运行默认验收会覆盖 dist。

将 `/factory/` 映射到本项目的静态目录，将 `/factory/api/` 反向代理到本机专用端口的 `/api/`。使用 `proxy_cookie_path /api /factory/api;` 限制会话路径，保留 HTTPS 并设置 `APP_COOKIE_SECURE=true`。保持已有站点的根路径与 API 路由不变。只在同一信任边界内共享域名，独立路径不提供浏览器同源隔离。

用新入口检查登录、刷新、退出、导入预览与样例下载，确认浏览器请求均使用项目自己的前缀。生产库首次启动应为空库，演示脚本仅供本地试用。
