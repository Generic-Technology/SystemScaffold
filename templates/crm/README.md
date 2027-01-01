# crm

基于 `basic_system` 生成的客户关系管理系统业务脚手架。

## 定位

这个模板保留 `basic_system` 的基础工程模块，并增加 CRM 的最小业务闭环。生成后的系统可以在独立仓库中继续加入客户字段、销售流程、外部集成和组织规则。

## 版本

- 模板版本：`0.1.0`
- 兼容脚手架版本：`0.1.0`
- Java 包根：`com.company.crm`

## 当前范围

当前版本包含 Java 21 + Maven 多模块后端骨架、无依赖前端入口和 CRM 领域对象。首版聚焦客户主数据与销售机会，避免把合同、回款、营销自动化等尚未确定的业务规则固化进通用模板。

主要领域对象位于 `backend/sys-domain/`。

- `Customer` 客户聚合根，维护客户编码、名称、状态和联系人
- `Contact` 客户聚合内部的联系人实体
- `Opportunity` 商机聚合根，维护商机编码、客户、金额、预计成交日期和销售阶段

首版包含的应用能力：

- 创建客户并查询客户摘要
- 为客户增加联系人
- 创建商机并校验客户存在
- 按规则推进商机阶段或关闭商机
- 查询商机摘要

商机阶段按 `LEAD -> QUALIFIED -> PROPOSAL -> WON` 单向推进，也可以从未关闭阶段进入 `LOST`。客户和商机的 UUID 是技术主键，客户编码和商机编码是业务标识，后续可按具体组织规则替换编码策略。

## 模块边界

| 后端模块 | 职责 | 允许直接依赖的系统模块 |
| --- | --- | --- |
| `sys-domain` | 领域模型和领域契约 | 无 |
| `sys-application` | 应用服务接口、实现和外部能力接口 | `sys-domain` |
| `sys-api` | API 契约 | 无 |
| `sys-api-impl` | API 适配和 DTO 转换 | `sys-api`、`sys-application` |
| `sys-infra` | 仓储与外部集成实现 | `sys-domain`、`sys-application` |
| `sys-server` | 启动入口和组合根 | 按装配需要引用其他系统模块 |

六个 Maven 模块位于 `backend/`，由 `backend/pom.xml` 聚合。独立的前端工程位于同级的 `frontend/`。系统清单沿用 `sys-domain` 等模块名和 `frontend`。

具体 Web 框架、数据库实现、客户分群、销售预测和外部 CRM 集成不在本版本范围内。

## 业务契约

新增业务域时，在 `api` 和 `application.service` 下按业务域建包。可参考 [CrmApi](backend/sys-api/src/main/java/com/company/crm/api/crm/CrmApi.java) 和 [CustomerApplicationService](backend/sys-application/src/main/java/com/company/crm/application/service/customer/CustomerApplicationService.java)。

| 业务接口 | 继承的标记接口 | 公开实例方法 | 实现位置 |
| --- | --- | --- | --- |
| `*Api` | `api.Api` | 接收一个实现 `ApiRequest` 的请求，返回实现 `ApiResponse` 的响应 | `apiimpl` |
| `*ApplicationService` | `application.service.ApplicationService` | 接收一个实现 `Command` 或 `Query` 的参数，返回实现 `ApplicationResult` 的结果 | 对应业务包的 `impl` 子包 |
| `*Gateway` | `application.integration.Gateway` | 由外部能力决定 | `infra` |

API 和应用服务的实现类以对应接口名加 `Impl` 命名。方法签名使用具体类型，保留各自的业务字段。标记只要求加在方法的直接入参和返回类型上，集合内的明细对象可以保持为普通 DTO。

## 构建

在本模板根目录运行以下命令，分别验证后端并构建前端。

```bash
mvn -f backend/pom.xml verify
npm --prefix frontend run build
```

后端验证包含模块依赖、架构和业务契约检查。

- Maven Enforcer 在 `validate` 阶段按模块边界检查同一 `groupId` 下的 `sys-*` 直接依赖。子模块通过 `allowed.system.dependencies` 声明允许的依赖。领域模块还禁止直接或间接引入 Spring 和 MyBatis。
- [ArchUnit 架构测试](backend/sys-server/src/test/java/com/company/crm/ArchitectureTest.java) 在 `sys-server` 中按包检查六个模块之间的生产代码依赖。API 适配层可以使用经应用层传递可见的领域类型，但不能引用 `domain.repository` 或 `application.service..impl` 下的类。实现 `DomainRepository` 的类应放在 `infra` 包下。
- [契约测试](backend/sys-server/src/test/java/com/company/crm/ContractTest.java) 会检查接口继承、命名、方法签名和实现位置。

仅检查 POM 依赖时可运行 `mvn -f backend/pom.xml validate`。替换 Java 根包名时，将 `ArchitectureTest` 和 `ContractTest` 一并移到新根包。

## 系统清单

`system.manifest.example.json` 展示了一个系统实例如何选择本模板、后端模块和能力。在 SystemScaffold 仓库根目录运行清单校验。

```bash
node scripts/validate-manifest.mjs templates/crm/system.manifest.example.json
```

清单只描述系统选择，不替代具体领域模型。生成后的系统仍需要定义自己的客户字段、销售流程和外部集成。
