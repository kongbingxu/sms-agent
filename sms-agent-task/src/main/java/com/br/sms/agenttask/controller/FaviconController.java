package com.br.sms.agenttask.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 浏览器默认请求 /favicon.ico 时避免 404 日志噪音
 */
@RestController
public class FaviconController {

    @GetMapping("/favicon.ico")
    public void favicon() {

    }
}
