package com.br.sms.agentcommon.dto;

import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 用户信息（SMS Agent / 用户中心）
 *
 * @author Generated
 */
@Data
public class SmsAgentUserInfo {

    private Integer id;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 密码
     */
    private String password;

    /**
     * 用户真实姓名
     */
    private String realName;

    /**
     * 描述
     */
    private String remark;

    /**
     * 是否被删除 1未删除 0已删除
     */
    private Integer status;

    /**
     * 0:启用 1：禁用
     */
    private Integer isDisable;

    private Integer createUserId;

    private Integer updateUserId;

    private String email;

    private String phone;

    private String apiCode;

    private Date createTime;

    private Date updateTime;

    private String roleIds;

    private List<Map<String, Object>> roles;

    private Integer passwordEditFlag;

    public SmsAgentUserInfo(SmsAgentUserInfo ucUser) {
        this.id = ucUser.getId();
        this.password = ucUser.getPassword();
        this.realName = ucUser.getRealName();
        this.phone = ucUser.getPhone();
        this.email = ucUser.getEmail();
        this.userName = ucUser.getUserName();
        this.remark = ucUser.getRemark();
        this.status = ucUser.getStatus();
        this.apiCode = ucUser.getApiCode();
    }
    public SmsAgentUserInfo() {

    }

}
