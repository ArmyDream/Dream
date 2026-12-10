package com.dream.standalone.system.role.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.role.entity.SysRoleMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色-菜单关联 Mapper（独立声明，便于批量操作 + XML 自定义 SQL）。
 *
 * @author dream
 */
@Mapper
public interface SysRoleMenuMapper extends CommonMapper<SysRoleMenu> {
}
