ALTER TABLE demo
    ADD COLUMN owner_id UUID REFERENCES sys_user(id),
    ADD COLUMN department_id UUID REFERENCES sys_department(id),
    ADD COLUMN cost NUMERIC(16, 2) CHECK (cost >= 0),
    ADD COLUMN profit NUMERIC(16, 2);

-- V1 示例数据没有归属信息，统一由内置管理员接管。
UPDATE demo SET owner_id = u.id, department_id = u.department_id FROM sys_user u WHERE u.built_in;
ALTER TABLE demo ALTER COLUMN owner_id SET NOT NULL, ALTER COLUMN department_id SET NOT NULL;
CREATE INDEX demo_by_owner ON demo(owner_id);
CREATE INDEX demo_by_department ON demo(department_id);
