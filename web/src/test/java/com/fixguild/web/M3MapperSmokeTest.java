package com.fixguild.web;

import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.entity.CustomerEntity;
import com.fixguild.core.entity.EquipmentEntity;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.mapper.EquipmentMapper;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderAttachmentMapper;
import com.fixguild.core.mapper.WorkOrderCommandMapper;
import com.fixguild.core.mapper.WorkOrderDispatchMapper;
import com.fixguild.core.mapper.WorkOrderLogMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.mapper.WorkOrderSeqMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M3 实体与 Mapper 映射冒烟测试。
 *
 * <p>通过实际查询验证实体字段与 H2 表结构一致，并确认租户插件对轻量实体同样生效。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@SpringBootTest
@ActiveProfiles("local")
class M3MapperSmokeTest {

    /** 技师 Mapper。 */
    @Autowired
    private TechnicianMapper technicianMapper;

    /** 客户 Mapper。 */
    @Autowired
    private CustomerMapper customerMapper;

    /** 设备 Mapper。 */
    @Autowired
    private EquipmentMapper equipmentMapper;

    /** 工单 Mapper。 */
    @Autowired
    private WorkOrderMapper workOrderMapper;

    /** 工单日志 Mapper。 */
    @Autowired
    private WorkOrderLogMapper workOrderLogMapper;

    /** 工单附件 Mapper。 */
    @Autowired
    private WorkOrderAttachmentMapper workOrderAttachmentMapper;

    /** 派工记录 Mapper。 */
    @Autowired
    private WorkOrderDispatchMapper workOrderDispatchMapper;

    /** 工单命令 Mapper。 */
    @Autowired
    private WorkOrderCommandMapper workOrderCommandMapper;

    /** 工单号序列 Mapper。 */
    @Autowired
    private WorkOrderSeqMapper workOrderSeqMapper;

    /** 每个测试使用 T0001 租户上下文。 */
    @BeforeEach
    void setTenantContext() {
        TenantContext.set("T0001");
    }

    /** 清理租户上下文，避免影响其他测试。 */
    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    /** 实体字段应能正常查询，且租户条件只返回 T0001 数据。 */
    @Test
    void mappersShouldReadCurrentTenantData() {
        List<TechnicianEntity> technicians = technicianMapper.selectListByQuery(QueryWrapper.create());
        assertThat(technicians).hasSize(2);
        assertThat(technicians)
                .extracting(TechnicianEntity::getTechnicianCode)
                .containsExactlyInAnyOrder("TECH0001", "TECH0002");

        List<CustomerEntity> customers = customerMapper.selectListByQuery(QueryWrapper.create());
        assertThat(customers).hasSize(2);
        assertThat(customers)
                .extracting(CustomerEntity::getCustomerCode)
                .containsExactlyInAnyOrder("CUS0001", "CUS0002");

        List<EquipmentEntity> equipment = equipmentMapper.selectListByQuery(QueryWrapper.create());
        assertThat(equipment).hasSize(3);
        assertThat(equipment)
                .extracting(EquipmentEntity::getEquipmentCode)
                .containsExactlyInAnyOrder("EQ0001", "EQ0002", "EQ0003");

        assertThat(workOrderMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
        assertThat(workOrderLogMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
        assertThat(workOrderAttachmentMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
        assertThat(workOrderDispatchMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
        assertThat(workOrderCommandMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
        assertThat(workOrderSeqMapper.selectListByQuery(QueryWrapper.create())).isEmpty();
    }
}
