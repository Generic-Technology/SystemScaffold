# SystemScaffold

beeOS 的系统资产脚手架集合。

## 目录约定

```text
SystemScaffold/
├── README.md
├── templates/
│   └── <template_id>/
│       ├── template.yaml      # 模板元数据和版本
│       ├── README.md          # 模板说明
│       ├── pom.xml            # 后端多模块工程
│       ├── sys-*/             # 后端模块
│       └── frontend/          # 前端入口
```

每个模板使用 `templates/<template_id>` 目录维护。生成出的公司系统是独立仓库，记录所使用的 `scaffold_version` 和 `template_version`，不直接作为本仓库的子目录长期维护。

## 当前模板

- `basic_system` 是第一个基础系统模板，包含 Java Maven 多模块后端骨架和无依赖前端入口。
- `erp`、`crm`、`ehr` 目前是模板占位目录，暂不初始化脚手架内容。

## 模板边界

- 模板目录本身就是项目骨架，不再增加 `files/` 中间层。
- 公司的组织规则、领域模型和外部集成放在生成后的系统实例中。
- 生成器、共享代码和测试在有真实实现后再按需增加目录。
