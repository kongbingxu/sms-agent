package com.br.sms.agentcommon.util;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.br.sms.agentcommon.common.PageResult;

/**
 * 分页工具类
 * 
 * @author Generated
 */
public class PageUtil {

    /**
     * 创建MyBatis Plus分页对象
     */
    public static <T> Page<T> createPage(Long current, Long size) {
        if (current == null || current < 1) {
            current = 1L;
        }
        if (size == null || size < 1) {
            size = 10L;
        }
        return new Page<>(current, size);
    }

    /**
     * 转换MyBatis Plus分页结果为PageResult
     */
    public static <T> PageResult<T> convert(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}
