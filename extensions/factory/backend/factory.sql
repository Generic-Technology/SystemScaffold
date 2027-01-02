-- 本地跟单事件按订单行递增，最新一条保存当前状态。原始 ERP 快照始终用于追溯。
CREATE TABLE factory_event (
    id UUID PRIMARY KEY,
    line_id UUID NOT NULL REFERENCES factory_order_line(id),
    version INTEGER NOT NULL CHECK (version > 0),
    action TEXT NOT NULL CHECK (action IN ('submit','approve','reject','assign','progress','report','resolve')),
    actor_id UUID NOT NULL REFERENCES sys_user(id),
    actor_name TEXT NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    from_stage TEXT NOT NULL,
    to_stage TEXT NOT NULL,
    progress INTEGER NOT NULL CHECK (progress BETWEEN 0 AND 100),
    assignee TEXT NOT NULL,
    planned_on DATE NOT NULL,
    approval TEXT NOT NULL CHECK (approval IN ('未提交','待审批','已通过','已驳回')),
    issue TEXT,
    note TEXT,
    UNIQUE (line_id, version)
);
