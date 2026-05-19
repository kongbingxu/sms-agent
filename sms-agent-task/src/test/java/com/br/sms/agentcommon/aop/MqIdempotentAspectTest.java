package com.br.sms.agentcommon.aop;

import com.br.sms.agentcommon.entity.SmsMqIdempotent;
import com.br.sms.agentcommon.mq.MqIdempotentContext;
import com.br.sms.agentcommon.service.MqIdempotentService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link MqIdempotentAspect} 单元测试
 */
@ExtendWith(MockitoExtension.class)
class MqIdempotentAspectTest {

    @Mock
    private MqIdempotentService mqIdempotentService;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @AfterEach
    void tearDown() {
        MqIdempotentContext.clear();
    }

    @Test
    @DisplayName("extractIdempotentKey：JSON idempotentKey / messageId / 纯数字")
    void extractIdempotentKey_variants() {
        assertThat(MqIdempotentAspect.extractIdempotentKey("{\"idempotentKey\":5}", "idempotentKey")).isEqualTo(5L);
        assertThat(MqIdempotentAspect.extractIdempotentKey("{\"messageId\":9}", "idempotentKey")).isEqualTo(9L);
        assertThat(MqIdempotentAspect.extractIdempotentKey(" 42 ", "idempotentKey")).isEqualTo(42L);
    }

    @Test
    @DisplayName("首参非 String 时抛 IllegalStateException")
    void around_nonStringFirstArg() throws Throwable {
        MqIdempotentAspect aspect = new MqIdempotentAspect(mqIdempotentService);
        when(joinPoint.getArgs()).thenReturn(new Object[]{123L});

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                aspect.aroundMqIdempotent(joinPoint, Holder.class.getMethod("m", String.class).getAnnotation(MqIdempotent.class)))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(mqIdempotentService);
    }

    @Test
    @DisplayName("已完成后短路，不调用 proceed")
    void around_alreadyFinished() throws Throwable {
        MqIdempotentAspect aspect = new MqIdempotentAspect(mqIdempotentService);
        MqIdempotentContext.setTag("user_reply");
        String body = "{\"idempotentKey\":7,\"messageId\":7}";
        when(joinPoint.getArgs()).thenReturn(new Object[]{body});
        when(mqIdempotentService.insertIfAbsent(any(SmsMqIdempotent.class))).thenReturn(false);
        SmsMqIdempotent existing = new SmsMqIdempotent();
        existing.setId(99L);
        existing.setIsFinished(1);
        when(mqIdempotentService.findByIdempotentKey(7L)).thenReturn(existing);

        Object r = aspect.aroundMqIdempotent(joinPoint, Holder.class.getMethod("m", String.class).getAnnotation(MqIdempotent.class));

        assertThat(r).isNull();
        verify(joinPoint, never()).proceed();
        verify(mqIdempotentService, never()).markFinished(any(), any());
    }

    @Test
    @DisplayName("首次插入成功后 proceed 并 markFinished")
    void around_insertThenFinish() throws Throwable {
        MqIdempotentAspect aspect = new MqIdempotentAspect(mqIdempotentService);
        MqIdempotentContext.setTag("user_reply");
        MqIdempotentContext.setApiCode("3700001");
        String body = "{\"idempotentKey\":8,\"messageId\":8}";
        when(joinPoint.getArgs()).thenReturn(new Object[]{body});
        when(mqIdempotentService.insertIfAbsent(any(SmsMqIdempotent.class))).thenAnswer(inv -> {
            SmsMqIdempotent row = inv.getArgument(0, SmsMqIdempotent.class);
            row.setId(11L);
            return true;
        });
        when(joinPoint.proceed()).thenReturn(null);

        aspect.aroundMqIdempotent(joinPoint, Holder.class.getMethod("m", String.class).getAnnotation(MqIdempotent.class));

        verify(joinPoint).proceed();
        verify(mqIdempotentService).markFinished(eq(11L), eq("3700001"));
    }

    public static class Holder {
        @MqIdempotent
        public void m(String s) {
        }
    }
}
