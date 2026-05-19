package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuthBusiness;
import com.br.sms.agentweb.dto.CaseImportDTO;
import com.br.sms.agentweb.dto.CaseListQueryDTO;
import com.br.sms.agentweb.dto.CaseListVO;
import com.br.sms.agentweb.dto.CaseVariablesVO;
import com.br.sms.agentweb.dto.SmsTaskCreateDTO;
import com.br.sms.agentweb.dto.SmsTaskQueryDTO;
import com.br.sms.agentweb.dto.SmsTaskStatisticsVO;
import com.br.sms.agentweb.dto.SmsTaskVO;
import com.br.sms.agentweb.service.SmsTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 短信任务控制器
 *
 * @author Generated
 */
@Tag(name = "短信任务", description = "任务的创建、查询、案件导入、统计、终止会话等")
@RestController
@RequestMapping("/api/v1/sms-tasks")
@RequiredArgsConstructor
public class SmsTaskController {

    private final SmsTaskService smsTaskService;

    /**
     * 查询任务列表
     */
    @Operation(summary = "查询任务列表", description = "分页查询短信任务列表")
    @GetMapping
    @AddDataAuthBusiness
    public ApiResult<PageResult<SmsTaskVO>> list(SmsTaskQueryDTO queryDTO) {
        PageResult<SmsTaskVO> result = smsTaskService.list(queryDTO);
        return ApiResult.success(result);
    }

    /**
     * 下载案件批量导入名单模板（按任务：根据 taskId → 策略 → agent_config_id → 模板绑定 → 模板 body 解析 ${xxx} 变量，生成表头为 案件编号、手机号、变量列 的 Excel）
     */
    @Operation(summary = "下载案件导入模板", description = "按任务生成 Excel 模板，表头为案件编号、手机号及模板变量列")
    @GetMapping("/import-template")
    public void downloadImportTemplate(@RequestParam("taskId") Long taskId, HttpServletResponse response) throws IOException {
        List<String> headers = smsTaskService.getImportTemplateVariableNames(taskId);
        String filename = URLEncoder.encode("案件导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + filename);
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("案件导入");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                headerRow.createCell(i).setCellValue(headers.get(i));
            }
            workbook.write(response.getOutputStream());
        }
    }

    /**
     * 查询任务详情
     */
    @Operation(summary = "查询任务详情", description = "根据任务ID查询任务详情")
    @GetMapping("/{taskId}")
    public ApiResult<SmsTaskVO> getById(@PathVariable("taskId") Long taskId) {
        SmsTaskVO vo = smsTaskService.getById(taskId);
        return ApiResult.success(vo);
    }

    /**
     * 查询任务实时状态统计
     */
    @Operation(summary = "查询任务统计", description = "查询任务实时状态统计")
    @GetMapping("/{taskId}/statistics")
    public ApiResult<SmsTaskStatisticsVO> getStatistics(@PathVariable("taskId") Long taskId) {
        SmsTaskStatisticsVO vo = smsTaskService.getTaskStatistics(taskId);
        return ApiResult.success(vo);
    }

    /**
     * 查询案件管理列表（按任务维度，支持联系电话、案件编号、案件状态筛选，分页；联系电话脱敏返回）
     */
    @Operation(summary = "查询案件列表", description = "按任务分页查询案件，支持联系电话、案件编号、案件状态筛选，联系电话脱敏")
    @GetMapping("/{taskId}/cases")
    @AddDataAuthBusiness
    public ApiResult<PageResult<CaseListVO>> listCases(@PathVariable("taskId") Long taskId, CaseListQueryDTO queryDTO) {
        PageResult<CaseListVO> result = smsTaskService.listCases(taskId, queryDTO);
        return ApiResult.success(result);
    }

    /**
     * 创建任务
     */
    @Operation(summary = "创建任务", description = "新建短信任务")
    @PostMapping
    public ApiResult<SmsTaskVO> create(@Valid @RequestBody SmsTaskCreateDTO createDTO) {
        SmsTaskVO vo = smsTaskService.create(createDTO);
        return ApiResult.success(vo);
    }

    /**
     * 修改任务
     */
    @Operation(summary = "修改任务", description = "根据任务ID更新任务信息")
    @PutMapping("/{taskId}")
    public ApiResult<SmsTaskVO> update(@PathVariable("taskId") Long taskId, @Valid @RequestBody SmsTaskCreateDTO updateDTO) {
        SmsTaskVO vo = smsTaskService.update(taskId, updateDTO);
        return ApiResult.success(vo);
    }

    /**
     * 删除任务
     */
    @Operation(summary = "删除任务", description = "根据任务ID删除任务")
    @DeleteMapping("/{taskId}")
    public ApiResult<Void> delete(@PathVariable("taskId") Long taskId) {
        smsTaskService.delete(taskId);
        return ApiResult.success();
    }

    /**
     * 复制任务
     */
    @Operation(summary = "复制任务", description = "根据任务ID复制任务")
    @PostMapping("/{taskId}/copy")
    public ApiResult<SmsTaskVO> copy(@PathVariable("taskId") Long taskId) {
        SmsTaskVO vo = smsTaskService.copy(taskId);
        return ApiResult.success(vo);
    }

    /**
     * 结束任务
     */
    @Operation(summary = "结束任务", description = "根据任务ID结束任务")
    @PostMapping("/{taskId}/end")
    public ApiResult<Void> end(@PathVariable("taskId") Long taskId) {
        smsTaskService.end(taskId);
        return ApiResult.success();
    }

    /**
     * 导入单个案件
     */
    @Operation(summary = "导入单个案件", description = "按任务导入单个案件")
    @PostMapping("/{taskId}/cases")
    public ApiResult<Void> importCase(@PathVariable("taskId") Long taskId, @Valid @RequestBody CaseImportDTO importDTO) {
        importDTO.setTaskId(taskId);
        smsTaskService.importCase(importDTO);
        return ApiResult.success();
    }

    /**
     * 批量导入案件
     */
    @Operation(summary = "批量导入案件", description = "按任务通过 Excel 批量导入案件")
    @PostMapping("/{taskId}/cases/batch")
    public ApiResult<Void> batchImportCases(@PathVariable("taskId") Long taskId, @RequestParam("apiCode") String apiCode, @RequestParam("encrypt") String encrypt, @RequestParam("file") MultipartFile file) {
        smsTaskService.batchImportCases(taskId, apiCode, encrypt, file);
        return ApiResult.success();
    }

    /**
     * 终止会话（将案件状态置为已结案），入参为任务ID与案件ID
     */
    @Operation(summary = "终止会话", description = "将案件状态置为已结案，入参为任务ID与案件ID")
    @PostMapping("/{taskId}/cases/{caseId}/terminate")
    public ApiResult<Void> terminateCase(@PathVariable("taskId") Long taskId, @PathVariable("caseId") Long caseId) {
        smsTaskService.terminateCase(taskId, caseId);
        return ApiResult.success();
    }

    /**
     * 案件变量查看（只读，返回案件变量），入参为任务ID与案件ID
     */
    @Operation(summary = "案件变量查看", description = "根据任务ID与案件ID查询案件变量（只读）")
    @GetMapping("/{taskId}/cases/{caseId}/case-variables")
    public ApiResult<CaseVariablesVO> getCaseVariables(@PathVariable("taskId") Long taskId, @PathVariable("caseId") Long caseId) {
        return ApiResult.success(smsTaskService.getCaseVariables(taskId, caseId));
    }
}
