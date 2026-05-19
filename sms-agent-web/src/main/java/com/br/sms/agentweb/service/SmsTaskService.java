package com.br.sms.agentweb.service;

import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.CaseImportDTO;
import com.br.sms.agentweb.dto.CaseListQueryDTO;
import com.br.sms.agentweb.dto.CaseListVO;
import com.br.sms.agentweb.dto.SmsTaskCreateDTO;
import com.br.sms.agentweb.dto.SmsTaskQueryDTO;
import com.br.sms.agentweb.dto.SmsTaskStatisticsVO;
import com.br.sms.agentweb.dto.CaseVariablesVO;
import com.br.sms.agentweb.dto.SmsTaskVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 短信任务服务接口
 * 
 * @author Generated
 */
public interface SmsTaskService {

    /**
     * 查询任务列表
     */
    PageResult<SmsTaskVO> list(SmsTaskQueryDTO queryDTO);

    /**
     * 查询任务详情
     */
    SmsTaskVO getById(Long taskId);

    /**
     * 创建任务
     */
    SmsTaskVO create(SmsTaskCreateDTO createDTO);

    /**
     * 修改任务
     */
    SmsTaskVO update(Long taskId, SmsTaskCreateDTO updateDTO);

    /**
     * 删除任务
     */
    void delete(Long taskId);

    /**
     * 复制任务
     */
    SmsTaskVO copy(Long taskId);

    /**
     * 结束任务
     */
    void end(Long taskId);

    /**
     * 导入单个案件
     */
    void importCase(CaseImportDTO importDTO);

    /**
     * 批量导入案件
     */
    void batchImportCases(Long taskId, String apiCode, String encrypt, MultipartFile file);

    /**
     * 实时状态统计
     */
    SmsTaskStatisticsVO getTaskStatistics(Long taskId);

    /**
     * 查询案件管理列表（按任务维度，支持联系电话、案件编号、案件状态筛选，分页）
     */
    PageResult<CaseListVO> listCases(Long taskId, CaseListQueryDTO queryDTO);

    /**
     * 终止会话（将案件状态置为已结案），按任务ID与案件ID定位
     */
    void terminateCase(Long taskId, Long caseId);

    /**
     * 查看案件变量（只读），按任务ID与案件ID定位，返回 VO
     */
    CaseVariablesVO getCaseVariables(Long taskId, Long caseId);

    /**
     * 根据任务ID解析该任务关联模板 body 中的变量（${xxx} 中 xxx），用于生成案件导入 Excel 表头。
     * 返回顺序：案件编号、手机号、再按变量名排序。
     */
    List<String> getImportTemplateVariableNames(Long taskId);
}
