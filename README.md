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
│   ├── template.mjs            # 模板元数据和工程检查
│   ├── check-template-poms.py  # 读取 Maven 聚合关系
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

每个模板使用 `templates/<template_id>` 目录维护。生成出的公司系统是独立仓库，在清单中用 `scaffold_version` 和 `template.version` 分别记录脚手架版本和模板版本。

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

清单校验使用 Node.js 18+ 和 Python 3.8+ 的标准库，无需安装第三方包。构建模板还需要 JDK 21、Maven 和 npm。

从仓库根目录运行以下命令。将 `basic_system` 换成 `crm` 或 `wms` 即可验证对应模板。

```bash
template=templates/basic_system
node scripts/validate-manifest.mjs "$template/system.manifest.example.json"
mvn -f "$template/backend/pom.xml" verify
npm --prefix "$template/frontend" run build
```

清单的 `modules` 使用逻辑名称。例如，`sys-domain` 对应 `backend/sys-domain/pom.xml`，`frontend` 对应 `frontend/package.json`。目录名 `backend`、`deploy` 和 `ops` 不作为模块登记。

## 模板边界

- 模板目录本身就是项目骨架，不再增加 `files/` 中间层。
- 公司的组织规则、领域模型和外部集成放在生成后的系统实例中。
- 生成器和更完整的组件实现会在能力目录稳定后继续增加。

## 系统清单和能力目录

[能力目录](catalog/capabilities.json)登记全局能力。[模板元数据](templates/basic_system/template.yaml)声明该模板的必需模块和可选能力。[系统清单](templates/basic_system/system.manifest.example.json)记录具体项目的选择。详细规则见[清单校验说明](catalog/README.md)。

从仓库根目录运行校验和回归测试。校验器默认使用 `basic_system` 的示例清单，也可接收外部系统清单和可选的能力目录。相对路径从 SystemScaffold 仓库根目录解析。

```bash
node scripts/validate-manifest.mjs
node scripts/validate-manifest.mjs templates/crm/system.manifest.example.json catalog/capabilities.json
node --test scripts/validate-manifest.test.mjs
```

校验器读取清单、模板和工程文件，检查版本、模块、能力及依赖。通过时退出码为 0，失败时退出码为 1，标准错误输出给出具体字段或文件。校验过程不生成代码，也不执行模板的构建脚本。
