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

主要领域对象位于 `sys-domain`：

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

## 项目结构

- `sys-domain` 领域模型和领域契约
- `sys-application` 业务服务和应用命令
- `sys-api` API 契约
- `sys-api-impl` API 适配和 DTO 转换
- `sys-infra` 仓储与外部集成实现
- `sys-server` 启动入口和组合根
- `frontend` 前端入口占位

具体 Web 框架、数据库实现、客户分群、销售预测和外部 CRM 集成不在本版本范围内。

## 构建

```bash
mvn test
npm --prefix frontend run build
```

## 系统清单

`system.manifest.example.json` 展示了一个系统实例如何选择本模板、后端模块和能力。校验命令从仓库根目录执行：

```bash
node scripts/validate-manifest.mjs templates/crm/system.manifest.example.json
```

清单只描述系统选择，不替代具体领域模型。生成后的系统仍需要定义自己的客户字段、销售流程和外部集成。
