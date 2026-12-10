package com.fixguild.core.service.tenant.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fixguild.common.auth.LoginContext;
import com.fixguild.common.domain.PageResult;
import com.fixguild.common.dto.UserAccountSummaryDTO;
import com.fixguild.common.enums.ClientCode;
import com.fixguild.common.enums.EnableStatus;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.provider.IUserAccountProvider;
import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.enums.TechnicianStatus;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.TechnicianCreateParam;
import com.fixguild.core.param.TechnicianPageParam;
import com.fixguild.core.param.TechnicianStatusParam;
import com.fixguild.core.param.TechnicianUpdateParam;
import com.fixguild.core.param.TechnicianWorkloadParam;
import com.fixguild.core.service.tenant.TenantTechnicianService;
import com.fixguild.core.vo.TechnicianVO;
import com.fixguild.core.vo.TechnicianWorkloadVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 租户端技师档案管理服务实现。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantTechnicianServiceImpl implements TenantTechnicianService {

    /** 默认技师等级。 */
    private static final int DEFAULT_LEVEL = 1;

    /** 默认最大并行工单数。 */
    private static final int DEFAULT_MAX_ORDER_COUNT = 5;

    /** 默认初始评分。 */
    private static final BigDecimal DEFAULT_RATING = new BigDecimal("5.00");

    /** 计入技师在办工作量的工单状态集合。 */
    private static final List<String> ACTIVE_ORDER_STATUSES = List.of(
            WorkOrderStatus.ASSIGNED.name(),
            WorkOrderStatus.ACCEPTED.name(),
            WorkOrderStatus.IN_PROGRESS.name());

    /** 技师表 Mapper。 */
    private final TechnicianMapper technicianMapper;

    /** 工单表 Mapper，用于工作量统计。 */
    private final WorkOrderMapper workOrderMapper;

    /** 用户账号跨模块提供者。 */
    private final IUserAccountProvider userAccountProvider;

    /** {@inheritDoc} */
    @Override
    public PageResult<TechnicianVO> page(TechnicianPageParam param) {
        String tenantId = TenantContext.requireTenantId();
        String keyword = StrUtil.trim(param.getKeyword());
        QueryWrapper query = QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getStatus, param.getStatus(), param.getStatus() != null)
                .eq(TechnicianEntity::getLevel, param.getLevel(), param.getLevel() != null);
        if (StrUtil.isNotBlank(keyword)) {
            query.and((QueryWrapper w) -> {
                w.like(TechnicianEntity::getName, keyword)
                        .or(TechnicianEntity::getTechnicianCode).like(keyword)
                        .or(TechnicianEntity::getSkillTags).like(keyword);
            });
        }
        // 同一时间创建时按主键倒序保证分页稳定
        query.orderBy(TechnicianEntity::getCreateTime, false)
                .orderBy(TechnicianEntity::getId, false);

        Page<TechnicianEntity> page = technicianMapper.paginate(param.getPageNum(), param.getPageSize(), query);
        List<TechnicianEntity> records = page.getRecords();
        List<Long> userIds = records.stream()
                .map(TechnicianEntity::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, UserAccountSummaryDTO> userMap = userAccountProvider.mapByTenantAndIds(tenantId, userIds);
        List<TechnicianVO> vos = records.stream()
                .map(entity -> toVO(entity, userMap.get(entity.getUserId())))
                .toList();
        return PageResult.of(vos, page.getTotalRow(), page.getPageNumber(), page.getPageSize());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(TechnicianCreateParam param) {
        String tenantId = TenantContext.requireTenantId();
        String technicianCode = StrUtil.trim(param.getTechnicianCode());
        long codeExists = technicianMapper.selectCountByQuery(QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getTechnicianCode, technicianCode));
        if (codeExists > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "技师编码已存在");
        }

        Integer status = param.getStatus() == null
                ? TechnicianStatus.AVAILABLE.getCode() : param.getStatus();
        checkStatus(status);

        Long boundUserId = null;
        if (StrUtil.isNotBlank(param.getUserUid())) {
            boundUserId = resolveBindableUserId(tenantId, param.getUserUid(), null);
        }

        TechnicianEntity entity = new TechnicianEntity();
        entity.setUid(IdUtil.fastSimpleUUID());
        entity.setTenantId(tenantId);
        entity.setUserId(boundUserId);
        entity.setTechnicianCode(technicianCode);
        entity.setName(StrUtil.trim(param.getName()));
        entity.setSkillTags(StrUtil.trim(param.getSkillTags()));
        entity.setLevel(param.getLevel() == null ? DEFAULT_LEVEL : param.getLevel());
        entity.setStatus(status);
        entity.setCurrentOrderCount(0);
        entity.setMaxOrderCount(param.getMaxOrderCount() == null
                ? DEFAULT_MAX_ORDER_COUNT : param.getMaxOrderCount());
        entity.setRating(DEFAULT_RATING);
        entity.setEntryTime(param.getEntryTime());
        entity.setRemark(param.getRemark());
        try {
            technicianMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发创建时数据库唯一索引兜底（技师编码或租户-用户绑定唯一键）
            throw new BusinessException(ErrorCode.CONFLICT, "技师编码已存在或账号已绑定其他技师");
        }

        log.info("创建技师成功: tenantId={}, technicianCode={}, uid={}, boundUserId={}",
                tenantId, entity.getTechnicianCode(), entity.getUid(), boundUserId);
        return entity.getUid();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(TechnicianUpdateParam param) {
        String tenantId = TenantContext.requireTenantId();
        TechnicianEntity existing = requireByUid(param.getUid(), tenantId);
        if (param.getName() != null && StrUtil.isBlank(param.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "技师姓名不能为空");
        }
        boolean unbindUser = Boolean.TRUE.equals(param.getUnbindUser());
        boolean bindUser = StrUtil.isNotBlank(param.getUserUid());
        if (unbindUser && bindUser) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能同时绑定和解绑账号");
        }
        if (param.getUserUid() != null && !bindUser) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "关联账号业务 ID 不能为空");
        }

        boolean hasRegularUpdates = param.getName() != null || bindUser || param.getSkillTags() != null
                || param.getLevel() != null || param.getMaxOrderCount() != null
                || param.getEntryTime() != null || param.getRemark() != null;
        if (!hasRegularUpdates && !unbindUser) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有需要更新的字段");
        }

        Long targetUserId = bindUser
                ? resolveBindableUserId(tenantId, param.getUserUid(), existing.getId()) : null;

        if (hasRegularUpdates) {
            TechnicianEntity update = new TechnicianEntity();
            update.setId(existing.getId());
            update.setName(StrUtil.trim(param.getName()));
            update.setUserId(targetUserId);
            update.setSkillTags(StrUtil.trim(param.getSkillTags()));
            update.setLevel(param.getLevel());
            update.setMaxOrderCount(param.getMaxOrderCount());
            update.setEntryTime(param.getEntryTime());
            update.setRemark(param.getRemark());
            try {
                technicianMapper.update(update, true);
            } catch (DuplicateKeyException e) {
                throw new BusinessException(ErrorCode.CONFLICT, "该账号已绑定其他技师");
            }
        }
        if (unbindUser) {
            // mapper.update(entity, true) 会忽略 null 字段，解绑需显式置 NULL
            String operator = StrUtil.blankToDefault(LoginContext.getUserCode(), "system");
            UpdateChain.of(TechnicianEntity.class)
                    .set(TechnicianEntity::getUserId, null)
                    .set(TechnicianEntity::getUpdateBy, operator)
                    .set(TechnicianEntity::getUpdateTime, LocalDateTime.now())
                    .where(TechnicianEntity::getId).eq(existing.getId())
                    .and(TechnicianEntity::getTenantId).eq(tenantId)
                    .update();
        }

        log.info("更新技师成功: tenantId={}, technicianCode={}, uid={}",
                tenantId, existing.getTechnicianCode(), existing.getUid());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(TechnicianStatusParam param) {
        String tenantId = TenantContext.requireTenantId();
        TechnicianEntity existing = requireByUid(param.getUid(), tenantId);
        checkStatus(param.getStatus());

        TechnicianEntity update = new TechnicianEntity();
        update.setId(existing.getId());
        update.setStatus(param.getStatus());
        technicianMapper.update(update, true);

        log.info("修改技师状态成功: tenantId={}, technicianCode={}, status={}",
                tenantId, existing.getTechnicianCode(), param.getStatus());
    }

    /** {@inheritDoc} */
    @Override
    public List<TechnicianWorkloadVO> workload(TechnicianWorkloadParam param) {
        String tenantId = TenantContext.requireTenantId();
        String keyword = param == null ? null : StrUtil.trim(param.getKeyword());
        Integer status = param == null ? null : param.getStatus();

        QueryWrapper techQuery = QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getStatus, status, status != null);
        if (StrUtil.isNotBlank(keyword)) {
            techQuery.and((QueryWrapper w) -> {
                w.like(TechnicianEntity::getName, keyword)
                        .or(TechnicianEntity::getTechnicianCode).like(keyword);
            });
        }
        techQuery.orderBy(TechnicianEntity::getCurrentOrderCount, true)
                .orderBy(TechnicianEntity::getId, true);
        List<TechnicianEntity> technicians = technicianMapper.selectListByQuery(techQuery);
        if (technicians.isEmpty()) {
            return List.of();
        }

        List<Long> technicianIds = technicians.stream()
                .map(TechnicianEntity::getId)
                .toList();
        List<WorkOrderEntity> activeOrders = workOrderMapper.selectListByQuery(QueryWrapper.create()
                .select(WorkOrderEntity::getTechnicianId, WorkOrderEntity::getStatus)
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .in(WorkOrderEntity::getTechnicianId, technicianIds)
                .in(WorkOrderEntity::getStatus, ACTIVE_ORDER_STATUSES));

        Map<Long, StatusCounters> counterMap = new HashMap<>();
        for (WorkOrderEntity order : activeOrders) {
            if (order.getTechnicianId() == null) {
                continue;
            }
            StatusCounters counters = counterMap.computeIfAbsent(order.getTechnicianId(), k -> new StatusCounters());
            if (WorkOrderStatus.ASSIGNED.name().equals(order.getStatus())) {
                counters.assigned++;
            } else if (WorkOrderStatus.ACCEPTED.name().equals(order.getStatus())) {
                counters.accepted++;
            } else if (WorkOrderStatus.IN_PROGRESS.name().equals(order.getStatus())) {
                counters.inProgress++;
            }
        }

        return technicians.stream()
                .map(tech -> toWorkloadVO(tech, counterMap.get(tech.getId())))
                .toList();
    }

    /**
     * 按业务 ID 查询当前租户下的技师，不存在时抛出 404。
     *
     * @param uid      技师业务 ID
     * @param tenantId 当前租户编码
     * @return 技师实体
     */
    private TechnicianEntity requireByUid(String uid, String tenantId) {
        TechnicianEntity entity = technicianMapper.selectOneByQuery(QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getUid, StrUtil.trim(uid)));
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技师不存在");
        }
        return entity;
    }

    /**
     * 校验待绑定的技师端账号并返回其内部主键 ID。
     *
     * @param tenantId            当前租户编码
     * @param userUid             账号业务 ID
     * @param excludeTechnicianId 编辑场景排除自身技师 ID，新增场景传 null
     * @return 可绑定的 sys_user.id
     */
    private Long resolveBindableUserId(String tenantId, String userUid, Long excludeTechnicianId) {
        UserAccountSummaryDTO account = userAccountProvider.findByTenantAndUid(tenantId, userUid);
        if (account == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "关联账号不存在");
        }
        if (!ClientCode.TECHNICIAN.getCode().equals(account.clientCode())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只能绑定技师端账号");
        }
        if (!EnableStatus.ENABLED.getCode().equals(account.status())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "关联账号已停用");
        }

        QueryWrapper dupQuery = QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getUserId, account.userId());
        if (excludeTechnicianId != null) {
            dupQuery.ne(TechnicianEntity::getId, excludeTechnicianId);
        }
        if (technicianMapper.selectCountByQuery(dupQuery) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "该账号已绑定其他技师");
        }
        return account.userId();
    }

    /**
     * 校验技师状态取值合法。
     *
     * @param status 状态编码
     */
    private void checkStatus(Integer status) {
        if (TechnicianStatus.fromCode(status) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "技师状态不合法");
        }
    }

    /**
     * 实体转视图对象。
     *
     * @param entity  技师实体
     * @param account 关联登录账号摘要，可为空
     * @return 技师 VO
     */
    private TechnicianVO toVO(TechnicianEntity entity, UserAccountSummaryDTO account) {
        TechnicianVO vo = new TechnicianVO();
        BeanUtil.copyProperties(entity, vo);
        if (account != null) {
            vo.setUserUid(account.userUid());
            vo.setUsername(account.username());
        }
        return vo;
    }

    /**
     * 组装技师工作量视图对象。
     *
     * @param entity   技师实体
     * @param counters 在办工单状态计数，可为空
     * @return 工作量 VO
     */
    private TechnicianWorkloadVO toWorkloadVO(TechnicianEntity entity, StatusCounters counters) {
        int current = entity.getCurrentOrderCount() == null ? 0 : entity.getCurrentOrderCount();
        int max = entity.getMaxOrderCount() == null ? DEFAULT_MAX_ORDER_COUNT : entity.getMaxOrderCount();
        TechnicianWorkloadVO vo = new TechnicianWorkloadVO();
        vo.setUid(entity.getUid());
        vo.setTechnicianCode(entity.getTechnicianCode());
        vo.setName(entity.getName());
        vo.setStatus(entity.getStatus());
        vo.setCurrentOrderCount(current);
        vo.setMaxOrderCount(max);
        vo.setAvailableSlots(Math.max(0, max - current));
        vo.setAssignedCount(counters == null ? 0 : counters.assigned);
        vo.setAcceptedCount(counters == null ? 0 : counters.accepted);
        vo.setInProgressCount(counters == null ? 0 : counters.inProgress);
        return vo;
    }

    /** 技师在办工单按状态分组计数。 */
    private static final class StatusCounters {
        private int assigned;
        private int accepted;
        private int inProgress;
    }
}
