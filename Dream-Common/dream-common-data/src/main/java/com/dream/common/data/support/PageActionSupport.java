package com.dream.common.data.support;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.constant.SysKey;
import com.dream.common.core.enums.ButtonPosition;
import com.dream.common.core.utils.R;
import com.dream.common.core.vo.sys.MenuButtonVo;
import com.dream.common.data.entity.PageResult;
import com.dream.common.data.provider.MenuButtonProvider;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * 页面动作按钮支持组件。
 *
 * <p>统一处理「pageKey → 按钮加载 → 位置分派 → 行级注入」，供通用分页接口与
 * 业务自定义分页接口复用：</p>
 * <ul>
 *   <li>页面级按钮：放进 {@code R.actions}（与 data 同级），前端按 buttonPosition 分派；</li>
 *   <li>行级按钮：注入每条记录的 {@code actions} 字段，可叠加业务行级规则。</li>
 * </ul>
 *
 * @author dream
 * @since 2026-11-20
 */
public class PageActionSupport {

    /** 按钮提供者（业务模块实现后才有数据） */
    private final ObjectProvider<MenuButtonProvider> menuButtonProviders;

    /** JSON 序列化器：把记录实体转成 Map 后追加行级按钮 */
    private final ObjectMapper objectMapper;

    public PageActionSupport(ObjectProvider<MenuButtonProvider> menuButtonProviders, ObjectMapper objectMapper) {
        this.menuButtonProviders = menuButtonProviders;
        this.objectMapper = objectMapper;
    }

    /**
     * 按页面标识加载全部按钮（已按当前用户权限过滤）。
     *
     * @param pageKey 页面标识，为空或无提供者时返回空列表
     * @return 按钮列表
     */
    public List<MenuButtonVo> load(String pageKey) {
        if (pageKey == null || pageKey.trim().isEmpty()) {
            return new ArrayList<>();
        }
        MenuButtonProvider provider = menuButtonProviders.getIfAvailable();
        if (provider == null) {
            return new ArrayList<>();
        }
        return provider.loadButtons(pageKey.trim());
    }

    /**
     * 包装分页结果：页面按钮放 {@code R.actions}，每条记录注入行级 {@code actions}。
     *
     * @param page    分页查询结果
     * @param pageKey 页面标识，为空时不注入按钮
     * @param rowRule 行级按钮裁剪规则（可为 null，表示不裁剪）
     * @param <E>     记录类型
     * @return 统一响应（data 为 PageResult，顶层带 actions）
     */
    public <E> R<PageResult<?>> wrap(IPage<E> page, String pageKey,
                                     BiFunction<E, List<MenuButtonVo>, List<MenuButtonVo>> rowRule) {
        // pageKey 为空：不加载按钮，返回原始分页结构
        if (pageKey == null || pageKey.trim().isEmpty()) {
            return R.<PageResult<?>>ok(PageResult.of(page));
        }
        List<MenuButtonVo> buttons = load(pageKey.trim());
        if (buttons.isEmpty()) {
            return R.<PageResult<?>>ok(PageResult.of(page)).actions(buttons);
        }
        List<MenuButtonVo> rowCandidates = filterActions(buttons, false);
        List<Object> records = attachRowActions(page.getRecords(), rowCandidates, rowRule);
        return R.<PageResult<?>>ok(PageResult.of(page, records)).actions(buttons);
    }

    /**
     * 包装非分页列表：页面按钮放 {@code R.actions}，每条记录注入行级 {@code actions}。
     *
     * @param rows    列表数据
     * @param pageKey 页面标识，为空时不注入按钮
     * @param rowRule 行级按钮裁剪规则（可为 null，表示不裁剪）
     * @param <E>     记录类型
     * @return 统一响应（data 为记录列表，顶层带 actions）
     */
    public <E> R<List<?>> wrapList(List<E> rows, String pageKey,
                                   BiFunction<E, List<MenuButtonVo>, List<MenuButtonVo>> rowRule) {
        // pageKey 为空：不加载按钮，返回原始列表
        if (pageKey == null || pageKey.trim().isEmpty()) {
            return R.<List<?>>ok(rows);
        }
        List<MenuButtonVo> buttons = load(pageKey.trim());
        if (buttons.isEmpty()) {
            return R.<List<?>>ok(rows).actions(buttons);
        }
        List<MenuButtonVo> rowCandidates = filterActions(buttons, false);
        List<Object> records = attachRowActions(rows, rowCandidates, rowRule);
        return R.<List<?>>ok(records).actions(buttons);
    }

    /**
     * 把记录转为 Map 并注入行级按钮。
     * <p>每个记录实体经 Jackson 转换后再追加 {@code actions}，其余字段与直接序列化一致，
     * 字典翻译等序列化注解照常生效；每行传入候选集的独立副本，业务裁剪互不影响。</p>
     *
     * @param rows          原始记录
     * @param rowCandidates 行级按钮候选集
     * @param rowRule       行级裁剪规则，可为 null
     * @param <E>           记录类型
     * @return 追加行级按钮后的记录列表
     */
    private <E> List<Object> attachRowActions(List<E> rows, List<MenuButtonVo> rowCandidates,
                                              BiFunction<E, List<MenuButtonVo>, List<MenuButtonVo>> rowRule) {
        List<Object> records = new ArrayList<>(rows.size());
        for (E row : rows) {
            Map<String, Object> map = objectMapper.convertValue(row,
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            List<MenuButtonVo> rowActions = rowRule == null
                    ? new ArrayList<>(rowCandidates)
                    : rowRule.apply(row, new ArrayList<>(rowCandidates));
            map.put(SysKey.ACTIONS, rowActions);
            records.add(map);
        }
        return records;
    }

    /**
     * 按展示位置过滤按钮。
     *
     * @param buttons 全部按钮
     * @param head    {@code true} 取 head / both，{@code false} 取 list / both
     * @return 过滤后的按钮列表
     */
    public List<MenuButtonVo> filterActions(List<MenuButtonVo> buttons, boolean head) {
        return buttons.stream()
                .filter(button -> {
                    ButtonPosition position = ButtonPosition.resolveOrDefault(button.getButtonPosition());
                    return head ? position.inHead() : position.inList();
                })
                .collect(Collectors.toList());
    }
}
