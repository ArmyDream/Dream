<template>
  <!--
    组件测试页：全程不调后端接口，数据是组件内的本地数组（fetchPage 用 setTimeout 模拟耗时）。
    覆盖 按钮 / 全局提示 / 弹层（dialog·drawer·气泡） / 封装组件的列表查询与增删改查。
  -->
  <div>
    <PageContainer title="按钮 button">
      <div class="demo-line">
        <span class="demo-label">类型</span>
        <el-button>默认</el-button>
        <el-button type="primary" @click="say('primary')">主要</el-button>
        <el-button type="success" @click="say('success')">成功</el-button>
        <el-button type="info" @click="say('info')">信息</el-button>
        <el-button type="warning" @click="say('warning')">警告</el-button>
        <el-button type="danger" @click="say('danger')">危险</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">朴素 plain</span>
        <el-button type="primary" plain>主要</el-button>
        <el-button type="success" plain>成功</el-button>
        <el-button type="warning" plain>警告</el-button>
        <el-button type="danger" plain>危险</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">尺寸</span>
        <el-button size="medium" type="primary">medium</el-button>
        <el-button size="small" type="primary">small</el-button>
        <el-button size="mini" type="primary">mini</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">形状</span>
        <el-button round type="primary">圆角</el-button>
        <!-- 图标按钮的说明用 el-tooltip 气泡，和项目里工具栏一致（原生 title 是系统样式） -->
        <el-tooltip content="搜索" placement="bottom" :open-delay="300">
          <el-button circle icon="el-icon-search" />
        </el-tooltip>
        <el-tooltip content="刷新" placement="bottom" :open-delay="300">
          <el-button circle icon="el-icon-refresh" />
        </el-tooltip>
        <el-tooltip content="新增" placement="bottom" :open-delay="300">
          <el-button circle icon="el-icon-plus" type="primary" />
        </el-tooltip>
        <el-button type="text">文字按钮</el-button>
        <el-button type="text" disabled>禁用文字</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">状态</span>
        <el-button type="primary" :loading="btnLoading" @click="delayLoad">loading（1.5s）</el-button>
        <el-button disabled>禁用</el-button>
        <el-button type="primary" icon="el-icon-download">带图标</el-button>
        <el-button-group class="demo-group">
          <el-button type="primary" icon="el-icon-arrow-left">上一页</el-button>
          <el-button type="primary">下一页<i class="el-icon-arrow-right el-icon--right" /></el-button>
        </el-button-group>
      </div>
      <div class="demo-line">
        <span class="demo-label">多选操作</span>
        <el-dropdown @command="say">
          <el-button type="primary">下拉菜单<i class="el-icon-arrow-down el-icon--right" /></el-button>
          <el-dropdown-menu slot="dropdown">
            <el-dropdown-item command="启用">启用</el-dropdown-item>
            <el-dropdown-item command="停用">停用</el-dropdown-item>
            <el-dropdown-item command="导出" divided>导出</el-dropdown-item>
          </el-dropdown-menu>
        </el-dropdown>
        <el-tooltip content="悬浮提示" placement="top">
          <el-button icon="el-icon-question" circle />
        </el-tooltip>
        <el-popover placement="right" width="220" trigger="click" title="气泡卡片">
          <p>这里可以放大段说明、表单或链接。</p>
          <el-button slot="reference" type="primary" plain>气泡卡片</el-button>
        </el-popover>
      </div>
      <!-- BaseButton：组件自带默认等宽（2 字 + 图标）与内置 tip；width 可单独覆盖 -->
      <div class="demo-line">
        <span class="demo-label">BaseButton 等宽</span>
        <BaseButton type="primary" icon="el-icon-check" @click="say('BaseButton')">保存</BaseButton>
        <BaseButton type="info" icon="el-icon-refresh-left" tip="放弃本次修改" @click="say('还原')">还原</BaseButton>
        <BaseButton type="success" icon="el-icon-plus" :disabled="true" tip="当前不可新增">新增</BaseButton>
        <BaseButton type="danger" icon="el-icon-delete" width="140" tip="width 属性可单独覆盖">删除</BaseButton>
      </div>
    </PageContainer>

    <PageContainer title="全局提示 feedback">
      <div class="demo-line">
        <span class="demo-label">message</span>
        <el-button size="small" @click="msg('success')">成功</el-button>
        <el-button size="small" @click="msg('error')">失败</el-button>
        <el-button size="small" @click="msg('warning')">警告</el-button>
        <el-button size="small" @click="msg('info')">信息</el-button>
        <el-button size="small" @click="msgHtml">HTML + 可关闭</el-button>
        <el-button size="small" @click="msgOnce">同一句只弹一次</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">notification</span>
        <el-button size="small" @click="notify('success')">成功</el-button>
        <el-button size="small" @click="notify('warning')">警告</el-button>
        <el-button size="small" @click="notify('error')">错误</el-button>
        <el-button size="small" @click="notifyBottom">左下角 + 不自动关</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">messageBox</span>
        <el-button size="small" @click="doAlert">alert</el-button>
        <el-button size="small" @click="doConfirm">confirm</el-button>
        <el-button size="small" @click="doConfirmDanger">危险确认（无取消）</el-button>
        <el-button size="small" @click="doPrompt">prompt（带校验）</el-button>
        <el-button size="small" @click="doLoading">全屏 loading（2s）</el-button>
      </div>
    </PageContainer>

    <PageContainer title="弹层 dialog / drawer">
      <div class="demo-line">
        <span class="demo-label">打开</span>
        <el-button size="small" @click="basicVisible = true">基础 dialog</el-button>
        <el-button size="small" @click="openFormDialog">表单校验 dialog</el-button>
        <el-button size="small" @click="fullVisible = true">全屏 dialog</el-button>
        <el-button size="small" @click="longVisible = true">长内容滚动</el-button>
        <el-button size="small" @click="drawerVisible = true">抽屉 drawer</el-button>
        <el-popconfirm title="气泡里直接确认删除？" @confirm="say('气泡确认已删除')">
          <el-button slot="reference" size="small" type="danger" plain>气泡确认</el-button>
        </el-popconfirm>
      </div>

      <el-dialog title="基础 dialog" :visible.sync="basicVisible" width="480px">
        <p>不带表单的普通弹窗，默认点遮罩可关闭。</p>
        <el-divider />
        <p style="color: var(--color-text-secondary)">footer 插槽自定义按钮：</p>
        <div slot="footer">
          <el-button size="small" @click="basicVisible = false">{{ BUTTON_TEXTS.CLOSE }}</el-button>
          <el-button size="small" type="primary" @click="basicVisible = false; say('已确认')">确 定</el-button>
        </div>
      </el-dialog>

      <!-- 手写表单弹窗：与下面的配置式 BaseForm 弹窗对照 -->
      <el-dialog title="手写表单 dialog" :visible.sync="formVisible" width="520px" :close-on-click-modal="false">
        <el-form ref="manualForm" :model="manual" :rules="manualRules" label-width="90px">
          <el-form-item label="名称" prop="name">
            <el-input v-model="manual.name" placeholder="必填，2-20 个字符" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="manual.email" placeholder="校验邮箱格式" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="manual.remark" type="textarea" :rows="2" />
          </el-form-item>
        </el-form>
        <div slot="footer">
          <el-button size="small" @click="formVisible = false">{{ BUTTON_TEXTS.CANCEL }}</el-button>
          <el-button size="small" type="primary" @click="submitManual">校 验</el-button>
        </div>
      </el-dialog>

      <el-dialog title="全屏 dialog" :visible.sync="fullVisible" :fullscreen="true">
        <p>fullscreen 属性：弹窗占满整屏，适合大表单与选择器。</p>
        <div slot="footer">
          <el-button size="small" @click="fullVisible = false">{{ BUTTON_TEXTS.CLOSE }}</el-button>
        </div>
      </el-dialog>

      <el-dialog title="长内容（body 内滚动）" :visible.sync="longVisible" width="560px" top="6vh">
        <p v-for="n in 24" :key="n">第 {{ n }} 行说明文案，内容超出高度时弹窗体自身滚动。</p>
        <div slot="footer">
          <el-button size="small" @click="longVisible = false">{{ BUTTON_TEXTS.CLOSE }}</el-button>
        </div>
      </el-dialog>

      <el-drawer title="右侧抽屉" :visible.sync="drawerVisible" size="420px">
        <div class="drawer-body">
          <p>抽屉适合不打断主任务的详情、筛选与二级编辑。</p>
          <el-button size="small" type="primary" @click="nestedVisible = true">再开一层 dialog（嵌套）</el-button>
        </div>
        <el-dialog title="嵌套 dialog" :visible.sync="nestedVisible" width="420px" append-to-body>
          <p>append-to-body 让子弹窗挂到 body，层级才不会被抽屉盖住。</p>
          <div slot="footer">
            <el-button size="small" @click="nestedVisible = false">{{ BUTTON_TEXTS.CLOSE }}</el-button>
          </div>
        </el-dialog>
      </el-drawer>
    </PageContainer>

    <!-- 通用弹窗 BaseDialog：拖动 / 最大化还原 / body 滚动 / 官方参数透传 / 默认与自定义按钮 / 事件 -->
    <PageContainer title="通用弹窗 BaseDialog">
      <div class="demo-line">
        <span class="demo-label">打开</span>
        <el-button size="small" type="primary" @click="bdBasicVisible = true">默认（拖动+最大化）</el-button>
        <el-button size="small" @click="bdLongVisible = true">长内容滚动</el-button>
        <el-button size="small" @click="bdCustomVisible = true">自定义按钮</el-button>
        <el-button size="small" @click="bdParamsVisible = true">官方参数透传</el-button>
        <el-button size="small" @click="bdAsyncVisible = true">异步确认 loading</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">按钮对齐</span>
        <el-radio-group v-model="bdFooterAlign" size="small">
          <el-radio-button label="left">左</el-radio-button>
          <el-radio-button label="center">中</el-radio-button>
          <el-radio-button label="right">右（默认）</el-radio-button>
        </el-radio-group>
        <el-button size="small" @click="bdAlignVisible = true">打开对齐 / 拖动边界演示</el-button>
        <el-switch v-model="bdDragOut" active-text="允许拖出屏幕" style="margin-left: 12px" />
      </div>
      <p class="demo-tip">
        默认弹窗可按住标题栏拖动、右上角或双击标题栏最大化/还原；最小化以 FLIP 飞行动画（从原位置平滑浓缩，不跳左上）停靠屏幕左下角（长标题省略），停靠条可拖拽、双击还原、X 真关闭，业务再次设 visible=true 也自动还原；多个最小化窗口纵向错位排放，释放遮罩后可继续操作页面；内容超长时弹窗体自身上下滚动。
        官方 props 已给常用默认（width=600px、top=15vh、点遮罩不关、append-to-body），业务传参即覆盖；
        标题/底栏带配色与分割线；按钮默认「取消 / 确定」emit cancel / confirm，任意关闭 emit close，#footer 插槽可完全自定义；
        footer-align 控制按钮左/中/右；drag-out-of-bounds 开关控制是否可拖出屏幕外（默认关，整窗限制在视口内）。
      </p>

      <!-- 1. 默认：拖动 + 最大化 + 取消/确认事件 -->
      <BaseDialog
        title="通用弹窗（默认）"
        :visible.sync="bdBasicVisible"
        width="560px"
        @cancel="say('cancel 事件：点了取消')"
        @confirm="handleBdBasicConfirm"
      >
        <p>按住标题栏可拖动；右上角「最小化」以 FLIP 动画从原位置平滑浓缩成紧凑标题条停靠左下角，停靠条可拖拽、<b>双击还原</b>、点 <b>X 真关闭</b>，业务再次设 visible=true 也自动还原；「最大化 / 还原」双击标题栏亦可。</p>
        <p>底部是默认的「取消 / 确定」：取消 emit <code>cancel</code> 并关闭，确定 emit <code>confirm</code>（不自动关，由业务决定）。</p>
        <el-divider />
        <p style="color: var(--color-text-secondary)">内容走默认插槽，可放任意表单、表格或说明。</p>
      </BaseDialog>

      <!-- 2. 长内容：body 内滚动；只留一个「关闭」按钮（showConfirm=false + cancelText） -->
      <BaseDialog
        title="长内容（body 内滚动）"
        :visible.sync="bdLongVisible"
        width="560px"
        top="6vh"
        :show-confirm="false"
        :cancel-text="BUTTON_TEXTS.CLOSE"
      >
        <p v-for="n in 40" :key="n">第 {{ n }} 行：内容超出视口高度时，弹窗体自身出现滚动条，标题与底部按钮固定不动。</p>
      </BaseDialog>

      <!-- 3. 自定义按钮：业务用 #footer 插槽决定按钮，插槽作用域提供 close/cancel/confirm -->
      <BaseDialog
        title="自定义底部按钮"
        :visible.sync="bdCustomVisible"
        width="520px"
      >
        <p>底部按钮完全由业务传入（#footer 插槽），默认按钮不再渲染。</p>
        <p style="color: var(--color-text-secondary)">插槽作用域暴露 <code>close</code> / <code>cancel</code> / <code>confirm</code> 供调用。</p>
        <template #footer="{ close }">
          <el-button size="small" @click="close">{{ BUTTON_TEXTS.CLOSE }}</el-button>
          <el-button size="small" @click="say('保存草稿（业务自定义）')">保存草稿</el-button>
          <el-button size="small" type="primary" @click="say('提交（业务自定义）'); close">提 交</el-button>
        </template>
      </BaseDialog>

      <!-- 4. 官方参数透传：关闭拖动/最大化、center、点遮罩不关、无 footer，仅 X 关闭并 emit close -->
      <BaseDialog
        title="官方参数透传"
        :visible.sync="bdParamsVisible"
        width="420px"
        top="8vh"
        center
        :draggable="false"
        :maximizable="false"
        :minimizable="false"
        :close-on-click-modal="true"
        :show-footer="false"
        @close="say('close 事件：弹窗已关闭')"
      >
        <p>本例 <code>:draggable="false"</code> <code>:maximizable="false"</code> <code>:minimizable="false"</code>：标题栏不可拖、无最大化/最小化按钮。</p>
        <p><code>center</code> 居中、<code>:close-on-click-modal="true"</code> 覆盖默认（默认点遮罩不关）、<code>:show-footer="false"</code> 无底部。</p>
        <p style="color: var(--color-text-secondary)">点遮罩或右上角 X 关闭，关闭时 emit <code>close</code>。</p>
      </BaseDialog>

      <!-- 5. 异步确认：confirmLoading 由业务控制，提交完成后自行关闭 -->
      <BaseDialog
        title="异步确认（loading）"
        :visible.sync="bdAsyncVisible"
        width="460px"
        :confirm-loading="bdSubmitting"
        @confirm="handleBdAsync"
      >
        <p>点「确定」触发 <code>confirm</code>，业务把 <code>confirm-loading</code> 置真模拟提交，1.2s 后关闭。</p>
        <p style="color: var(--color-text-secondary)">loading 期间确定按钮转圈且不可重复点击。</p>
      </BaseDialog>

      <!-- 6. 按钮对齐（左/中/右）+ 拖出屏幕开关，均随上方控件实时变化 -->
      <BaseDialog
        title="按钮对齐 / 拖动边界"
        :visible.sync="bdAlignVisible"
        width="480px"
        :footer-align="bdFooterAlign"
        :drag-out-of-bounds="bdDragOut"
      >
        <p>底部按钮对齐随上方单选实时变化：<code>footer-align</code> = {{ bdFooterAlign }}。</p>
        <p>「允许拖出屏幕」开关 = {{ bdDragOut ? '开' : '关' }}：{{ bdDragOut ? '可把弹窗拖出屏幕外' : '整窗限制在视口内，可贴边不出界（默认）' }}。</p>
      </BaseDialog>
    </PageContainer>

    <!-- 业务表单弹窗：用真实 formDialog mixin 演示新增、编辑、查看、审核、审批五种模式 -->
    <PageContainer title="业务表单弹窗 FormDialog（审核 / 审批）">
      <div class="demo-line">
        <span class="demo-label">打开模式</span>
        <el-button size="small" @click="openWorkflowDialog(DIALOG_MODES.ADD)">新增</el-button>
        <el-button size="small" @click="openWorkflowDialog(DIALOG_MODES.EDIT)">编辑</el-button>
        <el-button size="small" @click="openWorkflowDialog(DIALOG_MODES.VIEW)">查看</el-button>
        <el-button size="small" type="warning" @click="openWorkflowDialog(DIALOG_MODES.AUDIT)">审核</el-button>
        <el-button size="small" type="primary" @click="openWorkflowDialog(DIALOG_MODES.APPROVE)">审批</el-button>
      </div>
      <p class="demo-tip">
        新增/编辑可改基础资料；审核仅“审核意见”可编辑；审批仅“审批结果、审批意见”可编辑，审核意见只读回显；查看全部只读。
        标题、确认按钮和提交接口由 modeConfig 声明，所有提交仅打印到控制台，不请求后端。
      </p>
      <WorkflowFormDialog
        :visible.sync="dialogs.workflow.visible"
        :mode="dialogs.workflow.mode"
        :record="dialogs.workflow.record"
        @success="handleWorkflowSuccess"
      />
    </PageContainer>

    <!-- 通用抽屉 BaseDrawer：四向 / 底部拖拽调尺寸 / body 滚动 / 官方参数透传 / 默认与自定义按钮 / 事件 -->
    <PageContainer title="通用抽屉 BaseDrawer">
      <div class="demo-line">
        <span class="demo-label">打开</span>
        <el-button size="small" type="primary" @click="bdrBasicVisible = true">默认（右抽屉 + 拖拽调宽）</el-button>
        <el-button size="small" @click="bdrLongVisible = true">长内容滚动</el-button>
        <el-button size="small" @click="bdrCustomVisible = true">自定义按钮</el-button>
        <el-button size="small" @click="bdrParamsVisible = true">官方参数透传</el-button>
        <el-button size="small" @click="bdrAsyncVisible = true">异步确认 loading</el-button>
      </div>
      <div class="demo-line">
        <span class="demo-label">方向 / 尺寸</span>
        <el-radio-group v-model="bdrDirection" size="small">
          <el-radio-button label="rtl">右 rtl</el-radio-button>
          <el-radio-button label="ltr">左 ltr</el-radio-button>
          <el-radio-button label="ttb">下 ttb</el-radio-button>
          <el-radio-button label="btt">上 btt</el-radio-button>
        </el-radio-group>
        <el-button size="small" @click="bdrDirVisible = true">打开方向演示</el-button>
        <el-switch v-model="bdrResizable" active-text="允许拖拽调尺寸" style="margin-left: 12px" />
        <span class="demo-label" style="width: auto; margin-left: 12px">resize 事件：{{ bdrSizeText || '未调整' }}</span>
      </div>
      <div class="demo-line">
        <span class="demo-label">缩放停靠</span>
        <el-switch v-model="bdrMaximizable" active-text="允许最大化" style="margin-right: 12px" />
        <el-switch v-model="bdrMinimizable" active-text="允许最小化停靠" />
        <el-button size="small" @click="bdrZoomVisible = true">打开缩放 / 停靠演示</el-button>
        <el-button size="small" plain @click="bdrZoomVisible = true">再次打开（最小化时自动还原）</el-button>
      </div>
      <p class="demo-tip">
        默认右侧抽屉，沿内侧边缘（细高亮条）拖动即可调整尺寸，实时触发 resize 事件；内容超长时 body 自身滚动，标题与底栏固定。
        官方 props 已给常用默认（size=420px、点遮罩不关、append-to-body、锁背景滚动），业务传参即覆盖；
        标题/底栏带配色与分割线；按钮默认「取消 / 确定」emit cancel / confirm，任意关闭 emit close，#footer 插槽可完全自定义；
        footer-align 控制按钮左/中/右；resizable=false 关闭拖拽调尺寸。
      </p>

      <!-- 1. 默认：四向之一 + 拖拽调尺寸 + 取消/确认事件 -->
      <BaseDrawer
        title="通用抽屉（默认）"
        :visible.sync="bdrBasicVisible"
        @cancel="say('cancel 事件：点了取消')"
        @confirm="handleBdrBasicConfirm"
        @resize="onBdrSize"
      >
        <p>按住抽屉内侧边缘的细条拖动即可调整宽度（上下方向则调高度），实时触发 <code>resize</code> 事件，上方显示最新尺寸。</p>
        <p>底部是默认的「取消 / 确定」：取消 emit <code>cancel</code> 并关闭，确定 emit <code>confirm</code>（不自动关，由业务决定）。</p>
        <el-divider />
        <p style="color: var(--color-text-secondary)">内容走默认插槽，可放任意表单、表格或说明。</p>
      </BaseDrawer>

      <!-- 2. 长内容：body 内滚动；只留一个「关闭」按钮 -->
      <BaseDrawer
        title="长内容（body 内滚动）"
        :visible.sync="bdrLongVisible"
        size="480px"
        :show-confirm="false"
        :cancel-text="BUTTON_TEXTS.CLOSE"
      >
        <p v-for="n in 40" :key="n">第 {{ n }} 行：内容超出视口高度时，抽屉 body 自身出现滚动条，标题与底部按钮固定不动。</p>
      </BaseDrawer>

      <!-- 3. 自定义按钮：#footer 插槽作用域提供 close/cancel/confirm -->
      <BaseDrawer title="自定义底部按钮" :visible.sync="bdrCustomVisible" size="460px">
        <p>底部按钮完全由业务传入（#footer 插槽），默认按钮不再渲染。</p>
        <p style="color: var(--color-text-secondary)">插槽作用域暴露 <code>close</code> / <code>cancel</code> / <code>confirm</code> 供调用。</p>
        <template #footer="{ close }">
          <el-button size="small" @click="close">{{ BUTTON_TEXTS.CLOSE }}</el-button>
          <el-button size="small" @click="say('保存草稿（业务自定义）')">保存草稿</el-button>
          <el-button size="small" type="primary" @click="say('提交（业务自定义）'); close">提 交</el-button>
        </template>
      </BaseDrawer>

      <!-- 4. 官方参数透传：点遮罩关闭、无 footer、无尺寸拖拽，仅 X 关闭并 emit close -->
      <BaseDrawer
        title="官方参数透传"
        :visible.sync="bdrParamsVisible"
        size="380px"
        :close-on-click-modal="true"
        :resizable="false"
        :show-footer="false"
        @close="say('close 事件：抽屉已关闭')"
      >
        <p>本例 <code>:close-on-click-modal="true"</code> 覆盖默认（默认点遮罩不关）、<code>:show-footer="false"</code> 无底部、<code>:resizable="false"</code> 不能拖尺寸。</p>
        <p style="color: var(--color-text-secondary)">点遮罩或右上角 X 关闭，关闭时 emit <code>close</code>。</p>
      </BaseDrawer>

      <!-- 5. 异步确认：confirmLoading 由业务控制，提交完成后自行关闭 -->
      <BaseDrawer
        title="异步确认（loading）"
        :visible.sync="bdrAsyncVisible"
        size="460px"
        :confirm-loading="bdrSubmitting"
        @confirm="handleBdrAsync"
      >
        <p>点「确定」触发 <code>confirm</code>，业务把 <code>confirm-loading</code> 置真模拟提交，1.2s 后关闭。</p>
      </BaseDrawer>

      <!-- 6. 四向抽屉：direction 实时切换，尺寸拖拽手柄自动跟随方向 -->
      <BaseDrawer
        :title="`方向演示：${bdrDirection}`"
        :visible.sync="bdrDirVisible"
        :direction="bdrDirection"
        :resizable="bdrResizable"
        size="360px"
        @close="say('方向演示已关闭')"
      >
        <p>当前 <code>direction = {{ bdrDirection }}</code>，上面单选可实时切换方向后重新打开。</p>
        <p>rtl 从右出、ltr 从左出、ttb 从下出、btt 从上出；尺寸拖拽手柄贴在抽屉内侧边缘，随方向自动切换光标。</p>
        <p style="color: var(--color-text-secondary)">尺寸拖拽开关 = {{ bdrResizable ? '开' : '关' }}。</p>
      </BaseDrawer>

      <!-- 7. 放大缩小：最大化占满视口、最小化浓缩为标题条停靠抽屉所在边缘，释放遮罩后可继续操作页面 -->
      <BaseDrawer
        title="放大缩小 / 最小化停靠"
        :visible.sync="bdrZoomVisible"
        :maximizable="bdrMaximizable"
        :minimizable="bdrMinimizable"
        size="520px"
        @maximize="onBdrMaximize"
        @minimize="onBdrMinimize"
      >
        <p>标题栏右上角三枚按钮，顺序固定为「缩小 → 放大 → 关闭」：「放大 / 还原」占满视口（双击标题栏亦可），「缩小」浓缩成标题条<b>统一停靠屏幕右下角</b>。</p>
        <p>最小化位置与抽屉滑出方向（rtl/ltr/ttb/btt）无关，切换方向后仍停在右下；停靠条只保留一条标题栏（约 36px、无多余边距），按住标题栏可拖到屏幕任意位置。遮罩与背景滚动锁被释放，可继续操作页面其它内容。</p>
        <p><b>还原三种方式</b>：点停靠条上的还原图标、<b>双击停靠条标题栏</b>、或业务再次设置 <code>visible=true</code>（上面「再次打开」按钮）——最小化时业务侧 visible 会回到 false，因此再次打开能自动还原而非静默无反应。停靠条上的 <b>X 是真关闭</b>（退出停靠并通知业务），拖动/最小化/还原均用 FLIP 从当前视觉位置平滑过渡，不会先跳到左上角。默认多条自下而上堆叠，拖过的保持自定义位置。</p>
        <el-divider />
        <p>上方两个开关可实时关闭 <code>maximizable</code> / <code>minimizable</code>，关掉后对应按钮不再渲染。</p>
        <p style="color: var(--color-text-secondary)">事件：<code>maximize</code> / <code>minimize</code> 参数表示当前是否处于该状态。</p>
      </BaseDrawer>
    </PageContainer>

    <!-- SearchForm 查询组件能力演示：本地数据，覆盖时间粒度/快捷/默认值/禁用/隐藏/联动/树形/统一宽度/参数组装 -->
    <PageContainer title="查询表单 SearchForm">
      <SearchForm
        ref="demoSearch"
        :items="demoItems"
        :model="demoQuery"
        :show-rows="1"
        action-placement="bottom"
        @search="handleDemoSearch"
        @reset="handleDemoReset"
      />
      <div class="demo-line">
        <span class="demo-label">查询参数</span>
        <pre class="demo-params">{{ demoParamsText }}</pre>
      </div>
      <p class="demo-tip">
        点「查询」按 items 规则组装参数：丢空值、范围默认发数组（配 startProp/endProp 拆两键）、
        下拉/字典/树多选默认逗号拼接；「重置」回到 defaultValue 快照（时间预设如 today/last7days 自动算出日期）。
        隐藏项不渲染但值仍参与查询；联动父级变化清空子级；树严格多选父子互不连带；级联懒加载逐级查接口。
      </p>
    </PageContainer>

    <!-- 列表增删改查：SearchForm + DynamicTable + BaseDialog/BaseForm 封装组件，数据全在本地 -->
    <div class="app-card">
      <CollapseTransition :when="searchVisible">
        <SearchForm
          :items="searchItems"
          :model="query"
          :show-rows="1"
          @search="handleSearch"
          @reset="handleReset"
        />
      </CollapseTransition>

      <DynamicTable
        ref="table"
        :fetch-data="fetchPage"
        :default-columns="defaultColumns"
        :actions="rowActions"
        :max-actions="2"
        action-width="170"
        :search-visible.sync="searchVisible"
      >
        <template #toolbar="{ selection }">
          <el-button type="primary" icon="el-icon-plus" @click="handleAdd">新增</el-button>
          <el-button
            type="danger"
            icon="el-icon-delete"
            :disabled="!selection.length"
            @click="handleBatchDelete(selection)"
          >批量删除{{ selection.length ? `(${selection.length})` : '' }}</el-button>
          <el-button icon="el-icon-refresh-left" @click="handleResetData">重置数据</el-button>
          <el-button icon="el-icon-magic-stick" @click="handleRandom">造 10 条</el-button>
        </template>

        <template #col-category="{ row }">{{ categoryLabel(row.category) }}</template>
        <template #col-status="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '停用' }}
          </el-tag>
        </template>
        <template #col-enabled="{ row }">
          <el-switch v-model="row.enabled" @change="say(`「${row.name}」允许复制 = ${row.enabled}`)" />
        </template>
        <template #col-progress="{ row }">
          <el-progress :percentage="row.progress" :stroke-width="8" />
        </template>
        <template #col-rate="{ row }">
          <el-rate v-model="row.rate" :max="5" show-score :low-threshold="2" :high-threshold="4" />
        </template>
      </DynamicTable>

      <!-- 行内「更多」里的详情，走抽屉不打断列表 -->
      <el-drawer :title="`详情：${detail.name || ''}`" :visible.sync="detailVisible" size="380px">
        <div class="drawer-body">
          <p v-for="col in defaultColumns" :key="col.field" class="demo-line">
            <span class="demo-label">{{ col.label }}</span>
            <span>{{ detail[col.field] }}</span>
          </p>
        </div>
      </el-drawer>

      <!-- 配置式表单弹窗：BaseDialog 容器 + BaseForm 字段渲染 -->
      <BaseDialog
        :visible.sync="crudVisible"
        :title="form.id ? '编辑记录' : '新增记录'"
        width="620px"
        @confirm="submitForm"
      >
        <BaseForm
          ref="formRef"
          :model="form"
          :fields="formFields"
          :rules="formRules"
        />
      </BaseDialog>
    </div>

    <!-- 树面板 TreePanel：搜索 / 全部 / 展开折叠 / 收起 / 复选 / 自选节点渲染 / 方法调用 -->
    <PageContainer title="树面板 TreePanel">
      <div class="tree-demo" :class="{ 'is-tree-collapsed': treePanelCollapsed }">
        <TreePanel
          ref="treePanel"
          :data="treePanelData"
          node-key="id"
          node-label="label"
          icon-key="icon"
          :show-checkbox="treePanelCheckable"
          :collapsed.sync="treePanelCollapsed"
          :selected-key.sync="treePanelSelected"
          :checked-keys.sync="treePanelChecked"
          :default-expanded-keys="[1, 2]"
          width="260px"
          title="组织架构"
          filter-placeholder="搜索部门"
          @node-click="handleTreeNodeClick"
          @check="handleTreeCheck"
        >
          <template #toolbar>
            <el-tooltip content="切换复选" placement="top">
              <el-button type="text" :icon="treePanelCheckable ? 'el-icon-circle-check' : 'el-icon-circle-close'" @click="treePanelCheckable = !treePanelCheckable" />
            </el-tooltip>
          </template>
        </TreePanel>

        <div class="tree-demo__side">
          <div class="demo-line">
            <span class="demo-label">当前选中</span>
            <span>{{ treePanelSelected || '（全部）' }}</span>
          </div>
          <div v-if="treePanelCheckable" class="demo-line">
            <span class="demo-label">已勾选</span>
            <span>{{ treePanelChecked.join(', ') || '（空）' }}</span>
          </div>
          <div class="demo-line">
            <span class="demo-label">面板状态</span>
            <span>{{ treePanelCollapsed ? '已收起' : '展开中' }}</span>
          </div>
          <div class="tree-demo__ops">
            <el-button size="small" @click="treePanelOp('collapseAll')">折叠全部</el-button>
            <el-button size="small" @click="treePanelOp('expandAll')">展开全部</el-button>
            <el-button size="small" @click="treePanelOp('setSelected')">选中研发部</el-button>
            <el-button size="small" @click="treePanelOp('clearCurrent')">清空选中</el-button>
            <el-button size="small" @click="treePanelOp('subtreeKeys')">子树 keys</el-button>
            <el-button size="small" @click="treePanelOp('setCollapsed')">收起/展开</el-button>
          </div>
          <pre class="demo-params">{{ treePanelResult }}</pre>
          <p class="demo-tip">
            搜索按 label 过滤并自动展开命中节点；「全部」清空选中；工具栏可切复选；
            头部按钮展开/折叠/收起面板，右侧按钮直接调组件方法（getSelectedNode / getSubtreeKeys 等）。
          </p>
        </div>
      </div>
    </PageContainer>

    <!-- 通用文件上传 FileUploader：三种布局 / 按钮配置 / 只读态 / 预览方式 / 图片裁剪 -->
    <PageContainer title="通用文件上传 FileUploader">
      <div class="demo-line demo-upload-line">
        <span class="demo-label">列表布局</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.list"
            value-format="objects"
            business-type="demo"
            :show-limit-tip="false"
            :buttons="[{ key: 'upload', text: '上传' }, { key: 'template', text: '下载模板' }, 'preview', 'download', 'delete']"
            template-name="数据填报模板.txt"
            :upload-request="demoUpload"
            :download-request="demoDownload"
            :preview-request="demoPreview"
            :delete-request="demoDelete"
            :template-request="demoTemplate"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">行内布局</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.inline"
            value-format="objects"
            layout="inline"
            :buttons="[{ key: 'upload', text: '选择文件' }, 'preview', { key: 'download', text: '保存到本地' }, 'delete']"
            :upload-request="demoUpload"
            :download-request="demoDownload"
            :preview-request="demoPreview"
            :delete-request="demoDelete"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">只读查看</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.readonly"
            value-format="objects"
            read-only
            :buttons="['upload', 'template', 'preview', 'download', 'delete']"
            :download-request="demoDownload"
            :preview-request="demoPreview"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">图片卡片</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.images"
            value-format="objects"
            layout="card"
            image
            croppable
            accept="image/*"
            :limit="6"
            :buttons="['upload', 'preview', 'download', 'delete']"
            :upload-request="demoUpload"
            :download-request="demoDownload"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">新窗口预览</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.window"
            value-format="objects"
            layout="inline"
            preview-mode="window"
            file-action-mode="icon"
            :buttons="['upload', 'preview', 'download', 'delete']"
            :upload-request="demoUpload"
            :download-request="demoDownload"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">kkFileView</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.kk"
            value-format="objects"
            layout="inline"
            preview-mode="kk"
            kk-base="https://kkfileview.example.com/onlinePreview"
            :buttons="['preview', 'download']"
            :download-request="demoDownload"
          />
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">业务字段绑定</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.form.attachmentIds"
            :resolve-request="demoResolveFiles"
            :upload-request="demoUpload"
            :download-request="demoDownload"
            :preview-request="demoPreview"
            :delete-request="demoDelete"
            :buttons="[{ key: 'upload', text: '上传' }, { key: 'custom', text: '设置展示指标', type: 'warning' }, { key: 'indicator', text: '展示指标', icon: 'el-icon-data-analysis', scope: 'file' }]"
            @action="handleFileAction"
          >
            <template #button-custom="{ action }">
              <el-button size="small" type="warning" @click="handleFileAction(action.key, [])">{{ action.text }}</el-button>
            </template>
            <template #actions="{ files, getFileObjects }">
              <el-button size="small" plain @click="handleFileAction('files:' + files.length, getFileObjects())">查看文件对象</el-button>
            </template>
          </FileUploader>
          <div class="demo-bind__value">绑定值：<code>{{ fileDemo.form.attachmentIds || '（空）' }}</code>（逗号分隔 id，可直接存业务表）</div>
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">详情回显</span>
        <div class="demo-upload">
          <FileUploader
            v-model="fileDemo.detailIds"
            read-only
            :resolve-request="demoResolveFiles"
            :download-request="demoDownload"
            :preview-request="demoPreview"
          />
          <div class="demo-bind__value">仅传 id：<code>{{ fileDemo.detailIds }}</code>，组件自动批量查询回显文件名/大小</div>
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">仅上传</span>
        <div class="demo-upload">
          <FileUploader
            :buttons="['upload']"
            :show-file-list="false"
            :show-limit-tip="false"
            :upload-request="demoUpload"
            @uploaded="files => handleFileAction('uploaded:' + files.length, files)"
          />
          <div class="demo-bind__value">
            <code>show-file-list=false</code> 时不展示文件信息/空占位，上传成功只抛 <code>@uploaded</code>；
            <code>show-limit-tip</code> 控制数量大小提示（列表布局示例已关闭）。
          </div>
        </div>
      </div>
      <div class="demo-line demo-upload-line">
        <span class="demo-label">独立预览</span>
        <div class="demo-upload">
          <div class="demo-preview-buttons">
            <el-button size="small" type="primary" plain @click="openDemoPreviewById">按文件 id 预览</el-button>
            <el-button size="small" plain @click="openDemoPreviewByUrl">按 url 预览</el-button>
          </div>
          <FilePreview
            ref="demoFilePreview"
            :preview-request="demoPreview"
            :download-request="demoDownload"
          />
          <div class="demo-bind__value">
            独立组件 <code>FilePreview</code> 支持 <code>file-id</code> / <code>url</code> / <code>file</code> 及 <code>open(source)</code>；
            也可用 <code>:visible.sync</code> 受控调用。
          </div>
        </div>
      </div>
      <p class="demo-tip">
        上传/下载/预览/删除/回显全部用本地数据模拟，不调后端；默认 v-model 输出逗号分隔 id 字符串，传入 id 字符串即自动回显；
        文件行按钮统一为 BaseButton 文字按钮（默认图标+文字，file-action-mode 可切仅图标/仅文字）；
        按钮数组控制顺序/文案/显隐，scope 决定放工具栏还是文件行，自定义 key 触发 @action，也可用 #button-xxx / #file-button-xxx / #actions 插槽；
        show-file-list=false 可退化为纯上传按钮（成功后不展示文件），show-limit-tip 控制数量/大小提示；
        图片卡片支持裁剪，预览由独立组件 FilePreview 承担，支持弹窗 / 新窗口 / kkFileView，也可单独传 file-id / url 使用；
        预览默认不显示文件名/大小信息条（show-meta 可开启），图片支持缩放 / 旋转 / 还原。
      </p>
    </PageContainer>
  </div>
