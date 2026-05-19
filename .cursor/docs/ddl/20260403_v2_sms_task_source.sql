-- 迁移：sms_task 增加来源字段（与 .cursor/docs/数据库设计.md 一致）
-- 已有库执行前请确认未重复执行。

ALTER TABLE `sms_task`
    ADD COLUMN `source` TINYINT NOT NULL DEFAULT 1 COMMENT '来源（1：sms-agent、2：outbound-api）' AFTER `task_name`;
