package com.dream.common.data.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.utils.R;
import com.dream.common.core.vo.sys.MenuButtonVo;
import com.dream.common.data.entity.BaseIdEntity;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.entity.PageResult;
import com.dream.common.data.service.CommonService;
import com.dream.common.data.support.PageActionSupport;
import com.dream.common.data.utils.MybatisPlusUtils;
import com.dream.common.data.utils.RequestBodyUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 通用 Controller 基类。
 * <p>
 * 提供基础的 CRUD 接口（分页查询、列表查询、单个查询、根据 ID 查询、批量查询、
 * 新增、批量新增、修改、新增或修改、删除、批量删除、数据完整性校验），
 * 子类继承本类并指定 Service 与实体类型即可复用这些接口，无需重复编写。
 * </p>
 * <p>
 * 使用 {@link R} 作为统一响应格式。Controller 层<b>不捕获异常</b>，
 * 所有异常（业务异常、参数校验异常、唯一键冲突、系统异常等）统一上抛，
 * 由 {@code GlobalExceptionHandler} 全局处理器拦截并转换为标准失败响应，
 * 保证 HTTP 状态码语义正确（400/403/500 等）。
 * </p>
 *
 * <h2>权限控制</h2>

 * <p>
 * 权限解析规则（由 AOP 切面执行）：
 * <ul>
 *   <li>当 {@link Permission#value()} 不含冒号（如 {@code "list"}），完整权限 = {@code getPermissionPrefix() + ":" + value}</li>
 *   <li>当 {@link Permission#value()} 含冒号（如 {@code "system:user:list"}），直接作为完整权限使用</li>
 * </ul>
 * </p>
 *
 * <h2>操作日志</h2>
 * <p>
 * 各方法标注 {@link Log} 注解，声明操作类型（{@link OperationType}），
 * AOP 切面自动记录请求参数、响应结果、执行耗时等信息。
 * </p>
 * <p>
 * 注解里的 {@link Log#title()} 留空（基类方法被所有模块共享，标题不可能写死），
 * 操作日志切面会在运行时读取子类重写的 {@code getControllerConfig().getLogTitle()}
 * （如「用户管理」）作为模块标题，子类只需重写该方法即可自动带上。
 * </p>
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * @RestController
 * @RequestMapping("/user")
 * public class UserController extends CommonController<UserService, User> {
 *
 *     public UserController(UserService baseService) {
 *         super(baseService);
 *     }
 *
 *     // 重写权限前缀，各方法权限将解析为 system:user:list / system:user:add / ...
 *     @Override
 *     protected ControllerConfig getControllerConfig() {
 *         return new ControllerConfig("system:user", "用户管理", true);
 *     }
 * }
 * }</pre>
 *
 * @param <S> Service 类型，必须继承 {@link CommonService}
 * @param <T> 实体类型
 * @author dream
 */
@Slf4j
@RestController
public abstract class CommonController<S extends CommonService<T>, T> implements ApplicationContextAware {

    /**
     * 基础 Service，由子类通过构造器注入
     */
    protected final S baseService;

    /**
     * 实体类类型（懒加载缓存）
     */
    private Class<T> entityClass;

    /**
     * 页面动作按钮支持：未装配时为空，所有按钮相关逻辑自动跳过。
     */
    @Nullable
    private PageActionSupport pageActionSupport;

    /**
     * 构造通用 Controller。
     *
     * @param baseService 基础 Service，不能为 {@code null}
     */
    protected CommonController(S baseService) {
        this.baseService = baseService;
    }

    /**
     * 从容器中可选获取页面动作按钮支持组件（未注册时不注入，不强制依赖）。
     *
     * @param applicationContext Spring 容器
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.pageActionSupport = applicationContext.getBeanProvider(PageActionSupport.class).getIfAvailable();
    }

    /**
     * 获取实体类类型（通过泛型解析，结果会缓存）。
     * <p>
     * 默认通过 {@link MybatisPlusUtils#getClassByType(Class, int)} 解析子类继承时声明的
     * 第二个泛型参数（即 {@code T}）。子类可重写此方法手动指定实体类型。
     * </p>
     *
     * @return 实体类类型
     * @throws IllegalStateException 当无法解析实体类型时抛出
     */
    @SuppressWarnings("unchecked")
    protected Class<T> getEntityClass() {
        if (entityClass == null) {
            entityClass = (Class<T>) MybatisPlusUtils.getClassByType(this.getClass(), 1);
            if (entityClass == null || entityClass == Object.class) {
                throw new IllegalStateException("无法解析实体类类型，请检查泛型参数或重写 getEntityClass() 方法");
            }
            log.debug("解析到实体类类型: {}", entityClass.getName());
        }
        return entityClass;
    }

    /**
     *  ControllerConfig 配置
     *
     * @return  ControllerConfig
     */
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("", "", true);
    }

    // ==================== 请求体统一校验 ====================

    /**
     * 校验 {@code @RequestBody} 请求体非空，避免空 body 直接访问字段导致 NPE。
     *
     * @param body 请求体
     * @param <E>  请求体类型
     * @return 原请求体（非空）
     * @throws BusinessException 请求体为空时抛出 400
     */
    protected <E> E requireBody(E body) {
        return RequestBodyUtils.requireBody(body);
    }

    /**
     * 从请求体中取主键 ID：先校验 body 非空，再校验 id 非空。
     * <p>业务 Controller 继承本类后可直接调用，避免每个接口重复强转与判空。
     * 参数用 {@link BaseIdEntity} 而非 {@code T}，便于跨实体共用（如按 userId 查询岗位时传 SysUser）。</p>
     *
     * @param query 请求体（继承 {@link BaseIdEntity}）
     * @return 非空主键 ID
     * @throws BusinessException 请求体或 id 为空时抛出 400
     */
    protected String requireBodyId(BaseIdEntity query) {
        return RequestBodyUtils.requireId(query);
    }

    // ==================== 基础查询接口 ====================

    /**
     * 分页查询。
     *
     * <p>请求体携带 {@code pageKey} 时，响应顶层携带 {@code actions}（该页全部按钮，
     * 已按用户权限过滤），每条记录内携带行级 {@code actions}（list / both 位置，
     * 可被 {@link #buildRowActions} 按业务规则裁剪）。未传 {@code pageKey} 时
     * {@code actions} 为空数组。</p>
     *
     * @param pageQuery 分页查询参数（含查询条件、排序字段与页面标识）
     * @return 分页结果
     */
    @Permission(value = "list", type = PermissionType.LIST)
    @Log(operationType = OperationType.QUERY)
    @PostMapping("/page")
    public R<PageResult<?>> page(@RequestBody CommonPageQuery<T> pageQuery) {
        requireBody(pageQuery);
        IPage<T> page = baseService.findPage(pageQuery);
        // 未装配按钮组件：不加载按钮，返回原始分页结构
        if (pageActionSupport == null) {
            return R.<PageResult<?>>ok(PageResult.of(page));
        }
        // 页面按钮放 R.actions；每条记录注入行级 actions（可由子类按业务规则裁剪）
        return pageActionSupport.wrap(page, pageQuery.getPageKey(),
                this::buildRowActions);
    }

    /**
     * 行级按钮业务裁剪钩子。
     * <p>默认原样返回（权限基线）。子类可重写以按行状态过滤，例如
     * {@code status=2} 时移除 {@code edit}/{@code del}。</p>
     *
     * @param row        当前记录
     * @param candidates 行级按钮候选集（可修改的独立副本）
     * @return 该行最终可用的按钮列表
     */
    protected List<MenuButtonVo> buildRowActions(T row, List<MenuButtonVo> candidates) {
        return candidates;
    }

    /**
     * 列表查询。
     * <p>查询实体（继承 {@link BaseIdEntity}）中携带
     * {@code pageKey} 时，响应顶层携带 {@code actions}（该页全部按钮），
     * 每条记录内携带行级 {@code actions}（可被 {@link #buildRowActions} 裁剪）；
     * 未传时结构与原来一致。</p>
     *
     * @param query 查询条件实体（body 中可携带 pageKey）
     * @return 数据列表
     */
    @Permission(value = "list", type = PermissionType.LIST)
    @Log(operationType = OperationType.QUERY, isSaveResponseData = false)
    @PostMapping("/list")
    public R<List<?>> list(@RequestBody T query) {
        requireBody(query);
        List<T> rows = baseService.findList(query);
        String pageKey = query instanceof BaseIdEntity
                ? ((BaseIdEntity) query).getPageKey()
                : null;
        // 未装配按钮组件或未传 pageKey：不加载按钮
        if (pageActionSupport == null || pageKey == null || pageKey.trim().isEmpty()) {
            return R.ok(rows);
        }
        return pageActionSupport.wrapList(rows, pageKey.trim(), this::buildRowActions);
    }

    /**
     * 查询单个实体（根据条件返回首条记录）。
     *
     * @param query 查询条件实体
     * @return 单个实体；无匹配返回 {@code null}
     */
    @Permission(value = "query", type = PermissionType.DETAIL)
    @Log(operationType = OperationType.QUERY)
    @PostMapping("/one")
    public R<T> one(@RequestBody T query) {
        requireBody(query);
        return R.ok(baseService.findOne(query));
    }

    /**
     * 根据 ID 查询实体。
     *
     * @param query 查询实体（body 中携带 id）
     * @return 实体；不存在返回 {@code null}
     */
    @Permission(value = "query", type = PermissionType.DETAIL)
    @Log(operationType = OperationType.VIEW)
    @PostMapping("/get")
    public R<T> getById(@RequestBody T query) {
        return R.ok(baseService.findById(requireBodyId((BaseIdEntity) query)));
    }

    /**
     * 根据 ID 列表批量查询。
     *
     * @param ids ID列表
     * @return 实体列表
     */
    @Permission(value = "query", type = PermissionType.DETAIL)
    @Log(operationType = OperationType.QUERY, isSaveResponseData = false)
    @PostMapping("/get/batch")
    public R<List<T>> getByIds(@RequestBody List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw BusinessException.badRequest("ID列表不能为空");
        }
        return R.ok(baseService.listByIds(ids));
    }

    // ==================== 新增接口 ====================

    /**
     * 新增实体。
     *
     * @param entity 实体对象
     * @return 新增后的实体（含已生成的主键）
     */
    @Permission(value = "add", type = PermissionType.ADD)
    @Log(operationType = OperationType.INSERT)
    @PostMapping("/add")
    public R<T> add(@RequestBody T entity) {
        return R.ok("新增成功", baseService.addEntity(requireBody(entity)));
    }

    /**
     * 批量新增实体。
     *
     * @param entityList 实体列表
     * @return 新增后的实体列表（含已生成的主键）
     */
    @Permission(value = "add", type = PermissionType.ADD)
    @Log(operationType = OperationType.INSERT, isSaveResponseData = false)
    @PostMapping("/add/batch")
    public R<List<T>> addBatch(@RequestBody List<T> entityList) {
        if (entityList == null || entityList.isEmpty()) {
            throw BusinessException.badRequest("数据列表不能为空");
        }
        return R.ok("批量新增成功", baseService.addBatch(entityList));
    }

    // ==================== 修改接口 ====================

    /**
     * 修改实体。
     *
     * @param entity 实体对象（必须包含主键 ID）
     * @return 修改后的实体
     */
    @Permission(value = "edit", type = PermissionType.EDIT)
    @Log(operationType = OperationType.UPDATE)
    @PostMapping("/update")
    public R<T> update(@RequestBody T entity) {
        return R.ok("修改成功", baseService.updateEntity(requireBody(entity)));
    }

    // ==================== 新增或修改接口 ====================

    /**
     * 新增或修改实体（根据 ID 是否存在自动判断）。
     *
     * @param entity 实体对象
     * @return 保存后的实体
     */
    @Permission(value = {"add", "edit"}, logical = Permission.Logical.OR, type = PermissionType.EDIT)
    @Log(operationType = OperationType.UPDATE)
    @PostMapping("/save")
    public R<T> save(@RequestBody T entity) {
        return R.ok("保存成功", baseService.saveOrUpdateEntity(requireBody(entity)));
    }

    // ==================== 删除接口 ====================

    /**
     * 根据 ID 删除。
     *
     * @param query 请求实体（body 中携带 id）
     * @return 是否删除成功
     */
    @Permission(value = "delete", type = PermissionType.DELETE)
    @Log(operationType = OperationType.DELETE)
    @PostMapping("/delete")
    public R<Boolean> deleteById(@RequestBody T query) {
        boolean success = baseService.removeById(requireBodyId((BaseIdEntity) query));
        return R.ok(success ? "删除成功" : "删除失败", success);
    }

    /**
     * 批量删除。
     *
     * @param ids ID列表
     * @return 是否删除成功
     */
    @Permission(value = "delete", type = PermissionType.DELETE)
    @Log(operationType = OperationType.DELETE)
    @PostMapping("/delete/batch")
    public R<Boolean> deleteBatch(@RequestBody List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw BusinessException.badRequest("ID列表不能为空");
        }
        boolean success = baseService.removeByIds(ids);
        return R.ok(success ? "批量删除成功" : "批量删除失败", success);
    }

    // ==================== 数据完整性接口 ====================

    /**
     * 检查数据完整性（防篡改校验）。
     *
     * @param query 请求实体（body 中携带 id）
     * @return 是否完整（未被篡改）
     */
    @Permission(value = "query", type = PermissionType.DETAIL)
    @Log(operationType = OperationType.VIEW)
    @PostMapping("/check/integrity")
    public R<Boolean> checkIntegrity(@RequestBody T query) {
        return R.ok(baseService.checkDataIntegrity(requireBodyId((BaseIdEntity) query)));
    }
}
