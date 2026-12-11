package com.dream.common.data.entity;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用分页返回结构。
 *
 * <p>字段（records / total / size / current / pages）与 MyBatis-Plus {@link IPage}
 * 的 JSON 结构保持一致，前端表格组件无需改动；页面动作按钮统一放在响应体顶层
 * {@code R.actions}，不占用本结构字段。</p>
 *
 * @param <T> 记录类型
 * @author dream
 * @since 2026-11-20
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页数据 */
    private List<T> records = new ArrayList<>();

    /** 总记录数 */
    private long total;

    /** 每页条数 */
    private long size;

    /** 当前页码 */
    private long current;

    /** 总页数 */
    private long pages;

    /**
     * 由 MyBatis-Plus 分页对象构建返回结构。
     *
     * @param page 分页查询结果
     * @param <T>  记录类型
     * @return 分页返回结构
     */
    public static <T> PageResult<T> of(IPage<T> page) {
        return of(page, page.getRecords());
    }

    /**
     * 由 MyBatis-Plus 分页对象与自定义记录列表构建返回结构。
     * <p>用于需要在每条记录中追加行级动作按钮等额外字段的场景。</p>
     *
     * @param page    分页查询结果（仅取分页元信息）
     * @param records 转换后的记录列表
     * @param <R>     记录类型
     * @return 分页返回结构
     */
    public static <R> PageResult<R> of(IPage<?> page, List<R> records) {
        PageResult<R> result = new PageResult<>();
        result.setRecords(records);
        result.setTotal(page.getTotal());
        result.setSize(page.getSize());
        result.setCurrent(page.getCurrent());
        result.setPages(page.getPages());
        return result;
    }
}
