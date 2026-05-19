package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.UserApicodeSaveDTO;
import com.br.sms.agentweb.dto.UserApicodeVO;

/**
 * 用户与商户 apicode 关系
 *
 * @author Generated
 */
public interface UserApicodeService {

    /**
     * 按用户 ID 查询未删除绑定；无则返回 null
     */
    UserApicodeVO getByUserId(Long userId);

    /**
     * 无则插入，有则更新 apicode；已逻辑删除行则复活并更新
     */
    UserApicodeVO saveOrUpdate(UserApicodeSaveDTO dto);
}
