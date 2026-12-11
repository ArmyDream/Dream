<template>
  <!--
    通用抽屉：透明封装 el-drawer，支持四向 / 最大化还原 / 最小化停靠 / 边缘拖拽调尺寸 / body 超长滚动。
    - 官方 props 经 mergedAttrs 透传，并给出业内常用默认值（size/direction/modal/append-to-body…），业务可覆盖
    - 官方事件经 $listeners 透传（open / opened / close 本组件挂钩后重发，避免重复）
    - 内容走默认插槽；按钮默认「取消 / 确定」，业务可用 #footer 插槽完全自定义；footerAlign 控制左/中/右
    - 事件：cancel（点取消）、confirm（点确定，不自动关，由业务决定）、close（任意关闭）、resize（尺寸拖拽）
    - 最大化：右上角按钮或双击标题栏切换，占满视口；最小化：浓缩为标题条统一停靠屏幕右下角（可拖动位置），释放遮罩可继续操作页面
    - 尺寸拖拽：resizable 开关，沿抽屉内侧边缘拖动调整 size（rtl/ltr 调宽、ttb/btt 调高），最小 resizableMin
  -->
  <el-drawer
    ref="drawer"
    v-bind="mergedAttrs"
    :visible="visible"
    :direction="direction"
    :custom-class="mergedClass"
    v-on="drawerListeners"
    @open="onOpen"
    @opened="onOpened"
    @close="onClose"
  >
    <template #title>
      <slot name="title">
        <span class="el-drawer__title">{{ $attrs.title }}</span>
      </slot>
      <!-- 三个动作统一自绘：顺序固定为「缩小 → 放大 → 关闭」，避免官方关闭按钮插在中间；
           图标按钮说明统一用 el-tooltip 气泡（原生 title 是系统样式，与项目主题不一致） -->
      <div v-if="showActions || showCloseBtn" class="dream-drawer__actions">
        <el-tooltip
          v-if="minimizable"
          :content="isMinimized ? '还原' : '最小化（停靠右下角）'"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-drawer__action"
            :aria-label="isMinimized ? '还原' : '最小化'"
            @click="toggleMinimize"
          >
            <i :class="isMinimized ? 'el-icon-copy-document' : 'el-icon-minus'" />
          </button>
        </el-tooltip>
        <el-tooltip
          v-if="maximizable && !isMinimized"
          :content="isMaximized ? '还原（或双击标题栏）' : '最大化（或双击标题栏）'"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-drawer__action"
            :aria-label="isMaximized ? '还原' : '最大化'"
            @click="toggleMaximize"
          >
            <i :class="isMaximized ? 'el-icon-copy-document' : 'el-icon-full-screen'" />
          </button>
        </el-tooltip>
        <el-tooltip
          v-if="showCloseBtn"
          :content="isMinimized ? '关闭（退出停靠）' : BUTTON_TEXTS.CLOSE"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-drawer__action is-close"
            :aria-label="BUTTON_TEXTS.CLOSE"
            @click="isMinimized ? closeMinimized() : closeDrawer()"
          >
            <i class="el-icon-close" />
          </button>
        </el-tooltip>
      </div>
    </template>

    <div class="dream-drawer__wrap">
      <div class="dream-drawer__content">
        <slot />
      </div>

      <div v-if="footerVisible" class="dream-drawer__footer" :style="{ textAlign: footerAlign }">
        <slot name="footer" :close="closeDrawer" :cancel="handleCancel" :confirm="handleConfirm">
          <el-button v-if="showCancel" size="small" @click="handleCancel">{{ cancelText }}</el-button>
          <el-button
            v-if="showConfirm"
            size="small"
            type="primary"
            :loading="confirmLoading"
            @click="handleConfirm"
          >{{ confirmText }}</el-button>
        </slot>
      </div>

      <!-- 尺寸拖拽手柄：贴在抽屉内侧边（rtl 左 / ltr 右 / ttb 下 / btt 上） -->
      <el-tooltip
        v-if="resizable && !isMaximized && !isMinimized"
        content="拖动调整抽屉尺寸"
        :placement="RESIZER_TOOLTIP_PLACEMENT[direction]"
        :open-delay="300"
      >
        <div
          class="dream-drawer__resizer"
          :class="'is-' + direction"
          @mousedown="onResizeStart"
        />
      </el-tooltip>
    </div>
  </el-drawer>
</template>

