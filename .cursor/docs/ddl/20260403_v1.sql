-- 迁移：2026-04-03 v1
-- 与 .cursor/docs/数据库设计.md 全量 CREATE 对齐；执行前请确认环境未执行过本脚本。
-- 执行顺序：按下列语句自上而下；依赖以实际库结构为准。

ALTER TABLE `sms_agent_config`
    ADD COLUMN `slient_start_time` VARCHAR(10) NULL COMMENT '静默开始时间' AFTER `mock_variable`;

ALTER TABLE `sms_agent_config`
    ADD COLUMN `slient_end_time` VARCHAR(10) NULL COMMENT '静默结束时间' AFTER `slient_start_time`;

ALTER TABLE `sms_case`
    ADD COLUMN `request_id` VARCHAR(64) NULL COMMENT '外呼侧请求流水号' AFTER `task_id`;

ALTER TABLE `sms_case`
    ADD COLUMN `org_phone` VARCHAR(128) NULL COMMENT '原文手机号' AFTER `phone`;

ALTER TABLE `sms_case`
    ADD COLUMN `call_summary` LONGTEXT NULL COMMENT '外呼侧通话小计' AFTER `reg_location`;

ALTER TABLE `sms_case`
    MODIFY COLUMN `status` TINYINT(3) DEFAULT 0 NULL COMMENT '案件状态（0-待处理，4-手动终止，10-数据异常，11-处理完成，12-数据重复）';

ALTER TABLE `sms_llm_log` DROP INDEX `idx_request_id`;

ALTER TABLE `sms_llm_log`
    CHANGE COLUMN `request_id` `receive_message_ids` LONGTEXT NULL COMMENT '聚合接到的消息（逗号分隔）';

ALTER TABLE `sms_message`
    ADD COLUMN `receive_status` TINYINT NULL COMMENT '接收状态（0-待聚合，1-已聚合（待LLM生成回复））' AFTER `send_time`;
