package com.br.sms.agentweb.dto;

import com.br.sms.agentcommon.dto.SmsAgentResource;
import com.br.sms.agentcommon.dto.SmsAgentRole;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * 用户中心登录接口返回结构
 *
 * @author Generated
 */
@Data
public class LoginResponse {

    @JsonProperty("sessionid")
    private String sessionId;

    private List<SmsAgentRole> roleList;

    private List<SmsAgentResource> resourcesList;

    private String systemType;

    private Integer id;

    private String username;

    private String realName;

    private String authRobotScenarios;

    private Integer lastUsedRobotScenario;

    private Integer status;

    @JsonProperty("createdate")
    private String createDate;

    @JsonProperty("createuserid")
    private Integer createUserId;

    private String updateTime;

    @JsonProperty("updateuserid")
    private Integer updateUserId;

    private String email;

    private String phone;

    private Integer accountType;

    private String timeZone;

    private String timeZoneCity;

    private Integer timeZoneType;

    private Integer dataRight;

    private String heliosSingleDownloadAmount;

    private String helioDayDownloadAmount;

    private String robotaiSingleDownloadAmount;

    private String robotaiHelioDayDownloadAmount;

    private Integer businessUnit;

    private String authBusinessUnits;

    private Integer firstLogin;

    private String language;
}