<script>
import { BUTTON_TEXTS } from '@/config'

/**
 * BaseDrawer —— el-drawer 的通用增强封装（与配置式表单 BaseForm 区分：本组件不关心表单，只做容器）。
 *
 * 接管 props：visible（.sync）、direction、customClass。
 * 增强 props：maximizable / minimizable / resizable / resizableMin / footerAlign / showFooter /
 *            showCancel / showConfirm / cancelText / confirmText / confirmLoading。
 * 官方 props 走 mergedAttrs：先铺默认值再叠加 $attrs，业务传参一律覆盖默认。
 */

/* 业内常用默认：点遮罩不关（防表单误丢）、挂 body、锁定背景滚动 */
const DRAWER_DEFAULTS = {
  size: '420px',
  modal: true,
  closeOnClickModal: false,
  closeOnPressEscape: true,
  showClose: true,
  withHeader: true,
  appendToBody: true,
  lockScroll: true,
  destroyOnClose: false
}

/* 最小化停靠：条宽 / 条高（仅容一行标题+按钮）/ 边距 / 间距；尺寸拖拽最小 240px、最大不超过视口 90% */
const DOCK_WIDTH = 220
const DOCK_HEIGHT = 36
const DOCK_MARGIN = 16
const DOCK_GAP = 8
const MAX_VIEWPORT_RATIO = 0.9
/* Element Drawer 自带 in/out 动画 300ms，FLIP 的 !important 需覆盖它，这里留 40ms 余量 */
const NATIVE_ANIM_MS = 300
const FLIP_HOLD_MS = NATIVE_ANIM_MS + 40

/* 拖拽手柄的气泡朝向内容区，避免贴着屏幕边缘被裁切 */
const RESIZER_TOOLTIP_PLACEMENT = { rtl: 'right', ltr: 'left', ttb: 'top', btt: 'bottom' }

/* 全局最小化栈：多个抽屉统一在右下角自下而上堆叠，避免重叠；还原/关闭后其余条自动补位 */
const minimizedStack = []
function removeMinimized(inst) {
  const i = minimizedStack.indexOf(inst)
  if (i > -1) minimizedStack.splice(i, 1)
}
function reflowMinimized() {
  minimizedStack.forEach(inst => inst.repositionDock())
}

/**
 * 停靠坐标：所有抽屉统一停靠在视口右下角，与抽屉滑出方向（rtl/ltr/ttb/btt）无关。
 * 多个停靠条自下而上堆叠；屏幕过小时从底部往上排，始终不越出视口。
 */
function dockPosition(index) {
  const vw = window.innerWidth
  const vh = window.innerHeight
  const x = Math.max(DOCK_MARGIN, vw - DOCK_MARGIN - DOCK_WIDTH)
  const y = Math.max(DOCK_MARGIN, vh - DOCK_MARGIN - DOCK_HEIGHT - index * (DOCK_HEIGHT + DOCK_GAP))
  return { x, y }
}