</template>

<script>
import WorkflowFormDialog, { WORKFLOW_DEMO_RECORD } from './WorkflowFormDialog.vue'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import { DIALOG_MODES } from '@/config'
import { cascaderLazyLoad } from '@/utils/cascader'
import { cleanParams } from '@/utils'

/** FileUploader 演示用文件元数据：模拟通用 /system/file/get/batch 的回显结果 */
const DEMO_FILE_META = {
  'demo-1': { id: 'demo-1', originalName: '数据填报指标.xlsx', fileSize: 20480, mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' },
  'demo-2': { id: 'demo-2', originalName: '打击劣质低价数据及成效表.xlsx', fileSize: 15360, mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' },
  'demo-3': { id: 'demo-3', originalName: '部署文件.zip', fileSize: 307200, mimeType: 'application/zip' },
  'demo-4': { id: 'demo-4', originalName: '效果说明.pdf', fileSize: 102400, mimeType: 'application/pdf', url: 'https://example.com/demo.pdf' },
  'demo-5': { id: 'demo-5', originalName: '在线文档.docx', fileSize: 81920, mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', url: 'https://example.com/files/demo.docx' },
  'demo-img': { id: 'demo-img', originalName: '示例图片.png', fileSize: 40960, mimeType: 'image/png', url: "data:image/svg+xml;charset=utf-8,%3Csvg xmlns='http://www.w3.org/2000/svg' width='240' height='160'%3E%3Crect width='240' height='160' fill='%234090ff'/%3E%3C/svg%3E" }
}

const CATEGORIES = [
  { label: '前端', value: 'fe' },
  { label: '后端', value: 'be' },
  { label: '数据', value: 'data' },
  { label: '运维', value: 'ops' }
]

/* SearchForm 演示用本地数据：省市区联动 + 级联 + 部门树，全程不调接口 */
const PROVINCES = [
  { label: '浙江省', value: 'zj' },
  { label: '江苏省', value: 'js' }
]
const CITIES = {
  zj: [{ label: '杭州市', value: 'hz' }, { label: '宁波市', value: 'nb' }],
  js: [{ label: '南京市', value: 'nj' }, { label: '苏州市', value: 'sz' }]
}
const DISTRICTS = {
  hz: [{ label: '西湖区', value: 'xh' }, { label: '滨江区', value: 'bj' }],
  nb: [{ label: '海曙区', value: 'hs' }],
  nj: [{ label: '鼓楼区', value: 'gl' }],
  sz: [{ label: '姑苏区', value: 'gs' }]
}
const AREA_TREE = [
  {
    value: 'zj', label: '浙江省', children: [
      { value: 'hz', label: '杭州市', children: [{ value: 'xh', label: '西湖区' }, { value: 'bj', label: '滨江区' }] },
      { value: 'nb', label: '宁波市', children: [{ value: 'hs', label: '海曙区' }] }
    ]
  },
  {
    value: 'js', label: '江苏省', children: [
      { value: 'nj', label: '南京市', children: [{ value: 'gl', label: '鼓楼区' }] }
    ]
  }
]
const DEPT_TREE = [
  {
    id: 1, label: '总公司', children: [
      { id: 2, label: '研发部', children: [{ id: 3, label: '前端组' }, { id: 4, label: '后端组' }] },
      { id: 5, label: '市场部' }
    ]
  }
]

/** 模拟「按父值逐级查接口」：根级查省，选省查市，选市查区（真实项目换成 areaApi.list 即可） */
function fetchAreaChildren(parentCode) {
  return new Promise(resolve => {
    setTimeout(() => {
      if (!parentCode) resolve(PROVINCES)
      else if (CITIES[parentCode]) resolve(CITIES[parentCode])
      else if (DISTRICTS[parentCode]) resolve(DISTRICTS[parentCode])
      else resolve([])
    }, 300)
  })
}

/** 本地造数：不依赖后端，刷新页面即回原始数据 */
function buildRows(offset = 0, count = 46) {
  const names = ['订单中心', '用户中心', '结算服务', '报表平台', '网关集群', '风控引擎', '消息推送，提供基础的 CRUD 接口（分页查询、列表查询、单个查询、根据 ID 查询、批量查询', '配置中心']
  return Array.from({ length: count }, (_, i) => {
    const seq = offset + i + 1
    return {
      id: seq,
      name: `${names[seq % names.length]}-${String(seq).padStart(2, '0')}`,
      code: `DEMO-${String(seq).padStart(3, '0')}`,
      category: CATEGORIES[seq % CATEGORIES.length].value,
      status: seq % 4 === 0 ? '1' : '0',
      enabled: seq % 3 !== 0,
      level: (seq % 9) + 1,
      progress: (seq * 17) % 101,
      rate: (seq % 5) + 1,
      amount: ((seq * 137) % 9000) + 100,
      effectTime: `2026-${String((seq % 12) + 1).padStart(2, '0')}-${String((seq % 28) + 1).padStart(2, '0')}`,
      remark: seq % 5 === 0 ? '这是一条带备注的记录，用于验证超长文本的 tooltip 截断效果。' : ''
    }
  })
}

export default {
  name: 'SysDemo',
  components: { WorkflowFormDialog },
  mixins: [dialogRegistryMixin],
  data() {
    return {
      /** 工作流弹窗状态与本地演示记录 */
      dialogs: { workflow: createDialogState() },
      workflowRecord: { ...WORKFLOW_DEMO_RECORD },
      /** FileUploader 演示数据：本地造数，刷新页面恢复 */
      fileDemo: {
        list: [DEMO_FILE_META['demo-1']],
        inline: [DEMO_FILE_META['demo-2']],
        readonly: [DEMO_FILE_META['demo-3']],
        images: [DEMO_FILE_META['demo-img']],
        window: [DEMO_FILE_META['demo-4']],
        kk: [DEMO_FILE_META['demo-5']],
        /** 业务表单字段：组件 v-model 直接绑定逗号分隔 id 字符串 */
        form: { attachmentIds: 'demo-1,demo-2' },
        /** 详情回显：只有 id 字符串，组件自动批量查询显示文件名 */
        detailIds: 'demo-1,demo-3'
      },
      /** TreePanel 演示数据：复用部门树并补图标/禁用态字段 */
      treePanelData: [
        {
          id: 1, label: '总公司', icon: 'el-icon-office-building', children: [
            {
              id: 2, label: '研发部', icon: 'el-icon-s-platform', children: [
                { id: 3, label: '前端组', icon: 'el-icon-monitor' },
                { id: 4, label: '后端组', icon: 'el-icon-server' },
                { id: 41, label: '测试组（停用）', icon: 'el-icon-warning-outline', disabled: true }
              ]
            },
            { id: 5, label: '市场部', icon: 'el-icon-s-promotion' },
            { id: 6, label: '财务部（停用）', icon: 'el-icon-wallet', disabled: true }
          ]
        }
      ],
      treePanelSelected: 2,
      treePanelChecked: [3, 5],
      treePanelCheckable: true,
      treePanelCollapsed: false,
      treePanelResult: '点右侧按钮查看方法返回值',
      btnLoading: false,
      // 弹层显隐
      basicVisible: false,
      formVisible: false,
      fullVisible: false,
      longVisible: false,
      drawerVisible: false,
      nestedVisible: false,
      // BaseDialog 演示显隐
      bdBasicVisible: false,
      bdLongVisible: false,
      bdCustomVisible: false,
      bdParamsVisible: false,
      bdAsyncVisible: false,
      bdSubmitting: false,
      bdAlignVisible: false,
      bdFooterAlign: 'right',
      bdDragOut: false,
      // BaseDrawer 演示显隐 / 方向 / 尺寸拖拽
      bdrBasicVisible: false,
      bdrLongVisible: false,
      bdrCustomVisible: false,
      bdrParamsVisible: false,
      bdrAsyncVisible: false,
      bdrDirVisible: false,
      bdrSubmitting: false,
      bdrDirection: 'rtl',
      bdrResizable: true,
      bdrSizeText: '',
      bdrMaximizable: true,
      bdrMinimizable: true,
      bdrZoomVisible: false,
      manual: { name: '', email: '', remark: '' },
      manualRules: {
        name: [
          { required: true, message: '请输入名称', trigger: 'blur' },
          { min: 2, max: 20, message: '长度 2-20 个字符', trigger: 'blur' }
        ],
        email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
      },
      // 查询区显隐（DynamicTable 工具栏放大镜切换）
      searchVisible: true,
      query: { keyword: '', category: '', status: '', effectRange: [] },
      searchItems: [
        { prop: 'keyword', label: '关键字', placeholder: '名称或编码' },
        { prop: 'category', label: '分类', type: 'select', options: CATEGORIES },
        { prop: 'status', label: '状态', type: 'select', options: [{ label: '启用', value: '0' }, { label: '停用', value: '1' }] },
        { prop: 'effectRange', label: '生效日期', type: 'daterange', width: '260px' }
      ],
      /* SearchForm 能力演示：model 与 items 一一对应，初始值由 defaultValue / 空值规则补齐 */
      demoQuery: {},
      demoParams: {},
      demoItems: [
        // 单时间：date / datetime 与其它框同宽（默认 180px），快捷默认不开、显式 true 才注入
        { prop: 'createDate', label: '日期', type: 'date', shortcuts: true },
        { prop: 'createTime', label: '日期时间', type: 'datetime', shortcuts: true },
        { prop: 'year', label: '年份', type: 'year' },
        // 时间范围：宽度按类型放大，日期 260 / 日期时间 360
        { prop: 'dateRange', label: '日期范围', type: 'daterange', shortcuts: true },
        { prop: 'timeRange', label: '时间范围', type: 'datetimerange', shortcuts: true },
        { prop: 'monthRange', label: '月范围', type: 'monthrange' },
        // 默认值 / 单个宽度 / 禁用 / 只读 / 隐藏
        { prop: 'keyword', label: '关键字', placeholder: '统一默认宽度' },
        { prop: 'level', label: '优先级', type: 'number', defaultValue: 3, width: 120 },
        { prop: 'category', label: '分类', type: 'select', defaultValue: 'fe', options: CATEGORIES },
        { prop: 'disabledSel', label: '禁用', type: 'select', defaultValue: '0', disabled: true, options: [{ label: '启用', value: '0' }, { label: '停用', value: '1' }] },
        { prop: 'readonly', label: '只读', defaultValue: '不可修改', readonly: true },
        { prop: 'hiddenField', label: '隐藏项', defaultValue: 'hidden-value', hidden: true },
        // 联动：市随省变、区随市变，父级变化自动清空子级；options 为函数远程加载（这里用本地 Promise 模拟）
        { prop: 'province', label: '省', type: 'select', options: () => Promise.resolve(PROVINCES) },
        { prop: 'city', label: '市', type: 'select', deps: ['province'], options: model => Promise.resolve(CITIES[model.province] || []) },
        { prop: 'district', label: '区', type: 'select', deps: ['city'], options: model => Promise.resolve(DISTRICTS[model.city] || []) },
        // 级联（省市区一体）与树形单选 / 多选
        { prop: 'area', label: '级联', type: 'cascader', options: AREA_TREE },
        { prop: 'dept', label: '部门单选', type: 'tree', options: DEPT_TREE, filterable: true },
        { prop: 'depts', label: '部门多选', type: 'tree', multiple: true, options: DEPT_TREE },
        // 范围拆键：对应后端 GE + LE 两个独立字段
        { prop: 'effectRange', label: '生效拆键', type: 'daterange', startProp: 'effectStart', endProp: 'effectEnd' },
        // 多选默认逗号拼接 + 逗号串默认值回显（select / dict / tree 同此机制）
        { prop: 'tags', label: '标签多选', type: 'select', multiple: true, collapseTags: true, defaultValue: 'fe,be', options: CATEGORIES },
        // 树严格多选：选上级不连带下级、选满下级也不连带上级，值默认逗号拼接
        { prop: 'deptStrict', label: '部门严格多选', type: 'tree', multiple: true, checkStrictly: true, defaultValue: [3, 4], options: DEPT_TREE },
        // 时间默认值预设：today / last7days / thisMonth，也支持函数与显式自定义
        { prop: 'presetDate', label: '默认今天', type: 'date', defaultValue: 'today', shortcuts: true },
        { prop: 'presetRange', label: '默认近7天', type: 'daterange', defaultValue: 'last7days', shortcuts: true },
        { prop: 'presetMonth', label: '默认本月', type: 'month', defaultValue: 'thisMonth' },
        { prop: 'presetCustom', label: '自定义默认', type: 'date', defaultValue: '2026-01-01' },
        // 级联懒加载：逐级查接口（这里用本地 Promise 模拟），leafLevel=3 到区为止
        { prop: 'lazyArea', label: '级联懒加载', type: 'cascader', lazyLoad: cascaderLazyLoad(fetchAreaChildren, { leafLevel: 3 }) }
      ],
      // 无 page-key：DynamicTable 直接用这份前端列，不发列配置请求
      defaultColumns: [
        { field: 'name', label: '名称', minWidth: 140, align: 'center' },
        { field: 'code', label: '编码', minWidth: 110, align: 'center' },
        { field: 'category', label: '分类', minWidth: 90 },
        { field: 'status', label: '状态', minWidth: 90 },
        { field: 'enabled', label: '允许复制', minWidth: 90 },
        { field: 'progress', label: '完成度', minWidth: 140 },
        { field: 'rate', label: '评分', minWidth: 150 },
        { field: 'level', label: '优先级', minWidth: 80 },
        { field: 'amount', label: '金额', minWidth: 100 },
        { field: 'effectTime', label: '生效日期', minWidth: 110 },
        { field: 'remark', label: '备注', minWidth: 160, align: 'center' }
      ],
      rows: buildRows(),
      seq: 46,
      detailVisible: false,
      detail: {},
      /**
       * 声明式行内操作（DynamicTable 的 actions 配置）：
       * 平铺 :max-actions=2，其余自动进「更多」；show 为 false 的不计数，
       * 所以「复制」只在允许复制的行出现，不会留下一排空位。
       */
      rowActions: [
        { label: '编辑', icon: 'el-icon-edit', onClick: row => this.handleEdit(row) },
        { label: '复制', icon: 'el-icon-document-copy', show: row => row.enabled, onClick: row => this.handleCopy(row) },
        { label: '详情', icon: 'el-icon-view', onClick: row => this.handleDetail(row) },
        {
          label: row => (row.status === '0' ? '停用' : '启用'),
          key: 'toggle',
          icon: 'el-icon-refresh',
          onClick: row => this.toggleStatus(row)
        },
        { label: '导出该行', icon: 'el-icon-download', onClick: row => this.$message.info(`导出 ${row.code}（演示，不下载）`) },
        { label: '删除', key: 'del', danger: true, onClick: row => this.handleDelete(row) }
      ],
      crudVisible: false,
      form: {},
      formFields: [
        { prop: 'name', label: '名称', placeholder: '请输入名称' },
        { prop: 'code', label: '编码', placeholder: 'DEMO-000', disabled: f => !!f.id },
        { prop: 'category', label: '分类', type: 'select', options: CATEGORIES },
        { prop: 'framework', label: '技术栈', placeholder: '仅分类=前端时显示', hidden: f => f.category !== 'fe' },
        { prop: 'level', label: '优先级', type: 'number', min: 1, max: 9 },
        { prop: 'amount', label: '金额', type: 'number', min: 0, max: 999999 },
        { prop: 'status', label: '状态', type: 'radio', options: [{ label: '启用', value: '0' }, { label: '停用', value: '1' }] },
        { prop: 'enabled', label: '允许复制', type: 'switch', activeValue: true, inactiveValue: false },
        { prop: 'effectTime', label: '生效日期', type: 'date' },
        { prop: 'remark', label: '备注', type: 'textarea', rows: 2 }
      ],
      formRules: {
        name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
        code: [
          { required: true, message: '请输入编码', trigger: 'blur' },
          { pattern: /^[A-Za-z]+-\d+$/, message: '形如 DEMO-001', trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    demoParamsText() {
      return JSON.stringify(this.demoParams, null, 2)
    }
  },
  methods: {
    /* ---------------- FileUploader 演示：本地模拟四类请求，不发后端 ---------------- */
    demoUpload(formData) {
      const raw = formData.get('file')
      return new Promise(resolve => {
        setTimeout(() => resolve({
          data: {
            id: `demo-${Date.now()}-${Math.round(Math.random() * 1000)}`,
            originalName: raw.name,
            size: raw.size,
            url: URL.createObjectURL(raw)
          }
        }), 300)
      })
    },
    demoDownload(file) {
      return Promise.resolve(new Blob([`演示下载内容：${file.originalName}`], { type: 'text/plain;charset=utf-8' }))
    },
    demoPreview(file) {
      return Promise.resolve(new Blob([`演示预览内容：${file.originalName}`], { type: 'text/plain;charset=utf-8' }))
    },
    demoDelete() {
      return Promise.resolve(true)
    },
    demoTemplate() {
      return Promise.resolve(new Blob(['演示模板内容'], { type: 'text/plain;charset=utf-8' }))
    },
    /** 模拟 /system/file/get/batch：按 id 返回元数据，组件据此回显文件名/大小 */
    demoResolveFiles(ids) {
      return Promise.resolve(ids.map(id => DEMO_FILE_META[id]).filter(Boolean))
    },
    /** 自定义按钮事件：业务自行处理 */
    handleFileAction(key, files) {
      this.$message.info(`自定义动作 ${key}，当前 ${files.length} 个文件`)
    },
    /** 独立 FilePreview：按文件 id（走 previewRequest 返回 Blob）预览 */
    openDemoPreviewById() {
      this.$refs.demoFilePreview.open({
        id: 'demo-preview-id',
        originalName: '独立预览示例.txt',
        fileSize: 1024
      })
    },
    /** 独立 FilePreview：按直链 url 预览 */
    openDemoPreviewByUrl() {
      this.$refs.demoFilePreview.open({
        url: DEMO_FILE_META['demo-img'].url,
        originalName: '示例图片.png',
        mimeType: 'image/png',
        fileSize: 40960
      })
    },
    /* ---------------- TreePanel 演示 ---------------- */
    /** 节点点击：右侧展示选中节点信息 */
    handleTreeNodeClick(node) {
      this.treePanelResult = `node-click: ${node.label} (id=${node.id})`
    },
    /** 复选变化：右侧展示勾选结果 */
    handleTreeCheck(data, state) {
      this.treePanelResult = `check: ${data.label} -> [${state.checkedKeys.join(', ')}]`
    },
    /** 调组件方法并在右侧展示返回值 */
    treePanelOp(op) {
      const tree = this.$refs.treePanel
      if (!tree) return
      switch (op) {
        case 'collapseAll': tree.collapseAll(); this.treePanelResult = 'collapseAll() 已折叠全部'; break
        case 'expandAll': tree.expandAll(true); this.treePanelResult = 'expandAll(true) 已展开全部'; break
        case 'setSelected': tree.setSelected(2); this.treePanelResult = 'setSelected(2) -> ' + JSON.stringify(tree.getSelectedNode()); break
        case 'clearCurrent': tree.clearCurrent(); this.treePanelResult = 'clearCurrent() 已清空'; break
        case 'subtreeKeys': this.treePanelResult = 'getSubtreeKeys(1) -> [' + tree.getSubtreeKeys(1).join(', ') + ']'; break
        case 'setCollapsed': this.treePanelCollapsed = !this.treePanelCollapsed; this.treePanelResult = 'collapsed -> ' + this.treePanelCollapsed; break
      }
    },
    /** 列宽合计已超容器，可顺带验证固定列与横向滚动 */
    categoryLabel(value) {
      const item = CATEGORIES.find(c => c.value === value)
      return item ? item.label : value
    },
    say(msg) {
      this.$message({ message: String(msg), type: 'success' })
    },
    delayLoad() {
      this.btnLoading = true
      setTimeout(() => { this.btnLoading = false }, 1500)
    },
    msg(type) {
      this.$message({ type, message: `这是一条 ${type} 提示` })
    },
    msgHtml() {
      this.$message({
        dangerouslyUseHTMLString: true,
        type: 'warning',
        showClose: true,
        duration: 0,
        message: '<b>HTML 内容</b><br>duration 0 = 不自动关闭'
      })
    },
    msgOnce() {
      this.$message({ message: '重复调用只保留一条', duration: 2000 })
      this.$message({ message: '重复调用只保留一条', duration: 2000 })
    },
    notify(type) {
      this.$notify({ type, title: '标题', message: `notification 的 ${type} 样式`, duration: 2000 })
    },
    notifyBottom() {
      this.$notify({
        type: 'info',
        title: '左下角常驻',
        message: 'position 决定出现位置，duration 0 不自动关闭。',
        position: 'bottom-left',
        duration: 0
      })
    },
    doAlert() {
      this.$alert('只有提示，没有选择。', 'alert', { confirmButtonText: '知道了' })
    },
    doConfirm() {
      this.$confirm('确定执行该操作？', 'confirm', { type: 'warning' })
        .then(() => this.$message.success('已确认'))
        .catch(() => this.$message.info('已取消'))
    },
    doConfirmDanger() {
      this.$confirm('showCancelButton=false，只能点确定。', '危险确认', {
        type: 'error',
        showCancelButton: false,
        confirmButtonText: '我已知晓'
      }).catch(() => {})
    },
    doPrompt() {
      this.$prompt('输入 3-10 位名称', 'prompt', {
        inputPattern: /^.{3,10}$/,
        inputErrorMessage: '长度需为 3-10 位',
        inputValue: 'abc'
      }).then(({ value }) => this.$message.success(`输入：${value}`)).catch(() => this.$message.info('已取消'))
    },
    doLoading() {
      const loading = this.$loading({ lock: true, text: '处理中，请稍候…' })
      setTimeout(() => loading.close(), 2000)
    },
    openFormDialog() {
      this.manual = { name: '', email: '', remark: '' }
      this.formVisible = true
      this.$nextTick(() => this.$refs.manualForm && this.$refs.manualForm.clearValidate())
    },
    submitManual() {
      this.$refs.manualForm.validate(valid => {
        if (!valid) {
          this.$message.error('校验未通过')
          return
        }
        this.$message.success(`通过：${this.manual.name}`)
        this.formVisible = false
      })
    },

    /* ------------------------- FormDialog 工作流演示 ------------------------- */
    openWorkflowDialog(mode) {
      this.openDialog('workflow', {
        mode,
        record: mode === DIALOG_MODES.ADD ? null : this.workflowRecord
      })
    },
    handleWorkflowSuccess() {
      this.closeDialog('workflow')
    },

    /* ------------------------- BaseDialog 演示 ------------------------- */
    handleBdBasicConfirm() {
      this.say('confirm 事件：点了确定')
      this.bdBasicVisible = false
    },
    handleBdAsync() {
      this.bdSubmitting = true
      setTimeout(() => {
        this.bdSubmitting = false
        this.bdAsyncVisible = false
        this.$message.success('提交完成（异步确认后关闭）')
      }, 1200)
    },

    /* ------------------------- BaseDrawer 演示 ------------------------- */
    handleBdrBasicConfirm() {
      this.say('confirm 事件：点了确定')
      this.bdrBasicVisible = false
    },
    handleBdrAsync() {
      this.bdrSubmitting = true
      setTimeout(() => {
        this.bdrSubmitting = false
        this.bdrAsyncVisible = false
        this.$message.success('提交完成（异步确认后关闭）')
      }, 1200)
    },
    onBdrSize(size) {
      // resize 事件高频触发，只更新展示文本，不弹 message
      this.bdrSizeText = size + 'px'
    },
    onBdrMaximize(on) {
      this.say(on ? 'maximize 事件：已最大化' : 'maximize 事件：已还原')
    },
    onBdrMinimize(on) {
      this.say(on ? 'minimize 事件：已停靠' : 'minimize 事件：已还原')
    },

    /* ------------------------- 本地列表增删改查 ------------------------- */
    /** 代替接口：过滤 + 切片 + 200ms 延时，返回与后端 IPage 同形的结构 */
    fetchPage({ pageNum, pageSize, params }) {
      const list = this.rows.filter(row => {
        if (params.keyword && !`${row.name}${row.code}`.includes(params.keyword)) return false
        if (params.category && row.category !== params.category) return false
        if (params.status && row.status !== params.status) return false
        if (params.effectRange && params.effectRange.length === 2) {
          if (row.effectTime < params.effectRange[0] || row.effectTime > params.effectRange[1]) return false
        }
        return true
      })
      const start = (pageNum - 1) * pageSize
      return new Promise(resolve => {
        setTimeout(() => resolve({
          code: 200,
          data: { records: list.slice(start, start + pageSize), total: list.length }
        }), 200)
      })
    },
    handleSearch() {
      this.$refs.table.search(cleanParams(this.query))
    },
    handleReset() {
      this.query = { keyword: '', category: '', status: '', effectRange: [] }
      this.handleSearch()
    },
    /* SearchForm 演示：getParams 按 items 规则组装，直观看到范围数组 / 拆键 / 隐藏项 */
    handleDemoSearch() {
      this.demoParams = this.$refs.demoSearch.getParams()
    },
    handleDemoReset() {
      this.demoParams = this.$refs.demoSearch.getParams()
    },
    handleAdd() {
      this.form = { status: '0', enabled: true, level: 1, progress: 0, rate: 5, amount: 0, category: 'fe' }
      this.crudVisible = true
    },
    handleEdit(row) {
      this.form = { ...row }
      this.crudVisible = true
    },
    submitForm() {
      this.$refs.formRef.validate(valid => {
        if (valid) this.handleSubmit()
      })
    },
    handleSubmit() {
      const form = this.form
      if (form.id) {
        const index = this.rows.findIndex(r => r.id === form.id)
        if (index !== -1) this.rows.splice(index, 1, { ...this.rows[index], ...form })
        this.$message.success('修改成功')
      } else {
        this.seq += 1
        this.rows.unshift({ ...form, id: this.seq, code: form.code || `DEMO-${String(this.seq).padStart(3, '0')}` })
        this.$message.success('新增成功')
      }
      this.crudVisible = false
      this.$refs.table.refresh()
    },
    handleCopy(row) {
      this.seq += 1
      this.rows.unshift({ ...row, id: this.seq, name: `${row.name}-副本`, code: `DEMO-${String(this.seq).padStart(3, '0')}` })
      this.$message.success('已复制一条')
      this.$refs.table.refresh()
    },
    handleDetail(row) {
      this.detail = { ...row }
      this.detailVisible = true
    },
    toggleStatus(row) {
      row.status = row.status === '0' ? '1' : '0'
      this.$message.success(`「${row.name}」已${row.status === '0' ? '启用' : '停用'}`)
    },
    handleDelete(row) {
      this.$confirm(`删除「${row.name}」？`, '提示', { type: 'warning' })
        .then(() => {
          this.rows = this.rows.filter(r => r.id !== row.id)
          this.$message.success('删除成功')
          this.$refs.table.refresh()
        })
        .catch(() => {})
    },
    handleBatchDelete(selection) {
      this.$confirm(`删除选中的 ${selection.length} 条？`, '提示', { type: 'warning' })
        .then(() => {
          const ids = selection.map(r => r.id)
          this.rows = this.rows.filter(r => !ids.includes(r.id))
          this.$message.success(`已删除 ${ids.length} 条`)
          this.$refs.table.refresh()
        })
        .catch(() => {})
    },
    handleResetData() {
      this.rows = buildRows()
      this.seq = 46
      this.$refs.table.search({})
      this.$message.success('数据已重置（仅组件内存，刷新页面同样还原）')
    },
    handleRandom() {
      this.rows = buildRows(this.seq, 10).concat(this.rows)
      this.seq += 10
      this.$refs.table.refresh()
      this.$message.success('已在顶部插入 10 条')
    }
  }
}
</script>

<style lang="scss" scoped>
.demo-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  min-height: 40px;
  padding: 4px 0;

  & + .demo-line {
    border-top: 1px dashed var(--color-border-light);
  }
}
.demo-label {
  flex-shrink: 0;
  width: 96px;
  font-size: 13px;
  color: var(--color-text-secondary);
}
.demo-group {
  margin-left: 10px;
}
.demo-upload-line {
  align-items: flex-start;

  .demo-label {
    line-height: 32px;
  }
}
.demo-upload {
  flex: 1;
  min-width: 0;
}
.demo-preview-buttons {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.demo-bind__value {
  margin-top: 6px;
  font-size: 12px;
  color: var(--color-text-secondary, #909399);

  code {
    color: var(--el-color-primary, #409eff);
    word-break: break-all;
  }
}
.demo-params {
  flex: 1;
  margin: 0;
  padding: 8px 12px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-text-regular);
  background: var(--color-bg);
  border: 1px solid var(--color-border-light);
  border-radius: 4px;
  white-space: pre-wrap;
  word-break: break-all;
}
.demo-tip {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--color-text-secondary);
}
.drawer-body {
  padding: 0 20px;
}
.el-button + .el-button,
.el-dropdown + .el-button {
  margin-left: 10px;
}

/* TreePanel 演示：左侧树面板 + 右侧结果区 */
.tree-demo {
  display: flex;
  align-items: stretch;
  gap: 20px;
  min-height: 320px;
  transition: gap 0.28s ease;

  &.is-tree-collapsed { gap: 0; }
  @media (prefers-reduced-motion: reduce) { transition: none; }

  ::v-deep .tree-panel {
    max-height: 360px;
  }
}
.tree-demo__side {
  flex: 1;
  min-width: 0;
}
.tree-demo__ops {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 12px 0;
}
</style>
