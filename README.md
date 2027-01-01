# SystemScaffold

beeOS 的系统资产脚手架集合。

## 目录约定

```text
SystemScaffold/
├── README.md
├── catalog/
│   ├── capabilities.json       # 能力目录和版本依赖
│   └── system-manifest.schema.json
├── scripts/
│   ├── validate-manifest.mjs   # 系统清单校验
│   └── validate-manifest.test.mjs
└── templates/
    └── <template_id>/
        ├── template.yaml      # 模板元数据和版本
        ├── system.manifest.example.json
        ├── README.md          # 模板说明
        ├── backend/           # Java 后端
        │   ├── pom.xml        # Maven 聚合工程
        │   └── sys-*/         # 六个后端模块
        └── frontend/          # 独立前端工程
```

每个模板使用 `templates/<template_id>` 目录维护。生成出的公司系统是独立仓库，记录所使用的 `scaffold_version` 和 `template_version`，不直接作为本仓库的子目录长期维护。

模板按需在 `backend/` 和 `frontend/` 同级增加以下目录，有实际内容时再创建。

| 目录 | 用途 |
| --- | --- |
| `deploy/` | 部署配置、发布和回滚 |
| `ops/` | 运行巡检、监控、备份和恢复演练 |
| `docs/` | 架构、接口和开发文档 |
| `scripts/` | 当前系统的构建、启动和验证脚本 |

仓库根目录的 `scripts/` 存放跨模板工具。模板内部的脚本随系统独立维护。

## 当前模板

- `basic_system` 是第一个基础系统模板，包含 Java Maven 多模块后端骨架和无依赖前端入口。
- `wms` 是基于 `basic_system` 生成的仓储管理系统业务脚手架，覆盖仓库、库位、入库、库存和出库核心流程。
- `crm` 是基于 `basic_system` 生成的客户关系管理系统业务脚手架，覆盖客户、联系人和销售机会最小闭环。
- `erp`、`ehr` 目前是模板占位目录，暂不初始化脚手架内容。

## 构建模板

从仓库根目录运行以下命令。将 `basic_system` 换成 `crm` 或 `wms` 即可验证对应模板。

```bash
template=templates/basic_system
node scripts/validate-manifest.mjs "$template/system.manifest.example.json"
mvn -f "$template/backend/pom.xml" verify
npm --prefix "$template/frontend" run build
```

清单的 `modules` 继续使用逻辑名称。校验器检查聚合工程 `backend/pom.xml`，将 `sys-domain` 等模块名映射到 `backend/sys-domain/pom.xml` 等文件，将 `frontend` 映射到 `frontend/package.json`。目录名 `backend`、`deploy` 和 `ops` 不作为模块登记。

## 模板边界

- 模板目录本身就是项目骨架，不再增加 `files/` 中间层。
- 公司的组织规则、领域模型和外部集成放在生成后的系统实例中。
- 生成器和更完整的组件实现会在能力目录稳定后继续增加。

## 系统清单和能力目录

`catalog/capabilities.json` 维护能力 ID、版本、状态和依赖。具体系统通过系统清单选择模板、模块和可用能力。

不指定清单时，校验器默认读取 `basic_system` 的示例清单。第二条命令运行模板布局回归测试。

```bash
node scripts/validate-manifest.mjs
node --test scripts/validate-manifest.test.mjs
```

当前校验会检查清单字段、版本格式、模块重复项、能力 ID、能力状态和能力依赖。它还没有生成代码，生成器会在清单契约稳定后补充。

相关文件如下：

- `catalog/capabilities.json` 登记能力、版本、状态和依赖。
- `catalog/system-manifest.schema.json` 约束系统清单的基本结构。
- `templates/basic_system/system.manifest.example.json` 展示基础模板生成系统的最小清单。
- `scripts/validate-manifest.mjs` 在不引入第三方依赖的情况下校验能力目录和系统清单。

能力进入 `available` 状态前，需要先补齐实现、依赖和测试。`planned` 能力可以登记在目录中，暂时不能被系统清单选用。
