-- 一个数据库对应一家企业。固定组织主键保证只能创建一条企业记录。
CREATE TABLE sys_organization (
    id UUID PRIMARY KEY CHECK (id = '00000000-0000-0000-0000-000000000001'),
    name VARCHAR(80) NOT NULL
);

CREATE TABLE sys_department (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    parent_id UUID REFERENCES sys_department(id),
    CHECK (parent_id <> id),
    UNIQUE (parent_id, name)
);
CREATE UNIQUE INDEX sys_root_department_name ON sys_department(name) WHERE parent_id IS NULL;

CREATE TABLE sys_position (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    department_id UUID NOT NULL REFERENCES sys_department(id),
    UNIQUE (department_id, name),
    UNIQUE (id, department_id)
);

CREATE TABLE sys_user (
    id UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE CHECK (username = lower(username)),
    display_name VARCHAR(80) NOT NULL,
    department_id UUID NOT NULL REFERENCES sys_department(id),
    position_id UUID,
    enabled BOOLEAN NOT NULL,
    built_in BOOLEAN NOT NULL DEFAULT FALSE,
    password_hash VARCHAR(128),
    CHECK (password_hash IS NOT NULL OR (built_in AND NOT enabled)),
    FOREIGN KEY (position_id, department_id) REFERENCES sys_position(id, department_id)
);
CREATE UNIQUE INDEX sys_single_admin ON sys_user(built_in) WHERE built_in;

CREATE TABLE sys_role (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    scope VARCHAR(16) NOT NULL CHECK (scope IN ('ALL', 'DEPARTMENT', 'SELF', 'CUSTOM')),
    built_in BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE sys_user_role (
    user_id UUID NOT NULL REFERENCES sys_user(id),
    role_id UUID NOT NULL REFERENCES sys_role(id),
    PRIMARY KEY (user_id, role_id)
);
CREATE TABLE sys_role_permission (
    role_id UUID NOT NULL REFERENCES sys_role(id),
    permission VARCHAR(80) NOT NULL,
    PRIMARY KEY (role_id, permission)
);
CREATE TABLE sys_role_department (
    role_id UUID NOT NULL REFERENCES sys_role(id),
    department_id UUID NOT NULL REFERENCES sys_department(id),
    PRIMARY KEY (role_id, department_id)
);

CREATE TABLE sys_session (
    token_hash CHAR(64) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES sys_user(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX sys_session_user ON sys_session(user_id);
CREATE INDEX sys_session_expiry ON sys_session(expires_at);

CREATE TABLE sys_audit (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    principal_type VARCHAR(16) NOT NULL CHECK (principal_type IN ('HUMAN', 'AGENT', 'SYSTEM')),
    principal_id UUID,
    department_id UUID,
    authorized_by UUID,
    username VARCHAR(64) NOT NULL,
    action VARCHAR(160) NOT NULL,
    target VARCHAR(160) NOT NULL,
    status INTEGER NOT NULL,
    trace_id VARCHAR(64) NOT NULL,
    detail TEXT NOT NULL
);
CREATE INDEX sys_audit_by_actor ON sys_audit(principal_id, id DESC);
CREATE INDEX sys_audit_by_department ON sys_audit(department_id, id DESC);
CREATE INDEX sys_audit_trace ON sys_audit(trace_id);

INSERT INTO sys_organization VALUES ('00000000-0000-0000-0000-000000000001', '我的企业');
INSERT INTO sys_department VALUES ('00000000-0000-0000-0000-000000000002', '总部', NULL);
INSERT INTO sys_role VALUES ('00000000-0000-0000-0000-000000000003', '系统管理员', 'ALL', TRUE);
-- 启动时用外部注入的口令激活，没有默认口令。
INSERT INTO sys_user (id, username, display_name, department_id, enabled, built_in)
VALUES ('00000000-0000-0000-0000-000000000004', 'admin', '系统管理员',
        '00000000-0000-0000-0000-000000000002', FALSE, TRUE);
INSERT INTO sys_user_role VALUES ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000003');
INSERT INTO sys_role_permission
SELECT '00000000-0000-0000-0000-000000000003'::uuid, unnest(ARRAY[
    'access.manage','audit.read','demo.read','demo.create','demo.update','demo.delete','demo.cost','demo.profit'
]);
CREATE INDEX sys_audit_login ON sys_audit(username, id DESC) WHERE action = 'POST /api/auth/login';
