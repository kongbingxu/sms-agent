package com.br.sms.agentcommon.dto;

import com.alibaba.fastjson.JSONArray;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import java.util.Map;

/**
 * 用户详情（用户信息 + 会话 + 角色 + 资源 + 权限组）
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SmsAgentUserDetail extends SmsAgentUserInfo {

    private String sessionId;

    private List<SmsAgentRole> roleList;

    private List<SmsAgentResource> resourcesList;

    private Map<String, JSONArray> permissionGroups;

    public SmsAgentUserDetail(SmsAgentUserInfo user,
                              List<SmsAgentRole> roleList,
                              List<SmsAgentResource> resourcesList,
                              Map<String, JSONArray> permissionGroups) {
        super(user);
        this.roleList = roleList;
        this.resourcesList = resourcesList;
        this.permissionGroups = permissionGroups;
    }
    public SmsAgentUserDetail() {
    }
}
