# basic_system

模板与脚手架版本均为 `0.3.0`。Java 21 六模块后端与 Vue 3 管理后台支持单企业独立部署。管理员可维护组织、部门、岗位、账号和角色，按操作和数据范围分配权限，查询审计记录。示例管理展示成本与利润的独立授权。详见[身份与权限模型](docs/identity.md)。

## 构建与独立验收

在当前工程根目录使用 JDK 21、Maven 3.9.1+、Node.js 22.12+ 和 npm。Maven 测试使用内存替身，验收脚本另行初始化临时 PostgreSQL 集群。

```bash
mvn -B -itr -f backend/pom.xml clean verify
npm --prefix frontend ci --include=dev
npm --prefix frontend run build
(cd frontend && npx playwright install chromium)
node scripts/verify.mjs
```

已安装 Chromium 时可以跳过安装命令。请使用非 root 账号，确保 PostgreSQL 的 `initdb`、`pg_ctl`、`createdb` 和 `psql` 在 PATH 中。验收脚本在随机端口启动服务，为管理员生成随机密码，测试完成后清理临时数据库和进程。[权限验收](scripts/permissions.mjs)使用多个部门和账号，覆盖接口与桌面、移动端页面。

## 使用自己的开发数据库

准备一个独立的空 PostgreSQL 开发库，给应用账号建表权限。复制 [deploy/.env.example](deploy/.env.example) 到 `deploy/.env`，填写连接信息，使用可在 Bash 中加载的引号。请勿把本地凭据写入版本库。应用启动时 Flyway 在指定库执行 [迁移脚本](backend/sys-infra/src/main/resources/db/migration)，请先核对库名。

首次启动时，在环境中为 `admin` 提供独立的 `APP_ADMIN_PASSWORD`，长度为 10 至 72 个 UTF-8 字节。未设置时应用会在迁移后拒绝完成初始化。首次启动成功后移除该变量，后续重启不重设密码。从旧版迁移前先备份并演练恢复，V1 示例记录将归属总部管理员。

```bash
(
  set -a
  source deploy/.env
  set +a
  java -jar backend/sys-server/target/sys-server-*.jar
)
```

另开终端运行 `npm --prefix frontend run dev`，打开终端中的网址。页面默认通过 Vite 访问 `http://127.0.0.1:8080`。修改后端端口时同步设置 `API_PROXY_TARGET`。详见[前端使用说明](frontend/README.md)和[接口文档](docs/api.md)。

## 部署示例

[systemd 服务样例](deploy/application.service.example)使用单个可执行 JAR，[Nginx 站点样例](deploy/nginx.conf.example)提供静态资源和同源 API 代理。按目标主机调整运行用户、Java 路径、环境文件、端口和目录，将 JAR 放到服务配置指定的 `server.jar`，将前端构建结果放到 Nginx 的 `root` 目录。示例仅监听本机。生产部署前配置 HTTPS 和 `APP_COOKIE_SECURE=true`，保持前端和 API 同源，单独配置机密、代理限流、日志留存与数据库备份。

## 模块边界

| 后端模块 | 职责 | 允许直接依赖的系统模块 |
| --- | --- | --- |
| `sys-domain` | 领域模型和领域契约 | 无 |
| `sys-application` | 应用服务接口、实现和外部能力接口 | `sys-domain` |
| `sys-api` | API 契约 | 无 |
| `sys-api-impl` | API 适配和 DTO 转换 | `sys-api`、`sys-application` |
| `sys-infra` | 仓储与外部集成实现 | `sys-domain`、`sys-application` |
| `sys-server` | 启动入口和组合根 | 按装配需要引用其他系统模块 |

六个 Maven 模块位于 `backend/`，由 `backend/pom.xml` 聚合。独立的前端工程位于同级的 `frontend/`。`sys-server` 直接声明装配时使用的五个模块。`sys-infra` 依赖领域仓储契约与应用层的身份、口令和审计接口。

替换 Demo 时同步调整各模块的 `demo` 包、启动类的 Bean 装配、`DemoWebTest`、权限码、前端示例页面、`scripts/acceptance.mjs` 和 `scripts/permissions.mjs`。已执行过的 Flyway 迁移保留原样，后续变更使用新版本脚本。

## 业务契约

新增业务域时，在 `api` 和 `application.service` 下按业务域建包。可参考 [DemoApi](backend/sys-api/src/main/java/com/company/system/api/demo/DemoApi.java) 和 [DemoApplicationService](backend/sys-application/src/main/java/com/company/system/application/service/demo/DemoApplicationService.java)。

| 业务接口 | 继承的标记接口 | 公开实例方法 | 实现位置 |
| --- | --- | --- | --- |
| `*Api` | `api.Api` | 接收一个实现 `ApiRequest` 的请求，返回实现 `ApiResponse` 的响应 | `apiimpl` |
| `*ApplicationService` | `application.service.ApplicationService` | 接收一个实现 `Command` 或 `Query` 的参数，返回实现 `ApplicationResult` 的结果 | 对应业务包的 `impl` 子包 |
| `*Gateway` | `application.integration.Gateway` | 由外部能力决定 | `infra` |

API 和应用服务的实现类以对应接口名加 `Impl` 命名。方法签名使用具体类型，保留各自的业务字段。标记只要求加在方法的直接入参和返回类型上，集合内的明细对象可以保持为普通 DTO。

## 架构和契约检查

- Maven Enforcer 在 `validate` 阶段按模块边界检查同一 `groupId` 下的 `sys-*` 直接依赖。子模块通过 `allowed.system.dependencies` 声明允许的依赖。领域模块还禁止直接或间接引入 Spring 和 MyBatis。
- [ArchUnit 架构测试](backend/sys-server/src/test/java/com/company/system/ArchitectureTest.java) 在 `sys-server` 中按包检查六个模块之间的生产代码依赖。API 适配层仅依赖 API 和应用层契约。应用层把领域输入错误转换为应用异常，HTTP 适配层再映射为 400。实现 `DomainRepository` 的类应放在 `infra` 包下。
- [契约测试](backend/sys-server/src/test/java/com/company/system/ContractTest.java) 会检查接口继承、命名、方法签名和实现位置。

仅检查 POM 依赖时可运行 `mvn -f backend/pom.xml validate`。替换 Java 根包名时，将 `ArchitectureTest` 和 `ContractTest` 一并移到新根包。

## 系统清单

[清单示例](system.manifest.example.json)列出模板、模块和能力选择。业务数据、凭据和运行环境配置另行管理。
