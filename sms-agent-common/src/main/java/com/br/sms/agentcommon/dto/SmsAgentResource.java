package com.br.sms.agentcommon.dto;

import lombok.Data;

import java.util.Date;

/**
 * 资源信息（SMS Agent / 用户中心）
 *
 * @author Generated
 */
@Data
public class SmsAgentResource {

    private Integer id;

    /**
     * 资源图标
     */
    private String icon;

    /**
     * 资源名字
     */
    private String name;

    /**
     * 权限
     */
    private String authority;

    /**
     * 资源路径
     */
    private String url;

    /**
     * 资源类型（1:一级菜单，2:二级菜单，3:三级菜单，4:按钮）
     */
    private Integer type;

    /**
     * 父资源ID
     */
    private Integer parentId;

    /**
     * 资源顺序
     */
    private Integer sort;

    /**
     * 是否删除 1未被删除 0已删除
     */
    private Integer status;

    /**
     * 资源英文名
     */
    private String englishName;

    /**
     * 资源类型（1:菜单，2、页面，3、按钮）
     */
    private Integer category;

    private Date createTime;

    private Date updateTime;
}