export default {
  name: 'BaseDrawer',
  inheritAttrs: false,
  props: {
    visible: { type: Boolean, default: false },
    direction: {
      type: String,
      default: 'rtl',
      validator: v => ['rtl', 'ltr', 'ttb', 'btt'].includes(v)
    },
    customClass: { type: String, default: '' },
    maximizable: { type: Boolean, default: true },
    minimizable: { type: Boolean, default: true },
    resizable: { type: Boolean, default: true },
    resizableMin: { type: Number, default: 240 },
    footerAlign: { type: String, default: 'right' }, // left / center / right
    showFooter: { type: Boolean, default: true },
    showCancel: { type: Boolean, default: true },
    showConfirm: { type: Boolean, default: true },
    cancelText: { type: String, default: BUTTON_TEXTS.CANCEL },
    confirmText: { type: String, default: '确 定' },
    confirmLoading: { type: Boolean, default: false }
  },
  data() {
    return { isMaximized: false, isMinimized: false, RESIZER_TOOLTIP_PLACEMENT }
  },
  computed: {
    // 官方 props：默认值 + 业务透传；showClose 强制关闭，改由 self 的按钮统一绘制以控制顺序
    mergedAttrs() {
      return { ...DRAWER_DEFAULTS, ...this.$attrs, showClose: false }
    },
    showCloseBtn() {
      return this.$attrs.showClose !== false
    },
    showActions() {
      return this.maximizable || this.minimizable
    },
    mergedClass() {
      return [
        'dream-drawer',
        this.customClass,
        this.showActions ? 'has-actions' : '',
        this.resizable && !this.isMaximized && !this.isMinimized ? 'is-resizable' : '',
        this.isMaximized ? 'is-maximized' : '',
        this.isMinimized ? 'is-minimized' : ''
      ].filter(Boolean).join(' ')
    },
    footerVisible() {
      return !!this.$scopedSlots.footer || (this.showFooter && (this.showCancel || this.showConfirm))
    },
    // 透传官方事件，剔除本组件挂钩后重发的 open / opened / close，避免重复触发
    drawerListeners() {
      const listeners = { ...this.$listeners }
      delete listeners.open
      delete listeners.opened
      delete listeners.close
      return listeners
    }
  },
  created() {
    this._resize = null
    this._onResizeMove = null
    this._onResizeEnd = null
    this._onHeaderDblClick = null
    this._dockRaf = null
    this._dockOffset = null
    this._dockDrag = null
    this._onDockMove = null
    this._onDockUp = null
    this._dockingSelf = false
    this._flipTimer = null
  },
  beforeDestroy() {
    clearTimeout(this._flipTimer)
    cancelAnimationFrame(this._dockRaf)
    this.onDockUp()
    removeMinimized(this)
    reflowMinimized()
    this.clearDockStyles()
    this.endResize()
    this.teardownDblClick()
  },
  methods: {
    onOpen() {
      // 业务侧再次设为 true（如重新点菜单）时走这里：若还处于停靠态，先还原再打开
      if (this.isMinimized) {
        this.restoreFromMinimized()
        this.$emit('open')
        return
      }
      removeMinimized(this)
      this.isMaximized = false
      this.isMinimized = false
      this.clearDockStyles()
      this.resetSize()
      this.$emit('open')
    },
    onOpened() {
      this.setupDblClick()
      this.$emit('opened')
    },
    onClose() {
      // 最小化时我们主动 emit update:visible=false，Element 会发 close；这不是真关闭，保留停靠态
      if (this._dockingSelf) {
        this._dockingSelf = false
        return
      }
      removeMinimized(this)
      reflowMinimized()
      this.clearDockStyles()
      this.endResize()
      this.teardownDblClick()
      this.$emit('close')
    },
    handleCancel() {
      this.$emit('cancel')
      this.closeDrawer()
    },
    handleConfirm() {
      // 不自动关闭：业务可校验 / 异步提交后再自行关闭（.sync 或插槽 close）
      this.$emit('confirm')
    },
    closeDrawer() {
      this.$emit('update:visible', false)
    },
    /**
     * 停靠态点 X：此时业务 visible 已是 false，再 emit 一次不会触发 Element 的 close，
     * 所以这里主动清理停靠态并 emit close，让抽屉真正消失、业务收到关闭通知。
     */
    closeMinimized() {
      this._dockingSelf = false
      removeMinimized(this)
      reflowMinimized()
      this.isMinimized = false
      this.clearDockStyles()
      this.endResize()
      this.teardownDblClick()
      this.$emit('close')
    },

    /* -------------------- 最大化 / 还原 -------------------- */
    toggleMaximize() {
      if (this.isMinimized) return
      this.isMaximized = !this.isMaximized
      this.resetSize()
      this.$emit('maximize', this.isMaximized)
    },
    setupDblClick() {
      this.teardownDblClick()
      const el = this.getDrawerEl()
      const header = el && el.querySelector('.el-drawer__header')
      if (!header) return
      this._domHeader = header
      if (this.maximizable) {
        this._onHeaderDblClick = this.onHeaderDblClick.bind(this)
        header.addEventListener('dblclick', this._onHeaderDblClick)
      }
      // 最小化态：标题栏兼作停靠条拖拽把手
      this._onDockMouseDown = this.onDockMouseDown.bind(this)
      header.addEventListener('mousedown', this._onDockMouseDown)
    },
    teardownDblClick() {
      if (this._domHeader) {
        if (this._onHeaderDblClick) this._domHeader.removeEventListener('dblclick', this._onHeaderDblClick)
        if (this._onDockMouseDown) this._domHeader.removeEventListener('mousedown', this._onDockMouseDown)
      }
      this._onHeaderDblClick = null
      this._onDockMouseDown = null
      this._domHeader = null
    },
    onHeaderDblClick(e) {
      if (e.target.closest && e.target.closest('button')) return
      // 停靠态双击标题栏还原；正常态双击切换最大化
      if (this.isMinimized) {
        this.restoreFromMinimized()
        return
      }
      this.toggleMaximize()
    },

    /* -------------------- 最小化停靠 / 还原 -------------------- */
    toggleMinimize() {
      if (this.isMaximized) this.isMaximized = false
      if (!this.isMinimized) {
        // FLIP 第一步：记录当前视觉几何（FLIP 的 First）
        const el = this.getDrawerEl()
        const first = el ? el.getBoundingClientRect() : null
        minimizedStack.push(this)
        this.enterMinimized()
        this.isMinimized = true
        // 关键：把业务侧 visible 置回 false，这样业务再次设为 true 时能触发 open → 自动还原。
        // 抽屉本体靠 .is-drawer-docked 保持显示（Element 的 v-show 由 visible 控制）。
        this._dockingSelf = true
        this.$emit('update:visible', false)
        if (!first) {
          this.$nextTick(() => this.repositionDock())
        } else {
          this.playMinimize(first)
        }
      } else {
        this.restoreFromMinimized()
      }
      this.$emit('minimize', this.isMinimized)
    },

    /**
     * FLIP 最小化：class 切到 .is-minimized 后元素会瞬间变成左上角的 220×36，
     * 这里先用内联样式把它钉回原来的视觉位置/尺寸（First），关过渡瞬时生效，
     * 再在下一帧写到停靠坐标（Last）并恢复过渡，动画就从原位置平滑飞向停靠位，
     * 而不是「先跳到左上角再滑到右下角」。
     */
    playMinimize(first) {
      this.$nextTick(() => {
        const el = this.getDrawerEl()
        if (!el || !this.isMinimized) return
        const index = Math.max(0, minimizedStack.indexOf(this))
        const pos = dockPosition(index)
        // Invert：几何写进 CSS 变量 + .is-flipping class。
        // 不能用内联 width/height !important —— Element 的 :style 绑定会在本帧稍后
        // 用 el.style.width = '420px'（非 important）把内联 important 冲掉，导致 Invert 失效、
        // 元素先跳到左上角 220×36；CSS 变量 Vue 不碰，样式表 !important 稳胜内联非 important。
        el.style.setProperty('--flip-w', first.width + 'px')
        el.style.setProperty('--flip-h', first.height + 'px')
        el.style.setProperty('--flip-x', first.left + 'px')
        el.style.setProperty('--flip-y', first.top + 'px')
        el.classList.add('is-flipping')
        void el.offsetWidth
        // Play：下一帧撤掉 Invert、加 .is-flying，写停靠坐标平滑飞过去。
        // .is-flying 的 transform !important 压过 Element 自带 rtl/ltr/ttb/btt-drawer-in/out
        // 动画（它同样操作 transform，0.3s），否则会被它劫持「先滑出屏幕再跳回停靠位」而卡顿。
        this.playFlight(pos.x, pos.y)
      })
    },

    /**
     * FLIP 的 Play 阶段：把几何写进 CSS 变量，撤掉 Invert 帧的 .is-flipping、加 .is-flying。
     *
     * 为什么 transform 要带 !important：Element 的 el-drawer 在 visible 变化时会给本体挂
     * rtl/ltr/ttb/btt-drawer-in/out 动画（0.3s，直接操作 transform），时机与 FLIP 完全重叠。
     * 若 Play 帧撤掉 !important 改写内联 transform，Element 动画会盖过它、把抽屉拉出屏幕，
     * 0.3s 动画结束才跳到目标位 —— 这就是「缩小/还原卡顿一下」。
     * .is-flying 用 !important 压住动画，等 340ms（300ms 动画 + 余量）动画窗口过去再降级为
     * 普通内联 transform，之后拖拽 / 补位可正常改写。
     *
     * @param x 目标位移 X（停靠坐标或 0 表示正常位）
     * @param y 目标位移 Y
     */
    playFlight(x, y) {
      const el = this.getDrawerEl()
      if (!el) return
      el.style.setProperty('--flip-to-x', x + 'px')
      el.style.setProperty('--flip-to-y', y + 'px')
      el.classList.remove('is-flipping')
      el.classList.add('is-flying')
      clearTimeout(this._flipTimer)
      this._flipTimer = setTimeout(() => {
        const cur = this.getDrawerEl()
        if (!cur) return
        cur.classList.remove('is-flying')
        // 动画窗口已过，用普通内联 transform 固定在目标位，后续拖拽/补位可继续改写
        cur.style.transform = `translate(${x}px, ${y}px)`
      }, FLIP_HOLD_MS)
    },

    /** 从停靠态还原：恢复抽屉本体 + 业务侧 visible，交回 Element 的正常打开流程 */
    restoreFromMinimized() {
      // FLIP First：停靠条的当前视觉几何
      const el = this.getDrawerEl()
      const first = el ? el.getBoundingClientRect() : null
      removeMinimized(this)
      this.exitMinimized()
      this.isMinimized = false
      const wrapper = el && el.closest('.el-drawer__wrapper')
      if (wrapper) wrapper.classList.remove('is-drawer-docked')
      cancelAnimationFrame(this._dockRaf)
      this.$nextTick(() => {
        const cur = this.getDrawerEl()
        if (!cur || this.isMinimized) return
        if (first) {
          // Invert：同样用 CSS 变量 + class 钉回停靠位（避免被 Element :style 冲掉）
          cur.style.setProperty('--flip-w', first.width + 'px')
          cur.style.setProperty('--flip-h', first.height + 'px')
          cur.style.setProperty('--flip-x', first.left + 'px')
          cur.style.setProperty('--flip-y', first.top + 'px')
          cur.classList.add('is-flipping')
          void cur.offsetWidth
        }
        // Play：下一帧撤掉 Invert，平滑飞回正常位置（同样用 .is-flying 压过 Element 进场动画）
        this.playFlight(0, 0)
      })
      // 业务侧原本已置 false（最小化时），这里同步回 true
      if (!this.visible) {
        this._dockingSelf = true
        this.$emit('update:visible', true)
      }
    },
    /**
     * 最小化：释放遮罩与背景滚动锁，并让 wrapper 穿透点击（Element 把点击拦截放在 wrapper 上，
     * 只改 container 无效）。尺寸由 .is-minimized 的 CSS !important 接管，避免 Vue 的 :style
     * 把内联 width/height 覆盖回去造成抖动；这里只负责定位 transform。
     */
    enterMinimized() {
      const el = this.getDrawerEl()
      if (!el) return
      const drawer = this.$refs.drawer
      // PopupManager 关闭遮罩 + 恢复 body 滚动锁（Drawer 没有 doAfterClose 之外的专用入口）
      if (drawer && this.mergedAttrs.modal !== false) {
        if (typeof drawer.doAfterClose === 'function') drawer.doAfterClose()
        if (typeof drawer.restoreBodyStyle === 'function') drawer.restoreBodyStyle()
      }
      const wrapper = el.closest('.el-drawer__wrapper')
      if (wrapper) {
        wrapper.style.pointerEvents = 'none'
        // visible 被置 false 后 Element 会 v-show 隐藏 wrapper，此 class 用 !important 让停靠条继续显示
        wrapper.classList.add('is-drawer-docked')
      }
      el.style.pointerEvents = 'auto'
      // 不清内联尺寸：CSS !important 已覆盖为停靠尺寸，保留原值供还原时直接使用
    },
    /**
     * 还原准备：恢复 wrapper 点击拦截。
     * 遮罩与滚动锁不在这里手动重建 —— visible 变回 true 时 Element 自己的 open() 会按
     * 当前 props 重建 modal / lockScroll，手动再调一次 open 会导致重复建遮罩。
     */
    exitMinimized() {
      const el = this.getDrawerEl()
      if (!el) return
      const wrapper = el.closest('.el-drawer__wrapper')
      if (wrapper) wrapper.style.pointerEvents = ''
      el.style.pointerEvents = ''
    },
    /**
     * 停靠定位：用 rAF 等 :style / class 的 DOM 更新落定后再写 transform，
     * 配合 CSS 上的 width/height/transform 过渡，一次到位不抖。
     */
    repositionDock() {
      if (!this.isMinimized || this._dockDrag) return
      // 用户拖动过的停靠条保持自定义位置，不再被 reflow 拉回默认堆叠位
      const pos = this._dockOffset || dockPosition(Math.max(0, minimizedStack.indexOf(this)))
      cancelAnimationFrame(this._dockRaf)
      this._dockRaf = requestAnimationFrame(() => {
        const el = this.getDrawerEl()
        if (!el || !this.isMinimized || this._dockDrag) return
        el.style.transform = `translate(${pos.x}px, ${pos.y}px)`
      })
    },
    clearDockStyles() {
      clearTimeout(this._flipTimer)
      cancelAnimationFrame(this._dockRaf)
      const el = this.getDrawerEl()
      if (!el) return
      el.style.pointerEvents = ''
      el.style.transition = ''
      el.style.transform = ''
      el.classList.remove('is-flipping', 'is-flying')
      el.style.removeProperty('--flip-w')
      el.style.removeProperty('--flip-h')
      el.style.removeProperty('--flip-x')
      el.style.removeProperty('--flip-y')
      this._dockOffset = null
      const wrapper = el.closest('.el-drawer__wrapper')
      if (wrapper) {
        wrapper.style.pointerEvents = ''
        wrapper.classList.remove('is-drawer-docked')
      }
    },

    /* -------------------- 停靠条拖拽 -------------------- */
    onDockMouseDown(e) {
      if (!this.isMinimized || e.button !== 0) return
      // 按钮上按下不触发拖拽（还原 / 关闭仍走各自 click）
      if (e.target.closest && e.target.closest('button')) return
      const el = this.getDrawerEl()
      if (!el) return
      // 若仍在飞行窗口内就抢先拖拽：立刻结束 .is-flying 的 !important，交还 transform 控制权
      clearTimeout(this._flipTimer)
      el.classList.remove('is-flying')
      const rect = el.getBoundingClientRect()
      cancelAnimationFrame(this._dockRaf)
      this._dockDrag = { startX: e.clientX, startY: e.clientY, x: rect.left, y: rect.top }
      this._onDockMove = this.onDockMove.bind(this)
      this._onDockUp = this.onDockUp.bind(this)
      document.addEventListener('mousemove', this._onDockMove)
      document.addEventListener('mouseup', this._onDockUp)
      e.preventDefault()
    },
    onDockMove(e) {
      const d = this._dockDrag
      if (!d) return
      const el = this.getDrawerEl()
      if (!el) return
      // 限制在视口内，不允许拖出屏幕
      const x = Math.max(0, Math.min(window.innerWidth - DOCK_WIDTH, d.x + e.clientX - d.startX))
      const y = Math.max(0, Math.min(window.innerHeight - DOCK_HEIGHT, d.y + e.clientY - d.startY))
      el.style.transform = `translate(${x}px, ${y}px)`
      // 拖拽中关闭过渡，保证逐帧即时跟随
      el.style.transition = 'none'
      this._dockOffset = { x, y }
    },
    onDockUp() {
      const el = this.getDrawerEl()
      if (el) el.style.transition = ''
      if (this._onDockMove) document.removeEventListener('mousemove', this._onDockMove)
      if (this._onDockUp) document.removeEventListener('mouseup', this._onDockUp)
      this._onDockMove = null
      this._onDockUp = null
      this._dockDrag = null
    },

    /* -------------------- 尺寸拖拽 -------------------- */
    getDrawerEl() {
      const ref = this.$refs.drawer
      return ref && ref.$el ? ref.$el.querySelector('.el-drawer') : null
    },
    /**
     * 恢复官方 size 到内联样式。
     * 不能只清空：Element 用 :style 绑定 width/height，size 未变时 Vue 不会重写 DOM，
     * 清空后抽屉会回退成 Element 默认宽度（缩小再还原后宽度变了就是这个原因）。
     * 水平抽屉只写 width、垂直抽屉只写 height，与 Element 的 isHorizontal 规则一致。
     */
    resetSize() {
      const el = this.getDrawerEl()
      if (!el || this.isMinimized) return
      const size = this.mergedAttrs.size
      const value = typeof size === 'number' ? size + 'px' : String(size || '420px')
      if (this.direction === 'ttb' || this.direction === 'btt') {
        el.style.height = value
        el.style.width = ''
      } else {
        el.style.width = value
        el.style.height = ''
      }
    },
    onResizeStart(e) {
      if (!this.resizable || this.isMaximized || e.button !== 0) return
      const el = this.getDrawerEl()
      if (!el) return
      const rect = el.getBoundingClientRect()
      const vertical = this.direction === 'ttb' || this.direction === 'btt'
      // current 固定为按下瞬间的尺寸，delta 基于起点算，避免逐帧累积误差
      this._resize = {
        vertical,
        current: vertical ? rect.height : rect.width,
        start: vertical ? e.clientY : e.clientX,
        el
      }
      this._onResizeMove = this.onResizeMove.bind(this)
      this._onResizeEnd = this.onResizeEnd.bind(this)
      document.addEventListener('mousemove', this._onResizeMove)
      document.addEventListener('mouseup', this._onResizeEnd)
      e.preventDefault()
    },
    onResizeMove(e) {
      const r = this._resize
      if (!r) return
      // rtl 左边界：左移变宽；ltr 右边界：右移变宽；ttb 下边界：下移变高；btt 上边界：上移变高
      const delta = (r.vertical ? e.clientY : e.clientX) - r.start
      const sign = this.direction === 'rtl' || this.direction === 'btt' ? -1 : 1
      const viewport = r.vertical ? window.innerHeight : window.innerWidth
      const size = Math.max(this.resizableMin, Math.min(viewport * MAX_VIEWPORT_RATIO, r.current + sign * delta))
      if (r.vertical) r.el.style.height = size + 'px'
      else r.el.style.width = size + 'px'
      this.$emit('resize', Math.round(size))
    },
    onResizeEnd() {
      this.endResize()
    },
    endResize() {
      if (this._onResizeMove) document.removeEventListener('mousemove', this._onResizeMove)
      if (this._onResizeEnd) document.removeEventListener('mouseup', this._onResizeEnd)
      this._onResizeMove = null
      this._onResizeEnd = null
      this._resize = null
    }
  }
}
</script>

