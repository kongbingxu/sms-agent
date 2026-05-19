package com.br.sms.agentweb.exception;

/**
 * 用户回复业务异常（如会话不存在），用于返回 400 给短信引擎
 *
 * @author Generated
 */
public class UserReplyBusinessException extends RuntimeException {

    public UserReplyBusinessException(String message) {
        super(message);
    }
}
