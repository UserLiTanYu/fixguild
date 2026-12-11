package com.fixguild.core.support;

import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.entity.WorkOrderSeqEntity;
import com.fixguild.core.mapper.WorkOrderSeqMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 工单号生成器。
 *
 * <p>格式为 {@code WO + yyyyMMdd + 6 位序号}。M3 使用 {@code work_order_seq} 表的
 * 独立短事务（{@code REQUIRES_NEW}）+ 行锁（{@code FOR UPDATE}）保证同一租户同一天
 * 高并发创建不重复，且避免长时间占用序列行锁；M5 可直接替换为 Redis {@code INCR} 实现。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Slf4j
@Component
public class WorkOrderNoGenerator {

    /** 工单号前缀。 */
    private static final String ORDER_NO_PREFIX = "WO";

    /** 单租户单日最大序号。 */
    private static final int MAX_DAILY_SEQUENCE = 999_999;

    /** 并发首行初始化或瞬时锁等待时的最大重试次数。 */
    private static final int MAX_RETRIES = 12;

    /** 工单号日期格式 yyyyMMdd。 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    /** 工单序列 Mapper。 */
    private final WorkOrderSeqMapper workOrderSeqMapper;

    /** 独立短事务模板，避免外层事务长持序列行锁或首行插入死锁。 */
    private final TransactionTemplate requiresNewTx;

    /**
     * 构造工单号生成器。
     *
     * @param workOrderSeqMapper 序列 Mapper
     * @param transactionManager 事务管理器
     */
    public WorkOrderNoGenerator(WorkOrderSeqMapper workOrderSeqMapper,
                                PlatformTransactionManager transactionManager) {
        this.workOrderSeqMapper = workOrderSeqMapper;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * 为指定租户生成当日唯一工单号。
     *
     * @param tenantId 租户编码
     * @return 工单号，格式 WO + yyyyMMdd + 6 位序号
     */
    public String nextOrderNo(String tenantId) {
        return nextOrderNo(tenantId, LocalDate.now());
    }

    /**
     * 为指定租户和日期生成唯一工单号。
     *
     * @param tenantId 租户编码
     * @param seqDate  序列日期
     * @return 工单号
     */
    public String nextOrderNo(String tenantId, LocalDate seqDate) {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                Integer nextValue = incrementExistingInNewTx(tenantId, seqDate);
                if (nextValue != null) {
                    if (nextValue > MAX_DAILY_SEQUENCE) {
                        throw new BusinessException(ErrorCode.INTERNAL_ERROR, "当日工单号已达上限");
                    }
                    return ORDER_NO_PREFIX + seqDate.format(DATE_FORMATTER) + String.format("%06d", nextValue);
                }
                // 当日首行不存在：先结束上面的查询事务释放间隙锁，再单独初始化起始行
                initSequenceRowInNewTx(tenantId, seqDate);
            } catch (ConcurrencyFailureException ex) {
                if (attempt == MAX_RETRIES) {
                    log.error("生成工单号并发锁重试耗尽: tenantId={}, seqDate={}", tenantId, seqDate, ex);
                    throw new BusinessException(ErrorCode.CONFLICT, "系统繁忙，请稍后重试");
                }
                backoffQuietly(attempt);
            }
        }
        throw new BusinessException(ErrorCode.CONFLICT, "工单号生成失败，请稍后重试");
    }

    /**
     * 在独立短事务内加行锁并自增当日序号；若当日尚无记录返回 null。
     *
     * @param tenantId 租户编码
     * @param seqDate  序列日期
     * @return 递增后的序号，不存在记录时返回 null
     */
    private Integer incrementExistingInNewTx(String tenantId, LocalDate seqDate) {
        return requiresNewTx.execute(status -> {
            WorkOrderSeqEntity existing = workOrderSeqMapper.selectForUpdate(tenantId, seqDate);
            if (existing == null) {
                return null;
            }
            int next = (existing.getCurrentValue() == null ? 0 : existing.getCurrentValue()) + 1;
            workOrderSeqMapper.updateCurrentValue(existing.getId(), tenantId, next, LocalDateTime.now());
            return next;
        });
    }

    /**
     * 在独立短事务内初始化当日序列行（current_value = 0）；并发冲突时忽略。
     *
     * @param tenantId 租户编码
     * @param seqDate  序列日期
     */
    private void initSequenceRowInNewTx(String tenantId, LocalDate seqDate) {
        try {
            requiresNewTx.executeWithoutResult(status -> {
                WorkOrderSeqEntity entity = new WorkOrderSeqEntity();
                entity.setTenantId(tenantId);
                entity.setSeqDate(seqDate);
                entity.setCurrentValue(0);
                entity.setUpdateTime(LocalDateTime.now());
                workOrderSeqMapper.insert(entity);
            });
        } catch (DuplicateKeyException ignored) {
            // 并发初始化时已有其他线程插入当日起始行，回到外层循环继续行锁自增
        }
    }

    /**
     * 瞬时锁冲突时短退避，降低并发热点争抢。
     *
     * @param attempt 当前重试次数
     */
    private void backoffQuietly(int attempt) {
        long delayMs = Math.min(50L, 5L * attempt) + ThreadLocalRandom.current().nextLong(1L, 10L);
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.CONFLICT, "请求被中断，请重试");
        }
    }
}