<!-- 非 scoped：抽屉默认 append-to-body 移出组件作用域，全部规则收敛在 .dream-drawer 命名空间下 -->
<style lang="scss">
/* 最小化时业务 visible 被置回 false，Element 用 v-show 隐藏 wrapper；
   该 class 用 !important 让停靠条继续显示（停靠条自身已在 .is-minimized 里压成 36px 标题栏）。 */
.el-drawer__wrapper.is-drawer-docked {
  display: block !important;
  opacity: 1 !important;
}

.dream-drawer {
  overflow: hidden;
  /* 最大化/还原、最小化/停靠共用一条过渡曲线 */
  transition: width 0.28s cubic-bezier(0.22, 0.61, 0.36, 1),
              height 0.28s cubic-bezier(0.22, 0.61, 0.36, 1),
              transform 0.28s cubic-bezier(0.22, 0.61, 0.36, 1);

  .el-drawer__header {
    position: relative; /* 缩放动作按钮的定位基准 */
    flex: none;
    margin-bottom: 0;
    padding: 16px 20px;
    border-bottom: 1px solid var(--color-border-light);
    background: color-mix(in srgb, var(--color-text) 3%, var(--color-card-bg));

    > span:focus {
      outline: none;
    }
  }
  &.has-actions .el-drawer__header {
    padding-right: 110px; /* 标题避开右上「缩小 + 放大 + 关闭」三枚按钮 */
  }
  .el-drawer__title {
    display: block;
    color: var(--color-text);
    font-size: 16px;
    font-weight: 600;
    line-height: 24px;
  }
  /* 官方 body 退化为定位容器，实际滚动交给内部 .dream-drawer__content */
  .el-drawer__body {
    position: relative;
    padding: 0;
    overflow: hidden;
  }

  /* 内容区自身滚动，标题与底栏固定不动 */
  .dream-drawer__wrap {
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    left: 0;
    display: flex;
    flex-direction: column;
  }
  .dream-drawer__content {
    flex: 1 1 auto;
    min-height: 0;
    padding: 20px;
    overflow-y: auto;
    color: var(--color-text);
  }
  .dream-drawer__footer {
    flex: none;
    padding: 12px 20px;
    border-top: 1px solid var(--color-border-light);
    background: color-mix(in srgb, var(--color-text) 3%, var(--color-card-bg));
  }

  /* 最大化：占满视口，圆角抹平；尺寸拖拽已由 class 关闭 */
  &.is-maximized {
    width: 100vw !important;
    height: 100vh !important;
    max-width: 100vw !important;
    max-height: 100vh !important;
    border-radius: 0;
  }

  /* 最小化：浓缩为标题条，位置/排布由 JS 内联 transform 驱动；内容/底栏隐藏，释放遮罩后可继续操作页面
     宽高用 !important：Element 通过 :style 绑定 width，普通内联样式会被 Vue 覆盖导致缩放抖动 */
  &.is-minimized {
    position: fixed !important;
    top: 0 !important;
    right: auto !important;
    bottom: auto !important;
    left: 0 !important;
    width: 220px !important;
    height: 36px !important;
    min-width: 220px !important;
    max-width: 220px !important;
    max-height: 36px !important;
    margin: 0 !important;
    transform-origin: top left;
    transition: transform 0.28s cubic-bezier(0.22, 0.61, 0.36, 1),
                width 0.28s cubic-bezier(0.22, 0.61, 0.36, 1),
                height 0.28s cubic-bezier(0.22, 0.61, 0.36, 1);

    /* 停靠态只保留一条标题栏：Element 的 .el-drawer__header 自带 margin-bottom 会撑出空白，必须清零 */
    .el-drawer__body,
    .dream-drawer__footer,
    .dream-drawer__wrap {
      display: none !important;
    }
    .el-drawer__header {
      box-sizing: border-box;
      height: 36px !important;
      min-height: 36px !important;
      margin-bottom: 0 !important;
      padding: 0 12px;
      border-bottom: none;
      cursor: move;
    }
    .el-drawer__title {
      display: inline-block;
      overflow: hidden;
      max-width: calc(100% - 92px);
      margin: 0;
      font-size: 13px;
      line-height: 36px;
      vertical-align: middle;
      white-space: nowrap;
      text-overflow: ellipsis;
    }
    .dream-drawer__actions {
      top: 50%;
      right: 6px;
      gap: 2px;
      transform: translateY(-50%);
    }
    .dream-drawer__action {
      width: 22px;
      height: 22px;
      font-size: 13px;
      cursor: pointer; /* 覆盖 header 的 move，按钮上仍是手型 */
    }
  }

  /* 尺寸拖拽手柄：细条 + 悬停高亮，不占用内容宽度 */
  .dream-drawer__resizer {
    position: absolute;
    z-index: 2;

    &.is-rtl { top: 0; bottom: 0; left: 0; width: 6px; cursor: ew-resize; }
    &.is-ltr { top: 0; right: 0; bottom: 0; width: 6px; cursor: ew-resize; }
    &.is-ttb { right: 0; bottom: 0; left: 0; height: 6px; cursor: ns-resize; }
    &.is-btt { top: 0; right: 0; left: 0; height: 6px; cursor: ns-resize; }

    &:hover {
      background: var(--el-color-primary, #409eff);
      opacity: 0.35;
    }
  }

  /* 动作按钮统一右对齐、固定尺寸与间距；顺序：缩小 → 放大 → 关闭 */
  .dream-drawer__actions {
    position: absolute;
    top: 50%;
    right: 12px;
    display: flex;
    align-items: center;
    gap: 6px;
    transform: translateY(-50%);
  }
  /* FLIP 的 Invert 帧：用 CSS 变量钉住原几何，样式表 !important 压过 Element 的内联非 important :style。
     放最后且用 .dream-drawer.is-flipping（两级）确保压过 .is-minimized / .is-maximized。 */
  &.is-flipping {
    width: var(--flip-w) !important;
    height: var(--flip-h) !important;
    transform: translate(var(--flip-x), var(--flip-y)) !important;
    transition: none !important;
  }
  /* FLIP 的 Play 帧：transform !important 压过 Element 自带 drawer-in/out 动画（同为 transform，0.3s）。
     否则动画会劫持位移，先滑出屏幕、结束才跳到目标，表现为缩小/还原「卡顿一下」。
     放最后且两级选择器，确保压过 .is-minimized / .is-maximized / Element 的 animation。 */
  &.is-flying {
    transform: translate(var(--flip-to-x), var(--flip-to-y)) !important;
    transition: transform 0.28s cubic-bezier(0.22, 0.61, 0.36, 1) !important;
  }

  .dream-drawer__action {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 26px;
    height: 26px;
    padding: 0;
    border: none;
    border-radius: 4px;
    background: transparent;
    color: var(--color-text-secondary, #909399);
    font-size: 15px;
    line-height: 1;
    cursor: pointer;
    transition: color 0.18s, background-color 0.18s;

    &:hover {
      color: var(--el-color-primary, #409eff);
      background: color-mix(in srgb, var(--color-text) 6%, transparent);
    }
    &:focus { outline: none; }
    &.is-close:hover {
      color: #f56c6c;
    }
  }
}
</style>
