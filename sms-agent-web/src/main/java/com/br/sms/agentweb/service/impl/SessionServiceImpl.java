package com.br.sms.agentweb.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.dto.SessionInteractionRoundDTO;
import com.br.sms.agentcommon.dto.SmsDetailJoinDTO;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsCaseMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.util.PageUtil;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.PhoneUtil;
import com.br.sms.agentweb.dto.DecisionTraceVO;
import com.br.sms.agentweb.dto.MessageVO;
import com.br.sms.agentweb.dto.SessionDetailPageVO;
import com.br.sms.agentweb.dto.SmsDetailListQueryDTO;
import com.br.sms.agentweb.dto.SmsDetailListVO;
import com.br.sms.agentweb.dto.SessionVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.service.SessionService;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 会话服务实现类
 * 
 * @author Generated
 */
@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {

    private final SmsSessionMapper sessionMapper;
    private final SmsCaseMapper caseMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsTaskMapper taskMapper;
    private final SmsStrategyMapper strategyMapper;

    @Override
    public PageResult<SmsDetailListVO> listDetail(SmsDetailListQueryDTO queryDTO) {
        if (queryDTO == null) {
            queryDTO = new SmsDetailListQueryDTO();
        }
        if (queryDTO.getEndTime() != null) {
            queryDTO.setEndTime(queryDTO.getEndTime().plusDays(1).toLocalDate().atStartOfDay());
        }
        Page<SmsDetailJoinDTO> page =
                PageUtil.createPage(queryDTO.getCurrent(), queryDTO.getSize());
        IPage<SmsDetailJoinDTO> result = sessionMapper.selectSmsDetailPage(
                page,
                queryDTO.getApiCode(),
                queryDTO.getTaskId(),
                queryDTO.getTaskName(),
                queryDTO.getStrategyId(),
                queryDTO.getStrategyName(),
                queryDTO.getStartTime(),
                queryDTO.getEndTime(),
                queryDTO.getCaseNo(),
                queryDTO.getPhone(),
                queryDTO.getStatus(),
                queryDTO.getOperator(),
                queryDTO.getRegLocation(),
                queryDTO.getBlacklistType()
        );
        List<SmsDetailJoinDTO> records = result.getRecords();
        List<Long> sessionIds = records.stream()
                .map(SmsDetailJoinDTO::getSessionId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (!sessionIds.isEmpty()) {
            Map<Long, Integer> roundsMap = caseMapper.selectInteractionRoundsBySessionIds(sessionIds).stream()
                    .collect(Collectors.toMap(SessionInteractionRoundDTO::getSessionId,
                            dto -> dto.getInteractionRounds() == null ? 0 : dto.getInteractionRounds()));
            records.forEach(dto -> dto.setInteractionRounds(roundsMap.getOrDefault(dto.getSessionId(), 0)));
        }

        List<SmsDetailListVO> voList = records.stream()
                .map(this::detailJoinToVO)
                .collect(Collectors.toList());
        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public SessionDetailPageVO getById(Long sessionId) {
        SmsSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException("会话不存在");
        }
        SessionDetailPageVO pageVO = new SessionDetailPageVO();
        pageVO.setSession(convertToVO(session));
        LambdaQueryWrapper<SmsMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsMessage::getSessionId, sessionId).orderByAsc(SmsMessage::getCreateTime);
        List<SmsMessage> messages = messageMapper.selectList(wrapper);
        List<MessageVO> messageVOList = messages.stream().map(this::messageToVO).collect(Collectors.toList());
        pageVO.setMessages(messageVOList);
        return pageVO;
    }

    private MessageVO messageToVO(SmsMessage m) {
        if (m == null) {
            throw new BusinessException("短信消息不存在");
        }
        MessageVO vo = new MessageVO();
        BeanUtils.copyProperties(m, vo);
        return vo;
    }

    @Override
    public DecisionTraceVO getDecisionTrace(Long messageId) {
        SmsMessage message = messageMapper.selectById(messageId);
        if (message == null || message.getMessageType() == null
                || !MessageTypeEnum.SEND.getCode().equals(message.getMessageType())) {
            throw new BusinessException("消息不存在或非系统消息");
        }
        DecisionTraceVO vo = new DecisionTraceVO();
        vo.setTraceId(message.getId() != null ? String.valueOf(message.getId()) : null);
        if (StringUtils.hasText(message.getLlmThought())) {
            JSONObject jsonObject = JSON.parseObject(message.getLlmThought());
            if (jsonObject != null) {
                if (jsonObject.get("thought") != null) {
                    vo.setThought(String.valueOf(jsonObject.get("thought")));
                }
                if (jsonObject.get("confidence") != null) {
                    vo.setConfidence(String.valueOf(jsonObject.get("confidence")));
                }
                if (jsonObject.get("variables") != null) {
                    vo.setVariables(String.valueOf(jsonObject.get("variables")));
                }
                if (jsonObject.get("selected_template") != null) {
                    vo.setTemplateCode(String.valueOf(jsonObject.get("selected_template")));
                }
            }
        }
        Long taskId = message.getTaskId();
        if (taskId != null) {
            SmsTask task = taskMapper.selectById(taskId);
            if (task != null && task.getStrategyId() != null) {
                SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
                if (strategy != null) {
                    vo.setStrategyCode(strategy.getStrategyCode());
                    vo.setStrategyName(strategy.getStrategyName());
                }
            }
        }
        return vo;
    }

    /**
     * 转换为SessionVO
     */
    private SessionVO convertToVO(SmsSession session) {
        if (session == null) {
            throw new BusinessException("会话不存在");
        }
        SessionVO vo = new SessionVO();
        BeanUtils.copyProperties(session, vo);
        return vo;
    }

    /**
     * 明细分页联表 DTO 转列表 VO：脱敏、Date 转 LocalDateTime、callBack 转 smsCallback
     */
    private SmsDetailListVO detailJoinToVO(SmsDetailJoinDTO dto) {
        SmsDetailListVO vo = new SmsDetailListVO();
        vo.setApiCode(dto.getApiCode());
        vo.setTaskName(dto.getTaskName());
        vo.setCaseNo(dto.getCaseNo());
        vo.setPhoneMasked(maskPhone(PhoneUtil.getDecryptedPhone(dto.getPhone(), dto.getEncrypt())));
        vo.setEncrypt(dto.getEncrypt());
        vo.setStrategyName(dto.getStrategyName());
        vo.setStatus(dto.getStatus());
        vo.setTaskStatus(dto.getTaskStatus());
        vo.setInteractionRounds(dto.getInteractionRounds() != null ? dto.getInteractionRounds() : 0);
        vo.setSmsCallback(dto.getCallBack());
        vo.setSessionSummary(dto.getSummary());
        vo.setExtractInfo(dto.getExtract());
        vo.setFirstReachTime(toLocalDateTime(dto.getFirstReachTime()));
        vo.setLastInteractionTime(toLocalDateTime(dto.getLastInteractionTime()));
        vo.setOperator(dto.getTelOpt());
        vo.setRegLocation(dto.getRegLocation());
        vo.setBlacklistType(dto.getBlacklistType());
        vo.setSessionId(dto.getSessionId());
        vo.setCaseId(dto.getCaseId());
        return vo;
    }

    private static LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isEmpty()) {
            return "";
        }
        int len = phone.length();
        if (len >= 7) {
            return phone.substring(0, 3) + "****" + phone.substring(len - 4);
        }
        return "***";
    }
}
