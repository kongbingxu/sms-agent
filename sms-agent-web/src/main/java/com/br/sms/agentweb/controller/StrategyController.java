package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuthBusiness;
import com.br.sms.agentweb.dto.MerchantVO;
import com.br.sms.agentweb.dto.StrategyCreateDTO;
import com.br.sms.agentweb.dto.StrategyQueryDTO;
import com.br.sms.agentweb.dto.StrategyVO;
import com.br.sms.agentweb.service.MerchantService;
import com.br.sms.agentweb.service.StrategyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 策略配置控制器
 *
 * @author Generated
 */
@Tag(name = "策略配置", description = "策略的创建、查询、商户列表、源策略选项、策略编号生成")
@RestController
@RequestMapping("/api/v1/strategies")
@RequiredArgsConstructor
public class StrategyController {

    private final StrategyService strategyService;
    private final MerchantService merchantService;

    /**
     * 查询商户列表，仅返回未删除记录；支持按 apicodes 权限过滤（新建策略「商户名称」下拉等）
     *
     * @param apicodes 可选，当前用户有权限的 api_code 集合；传则只返回该集合内商户，不传则返回全部
     */
    @Operation(summary = "查询商户列表", description = "未删除商户列表，用于全部商户下拉、新建策略商户名称下拉；可选 apicodes 做权限隔离")
    @GetMapping("/merchants")
    @AddDataAuthBusiness
    public ApiResult<List<MerchantVO>> listMerchants(
            @RequestParam(value = "apicodes", required = false) List<String> apicodes) {
        List<MerchantVO> list = merchantService.list(apicodes);
        return ApiResult.success(list);
    }

    /**
     * 查询策略列表
     */
    @Operation(summary = "查询策略列表", description = "分页查询策略列表，支持筛选")
    @GetMapping
    @AddDataAuthBusiness
    public ApiResult<PageResult<StrategyVO>> list(StrategyQueryDTO queryDTO) {
        PageResult<StrategyVO> result = strategyService.list(queryDTO);
        return ApiResult.success(result);
    }

    /**
     * 查询源策略选项：同商户(api_code)且有效(is_effective=1)，供「复制已有策略」下拉使用
     */
    @Operation(summary = "查询源策略选项", description = "同商户(api_code)且有效(is_effective=1)的策略列表，供复制已有策略下拉使用")
    @GetMapping("/source-options")
    public ApiResult<List<StrategyVO>> listSourceOptions(@RequestParam(value = "apiCode", required = false) String apiCode) {
        if (!StringUtils.hasText(apiCode)) {
            return ApiResult.fail(ServiceResultEnum.PARAM_ERROR.getCode(), "apiCode不能为空");
        }
        List<StrategyVO> list = strategyService.listSourceOptions(apiCode);
        return ApiResult.success(list);
    }

    /**
     * 不分页查询有效策略列表，供「新建任务」短信交互策略下拉等使用；支持 apicodes 权限过滤
     */
    @Operation(summary = "查询有效策略选项", description = "不分页返回 is_effective=1 的策略列表，供新建任务策略下拉等；可选 apicodes/apiCode 筛选")
    @GetMapping("/effective-options")
    @AddDataAuthBusiness
    public ApiResult<List<StrategyVO>> listEffectiveOptions(
            @RequestParam(value = "apicodes", required = false) List<String> apicodes,
            @RequestParam(value = "apiCode", required = false) String apiCode) {
        List<StrategyVO> list = strategyService.listEffectiveOptions(apicodes, apiCode);
        return ApiResult.success(list);
    }

    /**
     * 生成策略编号，供前端新建策略时先获取再上送保存。格式：SmsStrategy + yyyyMMddHHmmss + 4位随机数字（如 SmsStrategy202602261435223333）
     */
    @Operation(summary = "生成策略编号", description = "生成策略编号，格式 SmsStrategy+yyyyMMddHHmmss+4位随机数，供前端新建策略时使用")
    @GetMapping("/strategy-code")
    public ApiResult<String> generateStrategyCode() {
        String code = strategyService.generateStrategyCode();
        return ApiResult.success(code, "操作成功");
    }

    /**
     * 查询策略详情
     */
    @Operation(summary = "查询策略详情", description = "根据策略编号查询策略详情")
    @GetMapping("/{strategyCode}")
    public ApiResult<StrategyVO> getByStrategyCode(@PathVariable("strategyCode") String strategyCode) {
        StrategyVO vo = strategyService.getByStrategyCode(strategyCode);
        if (vo == null) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), "策略不存在");
        }
        return ApiResult.success(vo);
    }

    /**
     * 创建策略
     */
    @Operation(summary = "创建策略", description = "新建策略并返回策略信息")
    @PostMapping
    public ApiResult<StrategyVO> create(@Valid @RequestBody StrategyCreateDTO createDTO) {
        try {
            StrategyVO vo = strategyService.create(createDTO);
            return ApiResult.success(vo);
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
        }
    }
}
