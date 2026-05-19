package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.br.sms.agentcommon.entity.SmsApiCodeConfig;
import com.br.sms.agentcommon.mapper.SmsApiCodeConfigMapper;
import com.br.sms.agentcommon.util.PageUtil;
import com.br.sms.agentweb.dto.MerchantConfigVO;
import com.br.sms.agentweb.dto.MerchantListQueryDTO;
import com.br.sms.agentweb.dto.MerchantCreateDTO;
import com.br.sms.agentweb.dto.MerchantUpdateDTO;
import com.br.sms.agentweb.dto.MerchantVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.service.MerchantService;
import com.br.sms.agentcommon.common.PageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 商户服务实现类
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantServiceImpl implements MerchantService {

    private final SmsApiCodeConfigMapper apiCodeConfigMapper;

    @Override
    public List<MerchantVO> list(List<String> apicodes) {
        List<SmsApiCodeConfig> list = apiCodeConfigMapper.selectMerchantList(apicodes);
        return list.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public PageResult<MerchantConfigVO> listConfig(MerchantListQueryDTO queryDTO) {
        LambdaQueryWrapper<SmsApiCodeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(SmsApiCodeConfig::getCreateTime);
        Page<SmsApiCodeConfig> page = PageUtil.createPage(queryDTO.getCurrent(), queryDTO.getSize());
        IPage<SmsApiCodeConfig> result = apiCodeConfigMapper.selectPage(page, wrapper);
        List<MerchantConfigVO> records = result.getRecords().stream()
                .map(this::convertToConfigVO)
                .collect(Collectors.toList());
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public MerchantConfigVO create(MerchantCreateDTO createDTO) {
        SmsApiCodeConfig entity = new SmsApiCodeConfig();
        entity.setApiCode(createDTO.getApiCode());
        entity.setCid(createDTO.getCid());
        entity.setMerchantName(createDTO.getMerchantName());
        try {
            apiCodeConfigMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            String msg = resolveDuplicateKeyMessage(e);
            throw new BusinessException(msg);
        }
        return convertToConfigVO(entity);
    }

    @Override
    public MerchantConfigVO getById(Long id) {
        SmsApiCodeConfig entity = apiCodeConfigMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("商户不存在");
        }
        return convertToConfigVO(entity);
    }

    @Override
    public void update(Long id, MerchantUpdateDTO updateDTO) {
        SmsApiCodeConfig entity = apiCodeConfigMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("商户不存在");
        }
        entity.setMerchantName(updateDTO.getMerchantName());
        try {
            apiCodeConfigMapper.updateById(entity);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("商户名称已存在，不能保存");
        }
    }

    /**
     * 根据唯一键冲突异常解析出是 api_code 还是 merchant_name 重复，返回前端提示文案
     */
    private String resolveDuplicateKeyMessage(DuplicateKeyException e) {
        String fullMsg = e.getMessage();
        if (e.getCause() != null && e.getCause().getMessage() != null) {
            fullMsg = e.getCause().getMessage();
        }
        if (fullMsg != null) {
            if (fullMsg.contains("idx_api_code")) {
                return "商户ID(api_code)已存在，不能保存";
            }
            if (fullMsg.contains("uk_merchant_name")) {
                return "商户名称已存在，不能保存";
            }
        }
        return "商户ID或商户名称已存在，不能保存";
    }

    private MerchantVO convertToVO(SmsApiCodeConfig entity) {
        MerchantVO vo = new MerchantVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private MerchantConfigVO convertToConfigVO(SmsApiCodeConfig entity) {
        MerchantConfigVO vo = new MerchantConfigVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
