package com.dream.standalone.system.column.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.column.entity.SysColumnDefine;

/**
 * 列表列定义 Service（全局表）。
 * <p>
 * 在通用 CRUD 基础上，删除列定义时级联清理 {@code sys_user_column} 中的用户自定义记录。
 * </p>
 *
 * @author dream
 */
public interface SysColumnDefineService extends CommonService<SysColumnDefine> {
}
