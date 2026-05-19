package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.MerchantConfigVO;
import com.br.sms.agentweb.dto.MerchantCreateDTO;
import com.br.sms.agentweb.dto.MerchantListQueryDTO;
import com.br.sms.agentweb.dto.MerchantUpdateDTO;
import com.br.sms.agentweb.service.MerchantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 商户管理控制器
 *
 * @author Generated
 */
@Tag(name = "商户管理", description = "商户配置的列表、新建、查询、更新")
@RestController
@RequestMapping("/api/v1/merchants")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService merchantService;

    /**
     * 商户配置列表分页（未删除），用于商户管理列表，含 id、apiCode、cid、merchantName；Query: current、size
     */
    @Operation(summary = "商户配置列表", description = "分页查询未删除的商户配置，含 id、apiCode、cid、merchantName")
    @GetMapping
    public ApiResult<PageResult<MerchantConfigVO>> list(MerchantListQueryDTO queryDTO) {
        PageResult<MerchantConfigVO> result = merchantService.listConfig(queryDTO);
        return ApiResult.success(result);
    }

    /**
     * 新建商户
     */
    @Operation(summary = "新建商户", description = "创建新商户")
    @PostMapping
    public ApiResult<MerchantConfigVO> create(@Valid @RequestBody MerchantCreateDTO createDTO) {
        MerchantConfigVO vo = merchantService.create(createDTO);
        return ApiResult.success(vo);
    }

    /**
     * 查询单条商户（供编辑弹窗展示）
     */
    @Operation(summary = "查询商户详情", description = "根据ID查询单条商户，供编辑弹窗展示")
    @GetMapping("/{id}")
    public ApiResult<MerchantConfigVO> getById(@PathVariable Long id) {
        MerchantConfigVO vo = merchantService.getById(id);
        return ApiResult.success(vo);
    }

    /**
     * 更新商户（仅更新商户名称）
     */
    @Operation(summary = "更新商户", description = "根据ID更新商户，仅更新商户名称")
    @PutMapping("/{id}")
    public ApiResult<Void> update(@PathVariable Long id, @Valid @RequestBody MerchantUpdateDTO updateDTO) {
        merchantService.update(id, updateDTO);
        return ApiResult.success();
    }
}
