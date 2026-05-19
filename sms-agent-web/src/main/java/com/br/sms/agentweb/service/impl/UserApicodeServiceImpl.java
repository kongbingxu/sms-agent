package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.br.sms.agentcommon.context.ThreadContextInfo;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import com.br.sms.agentcommon.entity.SmsUserApicode;
import com.br.sms.agentcommon.mapper.SmsUserApicodeMapper;
import com.br.sms.agentweb.dto.UserApicodeSaveDTO;
import com.br.sms.agentweb.dto.UserApicodeVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.service.UserApicodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户与商户 apicode 关系
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserApicodeServiceImpl implements UserApicodeService {

    private final SmsUserApicodeMapper smsUserApicodeMapper;

    @Override
    public UserApicodeVO getByUserId(Long userId) {
        if (userId == null) {
            throw new BusinessException("用户ID不能为空");
        }
        SmsUserApicode row = selectOneActiveByUserId(userId);
        return row == null ? null : toVo(row);
    }

    @Override
    public UserApicodeVO saveOrUpdate(UserApicodeSaveDTO dto) {
        if (dto.getUserId() == null) {
            throw new BusinessException("用户ID不能为空");
        }
        String apiCode = dto.getApiCode();
        String operator = resolveOperatorEn();
        return doSaveOrUpdate(dto.getUserId(), apiCode, operator);
    }

    private UserApicodeVO doSaveOrUpdate(Long userId, String apiCode, String operator) {
        SmsUserApicode any = selectOneActiveByUserId(userId);
        if (any == null) {
            return insertNew(userId, apiCode, operator);
        }
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<SmsUserApicode> uw = new LambdaUpdateWrapper<>();
        uw.eq(SmsUserApicode::getId, any.getId())
                .set(SmsUserApicode::getApiCode, apiCode)
                .set(SmsUserApicode::getUpdateEn, operator)
                .set(SmsUserApicode::getUpdateTime, now);
        smsUserApicodeMapper.update(null, uw);
        SmsUserApicode refreshed = smsUserApicodeMapper.selectById(any.getId());
        return refreshed == null ? toVo(any) : toVo(refreshed);
    }

    private UserApicodeVO insertNew(Long userId, String apiCode, String operator) {
        SmsUserApicode entity = new SmsUserApicode();
        entity.setUserId(userId);
        entity.setApiCode(apiCode);
        entity.setCreateEn(operator);
        entity.setUpdateEn(operator);
        entity.setIsDelete(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        try {
            smsUserApicodeMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("保存失败，请刷新后重试");
        }
        return toVo(entity);
    }

    private SmsUserApicode selectOneActiveByUserId(Long userId) {
        LambdaQueryWrapper<SmsUserApicode> w = new LambdaQueryWrapper<>();
        w.eq(SmsUserApicode::getUserId, userId)
                .orderByDesc(SmsUserApicode::getId)
                .last("LIMIT 1");
        List<SmsUserApicode> list = smsUserApicodeMapper.selectList(w);
        return list.isEmpty() ? null : list.get(0);
    }

    private static String resolveOperatorEn() {
        SmsAgentUserDetail u = ThreadContextInfo.getUser();
        if (u == null || !StringUtils.hasText(u.getUserName())) {
            return null;
        }
        return u.getUserName();
    }

    private static UserApicodeVO toVo(SmsUserApicode e) {
        UserApicodeVO vo = new UserApicodeVO();
        BeanUtils.copyProperties(e, vo);
        return vo;
    }
}
