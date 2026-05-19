# -*- coding: utf-8 -*-
"""生成 4 条 INSERT SQL 到单独文件，供 MCP mysql_query 执行。value 内单引号已转义为 ''。"""
import os

from default_config_values import DECISION, TAGGING, RULE_GEN, SUMMARY

def esc(s):
    return s.replace("\\", "\\\\").replace("'", "''")

def main():
    dir = os.path.dirname(os.path.abspath(__file__))
    for key, value in [("DECISION", DECISION), ("TAGGING", TAGGING), ("RULE_GEN", RULE_GEN), ("SUMMARY", SUMMARY)]:
        sql = "INSERT INTO sms_agent_default_config (api_code, `key`, value, is_delete) VALUES (NULL, '%s', '%s', 0) ON DUPLICATE KEY UPDATE value = VALUES(value), update_time = NOW();" % (key, esc(value))
        path = os.path.join(dir, "insert_%s.sql" % key.lower())
        with open(path, "w", encoding="utf-8") as f:
            f.write(sql)
        print("Wrote", path)

if __name__ == "__main__":
    main()
