package com.dream.standalone.system.tenant.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.tenant.entity.SysTenant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 租户 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysTenantMapper extends CommonMapper<SysTenant> {

    /**
     * 根据租户编码查询。
     * <p>不用 {@code LIMIT 1} 方言：命中多行时由调用方取首行。</p>
     *
     * @param tenantCode 租户编码
     * @return 命中的租户
     */
    List<SysTenant> selectByCode(@Param("tenantCode") String tenantCode);
}
