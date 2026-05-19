package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentweb.dto.UserApicodeSaveDTO;
import com.br.sms.agentweb.dto.UserApicodeVO;
import com.br.sms.agentweb.service.UserApicodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户与商户 apicode 绑定
 *
 * @author Generated
 */
@Tag(name = "用户与商户apicode", description = "按用户查询/保存 apicode 绑定关系")
@RestController
@RequestMapping("/api/v1/user-apicode")
@RequiredArgsConstructor
public class UserApicodeController {

    private final UserApicodeService userApicodeService;

    /**
     * 按用户 ID 查询未删除绑定；无数据时 data 为 null
     */
    @Operation(summary = "查询用户 apicode 绑定", description = "Query: userId（必填）")
    @GetMapping
    public ApiResult<UserApicodeVO> getByUserId(@RequestParam Long userId) {
        UserApicodeVO vo = userApicodeService.getByUserId(userId);
        return ApiResult.success(vo);
    }

    /**
     * 保存绑定：无则插入，有则更新 apicode
     */
    @Operation(summary = "保存用户 apicode 绑定", description = "Body: userId、apiCode 必填；extend 可选")
    @PutMapping
    public ApiResult<UserApicodeVO> save(@Valid @RequestBody UserApicodeSaveDTO dto) {
        UserApicodeVO vo = userApicodeService.saveOrUpdate(dto);
        return ApiResult.success(vo);
    }
}
