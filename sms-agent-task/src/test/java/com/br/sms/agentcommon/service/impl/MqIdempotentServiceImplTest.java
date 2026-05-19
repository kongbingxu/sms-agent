package com.br.sms.agentcommon.service.impl;

import com.br.sms.agentcommon.entity.SmsMqIdempotent;
import com.br.sms.agentcommon.mapper.SmsMqIdempotentMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link MqIdempotentServiceImpl} 单元测试
 */
@ExtendWith(MockitoExtension.class)
class MqIdempotentServiceImplTest {

    @Mock
    private SmsMqIdempotentMapper smsMqIdempotentMapper;

    @InjectMocks
    private MqIdempotentServiceImpl mqIdempotentService;

    @Test
    @DisplayName("insertIfAbsent：首次插入成功返回 true")
    void insertIfAbsent_firstSuccess() {
        SmsMqIdempotent row = new SmsMqIdempotent();
        row.setIdempotentKey(100L);
        when(smsMqIdempotentMapper.insert(any(SmsMqIdempotent.class))).thenAnswer(inv -> {
            SmsMqIdempotent r = inv.getArgument(0, SmsMqIdempotent.class);
            r.setId(1L);
            return 1;
        });

        assertThat(mqIdempotentService.insertIfAbsent(row)).isTrue();
        verify(smsMqIdempotentMapper).insert(row);
    }

    @Test
    @DisplayName("insertIfAbsent：唯一键冲突返回 false")
    void insertIfAbsent_duplicate() {
        SmsMqIdempotent row = new SmsMqIdempotent();
        row.setIdempotentKey(100L);
        when(smsMqIdempotentMapper.insert(any(SmsMqIdempotent.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThat(mqIdempotentService.insertIfAbsent(row)).isFalse();
    }

    @Test
    @DisplayName("findByIdempotentKey：id 为空返回 null")
    void findByIdempotentKey_nullKey() {
        assertThat(mqIdempotentService.findByIdempotentKey(null)).isNull();
        verifyNoInteractions(smsMqIdempotentMapper);
    }

    @Test
    @DisplayName("markFinished：id 为空仅打日志不更新")
    void markFinished_nullId() {
        mqIdempotentService.markFinished(null, "x");
        verify(smsMqIdempotentMapper, never()).update(any(), any());
    }
}
