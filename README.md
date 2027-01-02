# SystemScaffold 0.4.0

从系统清单生成独立工程。基础模板提供单企业管理后台、登录与会话、组织与岗位、用户与角色、数据和字段权限、操作审计。后端使用 Spring Boot 和 PostgreSQL，前端使用 Vue 3。生成后的系统可在自己的仓库中开发和运行。

## 快速验证

在仓库根目录执行以下命令。默认验收使用 [AI 工厂示例清单](examples/factory-ai-system.json)，用新的包名和产品名在临时目录生成工程，构建前后端，并启动隔离的 PostgreSQL、Spring Boot 和 Vite 服务。[基础版](examples/factory-base.json)提供客户、供应商和产品模块。[项目一经营版 1.0](extensions/factory/docs/factory.md)增加跟进和新品、经营驾驶舱、审批、缺料预警与有来源的岗位问答。验收使用合成记录，不连接企业 ERP 或真实模型服务。通用模板和项目版本分别管理。

```bash
node --test scripts/*.test.mjs
node scripts/verify-system.mjs
node scripts/verify-update.mjs
```

| 环节 | 需要的本地工具 |
| --- | --- |
| 校验清单、生成源码 | Node.js 18+、Python 3.8+，仅用标准库 |
| 完整构建 | JDK 21、Maven 3.9.1+、Node.js 22.12+、npm |
| 端到端验收 | 非 root 用户，PATH 中可用的 PostgreSQL 服务端工具 `initdb`、`pg_ctl`、`createdb`、`psql` 和 Playwright Chromium。已在 PostgreSQL 16 验证 |

首次使用须能获取 Maven 和 npm 依赖，或已在本机缓存。尚未安装对应版本的 Chromium 时，在仓库根目录运行以下命令。

```bash
(cd templates/basic_system/frontend && npm ci --include=dev && npx playwright install chromium)
```

独立验收覆盖数据库迁移、接口约束、关联可见性、敏感字段、写入审计、重启回读、桌面和手机布局。设置 `VERIFY_SCREENSHOT_DIR` 可保存截图。`verify-update.mjs` 在同一临时数据库先后启动两版后端，核对旧记录、手写文件、字段扩容、新权限和关联。两项验收均使用临时 PostgreSQL 集群。

仅需管理后台时使用 [空白清单](templates/basic_system/system.manifest.example.json)。[可选演示清单](examples/demo-system.json)另有跨部门、多角色、密码、账号停用和会话撤销测试。

```bash
node scripts/verify-system.mjs --manifest templates/basic_system/system.manifest.example.json
node scripts/verify-system.mjs --manifest examples/demo-system.json
```

## 生成并保留一个项目

通用项目从 [basic_system 清单](templates/basic_system/system.manifest.example.json) 起步。工厂项目可复制[示例清单](examples/factory-ai-system.json)，修改 `id`、`name`、`package` 和 `version`。`package.group` 同时用作 Maven groupId 与 Java 根包，`package.name` 用作聚合工程 artifactId。明确填写 `template.version` 和 `scaffold_version`。生成器会在写文件前检查必需模块、能力和依赖，详见[能力与版本规则](catalog/README.md)。

```bash
node scripts/validate-manifest.mjs examples/factory-ai-system.json
node scripts/generate-system.mjs --manifest examples/factory-ai-system.json --output ../factory-ai-system
node scripts/verify-system.mjs --system ../factory-ai-system
(cd ../factory-ai-system && node scripts/ops-release.mjs drill)
```

经营版构建后可在生成的工程根目录运行 `node scripts/preview.mjs`。演示使用临时 PostgreSQL、随机管理员口令和模拟订单，仅监听本机，退出后清除试用数据。

生成器校验输入，复制源码，替换工程坐标、Java 包路径、扫描位置、测试和前端名称，写入 `system.manifest.json` 和本地 schema。目标路径必须尚不存在或为空目录。不会覆盖现有项目，也不会执行构建、初始化 Git、部署或连接数据库。开发机的依赖、构建结果和本地环境文件不随模板复制。

`--system` 会在指定工程运行 Maven、npm 和项目自带的验收脚本，请用于可信的生成工程。若只想临时验证另一份清单，使用 `node scripts/verify-system.mjs --manifest <路径>`，验证完会清理临时工程。生成与验收命令从当前工作目录解析相对路径，单独运行 `validate-manifest.mjs [清单] [能力目录]` 时沿用仓库根目录。

## 增量生成

在工程外复制并编辑项目当前的 `system.manifest.json`，保留原工程的身份和版本。不要直接编辑受管文件。先预览，再核对变更，最后验收。

```bash
node scripts/generate-system.mjs --manifest ./next.json --update ../factory-ai-system --dry-run
node scripts/generate-system.mjs --manifest ./next.json --update ../factory-ai-system
node scripts/verify-system.mjs --system ../factory-ai-system
(cd ../factory-ai-system && node scripts/ops-release.mjs drill)
```

[业务定义与变更规则](catalog/README.md#业务模块定义)适用于由本版 `basic_system` 生成且保留 `scaffold.lock.json` 的系统。生成命令只改文件。启动应用时 Flyway 才会执行新迁移，生产库需提前备份和演练。已有 0.3.0 工程仍用对应版本做验收，迁移到本版需要单独评估。

## 模板演进

模板按通用架构、能力实现和自动化验收结果演进。已生成的系统独立发布。已有项目需要升级时，在项目侧评估代码和数据迁移，脚手架的校验规则对所有项目一致。

## 模板范围

| 模板 | 内容 | 自动验收范围 |
| --- | --- | --- |
| [basic_system](templates/basic_system/README.md) | 0.4.0 单企业管理后台及[身份与权限模型](templates/basic_system/docs/identity.md) | 六模块约束、接口测试、前端构建、真实数据库与浏览器 |
| [crm](templates/crm/README.md) | 0.2.0 客户、联系人、商机和静态工作台 | 生成、Java 架构与契约、静态前端构建 |
| [wms](templates/wms/README.md) | 0.2.0 仓库、库位、入库、库存和出库 | 生成、Java 架构与契约、静态前端构建 |

`erp`、`ehr` 是预留目录。模板通过 `template.yaml` 登记模块、能力和扩展点。`backend/` 聚合六个 `sys-*` 子模块，`frontend/` 为独立前端。`deploy/`、`ops/`、`docs/` 和 `scripts/` 按实际需要同级增加。仓库根目录的 `scripts/` 管理跨模板工具，模板内的脚本随系统交付。

## 构建模板

```bash
template=templates/basic_system
node scripts/validate-manifest.mjs "$template/system.manifest.example.json"
mvn -B -itr -f "$template/backend/pom.xml" clean verify
if [ -f "$template/frontend/package-lock.json" ]; then npm --prefix "$template/frontend" ci --include=dev; fi
npm --prefix "$template/frontend" run build
```

将 `basic_system` 换成 `crm` 或 `wms` 即可单独构建业务模板。[运行说明](templates/basic_system/README.md)介绍生成后的独立启动方式。
