-- 已有数据库的一次性迁移：sys_user 增加直属上级 parent_id，用于 TEAM 数据范围。
USE hc_crm;

ALTER TABLE sys_user
  ADD COLUMN parent_id BIGINT DEFAULT NULL COMMENT '直属上级用户ID，用于团队(TEAM)数据范围',
  ADD KEY idx_user_parent (parent_id);
