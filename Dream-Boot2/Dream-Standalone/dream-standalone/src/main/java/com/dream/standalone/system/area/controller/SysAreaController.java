package com.dream.standalone.system.area.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.area.entity.SysArea;
import com.dream.standalone.system.area.service.SysAreaService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行政区划 Controller。
 * <p>
 * 全局参考数据（无租户隔离），支持标准增删改查与条件分页。
 * </p>
 * <h3>使用约定</h3>
 * <ul>
 *   <li><b>shortCode / shortParentCode 无需传值</b>：服务端在写入前强制重算，
 *       客户端传入一律忽略（见 {@code SysAreaServiceImpl#normalizeAndValidate}）</li>
 *   <li><b>树形懒加载</b>：全国区划数据量大，不提供全量树接口；前端级联组件
 *       通过标准 {@code POST /list} 传 {@code {"parentCode": "110000"}} 逐级加载，
 *       根节点传 {@code "0"}</li>
 *   <li><b>模糊检索</b>：标准 {@code POST /page} 传 {@code areaName}（LIKE）或
 *       {@code areaCode}/{@code shortParentCode}/{@code areaLevel}/{@code status}（EQ）</li>
 * </ul>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/area")
public class SysAreaController extends CommonController<SysAreaService, SysArea> {

    public SysAreaController(SysAreaService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:area", "行政区划", true);
    }
}
