-- 一批是一份完整只读来源快照。审批和进度写入本系统，不改变外部 ERP。
CREATE TABLE factory_batch (
    id UUID PRIMARY KEY,
    source VARCHAR(80) NOT NULL,
    imported_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    owner_id UUID NOT NULL REFERENCES sys_user(id),
    department_id UUID NOT NULL REFERENCES sys_department(id),
    digest VARCHAR(64) NOT NULL UNIQUE,
    rows_count INTEGER NOT NULL CHECK (rows_count > 0),
    revision INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE factory_order_line (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES factory_batch(id),
    owner_id UUID NOT NULL REFERENCES sys_user(id),
    department_id UUID NOT NULL REFERENCES sys_department(id),
    source_row INTEGER NOT NULL,
    order_no TEXT NOT NULL,
    line_no TEXT NOT NULL,
    customer_code TEXT NOT NULL,
    customer_name TEXT NOT NULL,
    product_code TEXT NOT NULL,
    product_name TEXT NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    amount NUMERIC(16,2) CHECK (amount >= 0),
    currency VARCHAR(3) NOT NULL,
    ordered_on DATE NOT NULL,
    due_on DATE NOT NULL CHECK (due_on >= ordered_on),
    stage VARCHAR(16) NOT NULL CHECK (stage IN ('接单','确认','材料准备','采购','生产','质检','包装','出货')),
    progress INTEGER NOT NULL CHECK (progress BETWEEN 0 AND 100),
    assignee VARCHAR(80) NOT NULL,
    planned_on DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE(batch_id, order_no, line_no)
);
CREATE UNIQUE INDEX factory_active_line ON factory_order_line(order_no, line_no) WHERE active;
CREATE INDEX factory_due ON factory_order_line(due_on, department_id) WHERE active;
CREATE TABLE factory_material (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES factory_batch(id),
    code TEXT NOT NULL,
    name TEXT NOT NULL,
    unit TEXT NOT NULL,
    stock NUMERIC(16,3) NOT NULL CHECK (stock >= 0),
    reserved NUMERIC(16,3) NOT NULL CHECK (reserved >= 0),
    lead_days INTEGER NOT NULL CHECK (lead_days >= 0),
    source_row INTEGER NOT NULL,
    UNIQUE(batch_id, code)
);
CREATE TABLE factory_usage (
    line_id UUID NOT NULL REFERENCES factory_order_line(id),
    material_id UUID NOT NULL REFERENCES factory_material(id),
    per_unit NUMERIC(16,4) NOT NULL CHECK (per_unit > 0),
    source_row INTEGER NOT NULL,
    PRIMARY KEY(line_id, material_id)
);

-- 预览只保存授权人、来源、摘要与基线，不保存上传文件或业务行。
CREATE TABLE factory_preview (
    owner_id UUID PRIMARY KEY REFERENCES sys_user(id),
    source TEXT NOT NULL,
    digest VARCHAR(64) NOT NULL,
    base_id TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);
