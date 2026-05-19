package com.br.sms.agentweb.config;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.exception.UserReplyBusinessException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常处理器（返回 ApiResult 统一格式）
 *
 * @author Generated
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String REPLY_API_PREFIX = "/api/sms/reply/";

    @Autowired(required = false)
    private AlarmApiClient alarmClient;

    /**
     * 参数校验异常 → PARAM_ERROR（前端接口）或 400（短信引擎回调接口）
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Object handleValidationException(Exception e, HttpServletRequest request) {
        String message = "参数校验失败";
        if (e instanceof MethodArgumentNotValidException) {
            MethodArgumentNotValidException ex = (MethodArgumentNotValidException) e;
            message = ex.getBindingResult().getFieldErrors().stream()
                    .map(FieldError::getDefaultMessage)
                    .collect(Collectors.joining(", "));
        } else if (e instanceof BindException) {
            BindException ex = (BindException) e;
            message = ex.getBindingResult().getFieldErrors().stream()
                    .map(FieldError::getDefaultMessage)
                    .collect(Collectors.joining(", "));
        }
        log.warn("参数校验失败: {}", message);
        if (isReplyApi(request)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("code", 400, "message", message));
        }
        return ApiResult.fail(ServiceResultEnum.PARAM_ERROR.getCode(), message);
    }

    /**
     * 用户回复业务异常（如会话不存在）→ 400，供短信引擎回调
     */
    @ExceptionHandler(UserReplyBusinessException.class)
    public ResponseEntity<Map<String, Object>> handleUserReplyBusinessException(UserReplyBusinessException e) {
        log.warn("用户回复业务异常: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("code", 400, "message", e.getMessage()));
    }

    /**
     * 业务异常 → FAIL，返回异常信息给前端
     */
    @ExceptionHandler(BusinessException.class)
    public ApiResult<?> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
    }

    /**
     * 运行时异常 → INTERNAL_SERVER_ERROR
     */
    @ExceptionHandler(RuntimeException.class)
    public ApiResult<?> handleRuntimeException(RuntimeException e) {
        AlarmApiClient.logErrorAndAlarm(log, alarmClient, "运行时异常", "全局未捕获异常",
                AlarmSendCodeEnum.GLOBAL_EXCEPTION.getCode(), e);
        return ApiResult.fail(ServiceResultEnum.INTERNAL_SERVER_ERROR.getCode(), e.getMessage());
    }

    /**
     * 其他异常 → INTERNAL_SERVER_ERROR
     */
    @ExceptionHandler(Exception.class)
    public ApiResult<?> handleException(Exception e) {
        AlarmApiClient.logErrorAndAlarm(log, alarmClient, "系统异常", "全局未捕获异常",
                AlarmSendCodeEnum.GLOBAL_EXCEPTION.getCode(), e);
        return ApiResult.fail(ServiceResultEnum.INTERNAL_SERVER_ERROR.getCode(),
                ServiceResultEnum.INTERNAL_SERVER_ERROR.getMessage());
    }

    private boolean isReplyApi(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null && uri.contains(REPLY_API_PREFIX);
    }
}
