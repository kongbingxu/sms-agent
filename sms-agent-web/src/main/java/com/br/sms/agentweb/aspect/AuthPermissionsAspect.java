package com.br.sms.agentweb.aspect;

import com.br.sms.agentcommon.cipher.CipherStringUtils;
import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.context.ThreadApicodeInfo;
import com.br.sms.agentcommon.context.ThreadContextInfo;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

/**
 * 数据权限切面：在标记了 AddDataAuthBusiness 的方法执行前按当前用户角色设置 apiCode，执行后（含校验抛错路径）清理 ThreadLocal
 *
 * @author Generated
 */
@Aspect
@Component
public class AuthPermissionsAspect {

    /**
     * 方法
     */
    @Pointcut("@annotation(com.br.sms.agentcommon.mysqlInterceptor.AddDataAuthBusiness)")
    public void pointCut() {
    }

    /**
     * 环绕：权限校验与 setData 在 proceed 前；removeData 放在 finally
     */
    @Around("pointCut()")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        try {
            SmsAgentUserDetail user = ThreadContextInfo.getUser();
            if (CipherStringUtils.isBlank(user.getApiCode())) {
                return ApiResult.success();
            }
            ThreadApicodeInfo.setData(user.getApiCode());
            return pjp.proceed();
        } finally {
            ThreadApicodeInfo.removeData();
        }
    }
}
