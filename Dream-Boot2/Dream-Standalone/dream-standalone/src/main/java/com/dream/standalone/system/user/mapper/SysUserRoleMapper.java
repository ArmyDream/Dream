package com.dream.standalone.system.user.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.user.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户-角色关联 Mapper（独立声明，便于批量操作 + XML 自定义 SQL）。
 *
 * @author dream
 */
@Mapper
public interface SysUserRoleMapper extends CommonMapper<SysUserRole> {
}
