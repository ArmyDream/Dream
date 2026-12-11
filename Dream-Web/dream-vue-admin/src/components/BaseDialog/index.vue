<template>
  <!--
    通用弹窗：透明封装 el-dialog，支持拖动 / 最大化还原 / 最小化（只留标题栏）/ body 超长滚动。
    - 官方 props 经 mergedAttrs 透传，并给出业内常用默认值（width/top/center/close-on-click-modal/append-to-body…），业务可覆盖
    - 官方事件经 $listeners 透传（open / opened / close 本组件挂钩后重发，避免重复）
    - 内容走默认插槽；按钮默认「取消 / 确定」，业务可用 #footer 插槽完全自定义；footerAlign 控制左/中/右
    - 事件：cancel（点取消）、confirm（点确定，不自动关，由业务决定）、close（任意关闭）
    - 拖动：draggable 开关；dragOutOfBounds 控制是否可拖出屏幕外（默认关，整窗限制在视口内）；双击标题栏最大化/还原
    - 最小化：FLIP 飞行浓缩成紧凑标题条停靠屏幕左下角（长标题省略），可拖拽且不出屏幕，多条横向从左到右排放；释放遮罩与滚动锁可继续操作页面
  -->
  <el-dialog
    ref="dialog"
    v-bind="mergedAttrs"
    :class="wrapperClass"
    :visible="visible"
    :fullscreen="mergedFullscreen"
    :custom-class="mergedClass"
    :style="dialogStyle"
    :top="mergedAttrs.top"
    v-on="dialogListeners"
    @open="onOpen"
    @opened="onOpened"
    @close="onClose"
  >
    <template #title>
      <slot name="title">
        <span class="el-dialog__title">{{ $attrs.title }}</span>
      </slot>
      <!-- 图标按钮说明统一用 el-tooltip 气泡（原生 title 是系统样式，与项目主题不一致） -->
      <div
        v-if="showMinimize || showMaximize"
        class="dream-dialog__actions"
        :style="{ right: actionsRight }"
      >
        <el-tooltip
          v-if="showMinimize"
          :content="isMinimized ? '还原' : '最小化（只留标题栏）'"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-dialog__action"
            :aria-label="isMinimized ? '还原' : '最小化'"
            @click="toggleMinimize"
          >
            <i :class="isMinimized ? 'el-icon-copy-document' : 'el-icon-minus'" />
          </button>
        </el-tooltip>
        <el-tooltip
          v-if="showMaximize"
          :content="isMaximized ? '还原（或双击标题栏）' : '最大化（或双击标题栏）'"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-dialog__action"
            :aria-label="isMaximized ? '还原' : '最大化'"
            @click="toggleMaximize"
          >
            <i :class="isMaximized ? 'el-icon-copy-document' : 'el-icon-full-screen'" />
          </button>
        </el-tooltip>
        <!-- 停靠态：官方关闭按钮在 #title 之后不好接管，自绘一枚 X 保证「真关闭」 -->
        <el-tooltip
          v-if="isMinimized && mergedAttrs.showClose !== false"
          content="关闭（退出停靠）"
          placement="bottom"
          :open-delay="300"
        >
          <button
            type="button"
            class="dream-dialog__action is-close"
            :aria-label="BUTTON_TEXTS.CLOSE"
            @click="closeMinimized"
          >
            <i class="el-icon-close" />
          </button>
        </el-tooltip>
      </div>
    </template>

    <slot />

    <template #footer>
      <div v-if="footerVisible" class="dream-dialog__footer" :style="{ textAlign: footerAlign }">
        <slot name="footer" :close="closeDialog" :cancel="handleCancel" :confirm="handleConfirm">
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
    </template>
  </el-dialog>
</template>

<script>
import { BUTTON_TEXTS } from '@/config'

/**
 * BaseDialog —— el-dialog 的通用增强封装（与配置式表单 BaseForm 区分：本组件不关心表单，只做容器）。
 *
 * 接管 props：visible（.sync）、fullscreen（与最大化取或）、custom-class（与 dream-dialog 合并）。
 * 增强 props：draggable / maximizable / minimizable / dragOutOfBounds / footerAlign / showFooter / showCancel / showConfirm /
 *            cancelText / confirmText / confirmLoading。
 * 官方 props 走 mergedAttrs：先铺默认值再叠加 $attrs，业务传参一律覆盖默认。
 */

/* 业内常用默认：点遮罩不关（防表单误丢）、挂 body（防父级 overflow/transform 裁剪与层级问题） */
const DIALOG_DEFAULTS = {
  width: '600px',
  top: '8vh',
  center: false,
  modal: true,
  closeOnClickModal: false,
  closeOnPressEscape: true,
  showClose: true,
  appendToBody: true,
  lockScroll: true,
  destroyOnClose: false
}

/* 最小化停靠：紧凑标题条宽度 / 边距 / 多条横向排布间距 / 飞行动画时长与缓动 */
const MIN_WIDTH = 220
const MIN_MARGIN = 16
const MIN_GAP = 8
const ANIM_MS = 340
const ANIM_EASE = 'cubic-bezier(0.22, 0.61, 0.36, 1)'

/* 全局最小化栈：多个弹窗停靠时沿底部从左到右排放（满行向上换行），避免重叠；还原/关闭后其余条自动补位 */
const minimizedStack = []
function dockPosition(index, barHeight) {
  const vw = window.innerWidth
  const vh = window.innerHeight
  const step = MIN_WIDTH + MIN_GAP
  const perRow = Math.max(1, Math.floor((vw - MIN_MARGIN * 2 + MIN_GAP) / step))
  const row = Math.floor(index / perRow)
  const col = index % perRow
  const x = MIN_MARGIN + col * step
  let y = vh - MIN_MARGIN - barHeight - row * (barHeight + MIN_GAP)
  if (y < MIN_MARGIN) y = MIN_MARGIN
  return { x, y }
}
function removeMinimized(inst) {
  const i = minimizedStack.indexOf(inst)
  if (i > -1) minimizedStack.splice(i, 1)
}
function reflowMinimized() {
  minimizedStack.forEach((inst, i) => inst.repositionDock(i))
}

export default {
  name: 'BaseDialog',
  inheritAttrs: false,
  props: {
    visible: { type: Boolean, default: false },
    fullscreen: { type: Boolean, default: false },
    customClass: { type: String, default: '' },
    draggable: { type: Boolean, default: true },
    maximizable: { type: Boolean, default: true },
    minimizable: { type: Boolean, default: true },
    // 是否允许拖出屏幕外：false=整窗限制在视口内（默认）；true=可拖出屏幕
    dragOutOfBounds: { type: Boolean, default: false },
    footerAlign: { type: String, default: 'right' }, // left / center / right
    showFooter: { type: Boolean, default: true },
    showCancel: { type: Boolean, default: true },
    showConfirm: { type: Boolean, default: true },
    cancelText: { type: String, default: BUTTON_TEXTS.CANCEL },
    confirmText: { type: String, default: '确 定' },
    confirmLoading: { type: Boolean, default: false }
  },
  data() {
    return { isMaximized: false, isMinimized: false, isAnimating: false, docked: false }
  },
  computed: {
    // 官方 props：默认值 + 业务透传（visible/fullscreen/customClass 已是声明 prop，不在 $attrs 内）
    mergedAttrs() {
      return { ...DIALOG_DEFAULTS, ...this.$attrs }
    },
    mergedFullscreen() {
      return this.isMaximized || this.fullscreen
    },
    showMaximize() {
      return this.maximizable && !this.fullscreen && !this.isMinimized
    },
    showMinimize() {
      return this.minimizable && !this.fullscreen
    },
    // 动作按钮组右偏移：给 el-dialog 自带关闭按钮让位（最小化态标题栏紧凑，偏移更小）
    actionsRight() {
      if (this.isMinimized) return this.mergedAttrs.showClose === false ? '12px' : '40px'
      return this.mergedAttrs.showClose === false ? '20px' : '48px'
    },
    // 外层 wrapper class 必须全部由 Vue 维护：Element 的 v-show 与 :class 在同一次 patch 里更新，
    // 手动 classList.add 的 class 会被下次 patch 冲掉。is-dialog-docked 用响应式 docked 驱动，
    // 抵消 visible=false 后的 v-show 隐藏；is-minimized 让点击穿透、仅停靠条自身可点。
    wrapperClass() {
      return [
        'dream-dialog-wrapper',
        this.isMinimized ? 'is-minimized' : '',
        this.docked ? 'is-dialog-docked' : '',
        // FLIP 飞行期间禁用 Element 的 dialog-fade-in/out 动画（同为 transform+opacity，0.3s，
        // 作用在 wrapper 上会与本体 FLIP 叠加导致「卡顿一下」）；停靠态同样禁用。
        this.isAnimating || this.docked ? 'is-flying' : ''
      ].filter(Boolean).join(' ')
    },
    mergedClass() {
      return [
        'dream-dialog',
        this.customClass,
        this.draggable && !this.mergedFullscreen ? 'is-draggable' : '',
        this.isMinimized ? 'is-minimized' : '',
        this.isAnimating ? 'is-animating' : '',
        this.showMaximize ? 'has-maximize' : '',
        this.showMinimize ? 'has-minimize' : ''
      ].filter(Boolean).join(' ')
    },
    // 把 top 作为 CSS 变量下发，纯 CSS 即可把弹窗整体限制在视口内（body 负责滚动），无需 JS 量高
    dialogStyle() {
      return { '--dream-dialog-top': this.mergedAttrs.top || '8vh' }
    },
    footerVisible() {
      return !!this.$scopedSlots.footer || (this.showFooter && (this.showCancel || this.showConfirm))
    },
    // 透传官方事件，剔除本组件挂钩后重发的 open / opened / close，避免重复触发
    dialogListeners() {
      const listeners = { ...this.$listeners }
      delete listeners.open
      delete listeners.opened
      delete listeners.close
      return listeners
    }
  },
  created() {
    // 拖动状态走非响应式实例字段：mousemove 直接写 DOM transform，避免每帧重渲染
    this.dragX = 0
    this.dragY = 0
    this._drag = null
    this._dragEls = null
    this._onHeaderMouseDown = null
    this._onHeaderDblClick = null
    this._onDocMouseMove = null
    this._onDocMouseUp = null
    this._animTimer = null
    this._reflowTimer = null
    this._dockingSelf = false
  },
  beforeDestroy() {
    clearTimeout(this._animTimer)
    clearTimeout(this._reflowTimer)
    removeMinimized(this)
    reflowMinimized()
    this.teardownDrag()
  },
  methods: {
    onOpen() {
      // 还原时我们主动 emit update:visible=true，Element 会发 open；此时 FLIP 正在靠 _animTimer 收尾，
      // 必须先于任何 clearTimeout / resetInlineStyles 拦截，否则会把飞行中的内联几何当场清掉导致抖动。
      if (this._dockingSelf) {
        this._dockingSelf = false
        this.$emit('open')
        return
      }
      clearTimeout(this._animTimer)
      this._animTimer = null
      this.docked = false
      // 业务侧再次设为 true（如重新点菜单）时走这里：若还处于停靠态，先还原再打开
      if (this.isMinimized) {
        this.restoreFromMinimized()
        this.$emit('open')
        return
      }
      removeMinimized(this)
      this.isMaximized = false
      this.isMinimized = false
      this.isAnimating = false
      this.resetDrag()
      this.resetInlineStyles()
      this.$emit('open')
    },
    onOpened() {
      this.setupDrag()
      this.$emit('opened')
    },
    onClose() {
      // 最小化时我们主动 emit update:visible=false，Element 会发 close；这不是真关闭。
      // 守卫必须先于 clearTimeout，否则会打断 playMinimize 靠 _animTimer 做的收尾。
      if (this._dockingSelf) {
        this._dockingSelf = false
        return
      }
      clearTimeout(this._animTimer)
      this._animTimer = null
      this.isAnimating = false
      const wasMinimized = this.isMinimized
      removeMinimized(this)
      if (wasMinimized) reflowMinimized()
      this.docked = false
      this.teardownDrag()
      this.$emit('close')
    },
    handleCancel() {
      this.$emit('cancel')
      this.closeDialog()
    },
    handleConfirm() {
      // 不自动关闭：业务可校验 / 异步提交后再自行关闭（.sync 或插槽 close）
      this.$emit('confirm')
    },
    closeDialog() {
      this.$emit('update:visible', false)
    },
    /** 停靠态点 X：visible 已是 false，需主动清理停靠态并 emit close 让抽屉真消失 */
    closeMinimized() {
      this._dockingSelf = false
      clearTimeout(this._animTimer)
      this._animTimer = null
      removeMinimized(this)
      reflowMinimized()
      this.isMinimized = false
      this.isAnimating = false
      this.docked = false
      this.resetDrag()
      this.resetInlineStyles()
      this.teardownDrag()
      this.$emit('close')
    },
    toggleMaximize() {
      if (this.isAnimating || this.isMinimized) return
      this.playMaximize(!this.isMaximized)
    },
    toggleMinimize() {
      if (this.isAnimating) return
      if (!this.isMinimized) {
        this.isMaximized = false
        // FLIP First：先记录原几何再切状态
        const el = this.getDialogEl()
        const first = el ? el.getBoundingClientRect() : null
        minimizedStack.push(this)
        this.enterMinimized()
        // 业务侧 visible 置回 false，使再次设为 true 时能触发 open → 自动还原；
        // 停靠条靠 .is-dialog-docked 保持显示（抵消 Element 的 v-show）
        this._dockingSelf = true
        this.$emit('update:visible', false)
        this.playMinimize(first)
      } else {
        this.restoreFromMinimized()
      }
    },

    /** 从停靠态还原：清理停靠态并 emit visible=true，交回 Element 正常打开流程 */
    restoreFromMinimized() {
      removeMinimized(this)
      this.exitMinimized()
      this.docked = false
      this.isMinimized = false
      this.playRestore()
      reflowMinimized()
      if (!this.visible) {
        this._dockingSelf = true
        this.$emit('update:visible', true)
      }
    },
    // 最大化/还原：FLIP 飞行——宽度交给 CSS 过渡，transform/height 由 is-animating 类过渡，钉原位再飞到目标
    playMaximize(next) {
      const el = this.getDialogEl()
      if (!el) {
        this.isMaximized = next
        this.resetDrag()
        return
      }
      const first = el.getBoundingClientRect()
      this.isMaximized = next
      this.resetDrag()
      this.$nextTick(() => {
        const last = el.getBoundingClientRect()
        // 钉回原视觉位置/高度（此时无 transform/height 过渡，瞬时）
        el.style.transform = `translate(${first.left - last.left}px, ${first.top - last.top}px)`
        el.style.height = first.height + 'px'
        void el.offsetWidth
        this.isAnimating = true
        this.$nextTick(() => {
          el.style.transform = ''
          el.style.height = last.height + 'px'
          this._animTimer = setTimeout(() => {
            el.style.transform = ''
            el.style.height = ''
            this.isAnimating = false
            this._animTimer = null
          }, ANIM_MS + 20)
        })
      })
    },
    // 最小化：FLIP 飞行——Invert 几何写进 CSS 变量 + .is-flipping（样式表 !important 压过 Element 的内联 :style），
    // 避免「先跳到左上角 220px 再滑到停靠位」；transform/height 由 is-animating 类过渡横向飞向左下
    playMinimize(firstRect) {
      const el = this.getDialogEl()
      if (!el) {
        this.isMinimized = true
        return
      }
      const first = firstRect || el.getBoundingClientRect()
      this.isMinimized = true
      this.$nextTick(() => {
        const bar = el.querySelector('.el-dialog__header')
        const barH = bar ? bar.offsetHeight : 36
        const index = minimizedStack.indexOf(this)
        const dock = dockPosition(index < 0 ? 0 : index, barH)
        // Invert：几何走 CSS 变量（Vue 只 patch 它自己绑定的 style.width，不碰自定义变量）
        el.style.setProperty('--flip-w', first.width + 'px')
        el.style.setProperty('--flip-h', first.height + 'px')
        el.style.setProperty('--flip-x', first.left + 'px')
        el.style.setProperty('--flip-y', first.top + 'px')
        el.classList.add('is-flipping')
        void el.offsetWidth
        this.isAnimating = true
        this.$nextTick(() => {
          el.classList.remove('is-flipping')
          el.style.transform = `translate(${dock.x}px, ${dock.y}px)`
          el.style.height = barH + 'px'
          this.dragX = dock.x
          this.dragY = dock.y
          this._animTimer = setTimeout(() => {
            el.style.height = ''
            this.isAnimating = false
            this._animTimer = null
          }, ANIM_MS + 20)
        })
      })
    },
    // 还原：单 nextTick 同步 FLIP——先关过渡精确测量目标几何，钉回停靠条，再 width/height/transform 同步展开飞回正常流
    playRestore() {
      const el = this.getDialogEl()
      if (!el) {
        this.isMinimized = false
        this.resetDrag()
        return
      }
      const first = el.getBoundingClientRect()
      this.isMinimized = false
      // 提前置动画态：与 isMinimized 同批渲染，飞行期间不再触发 Element 重渲染覆盖内联 margin/width
      this.isAnimating = true
      this.$nextTick(() => {
        this.resetDrag()
        // 关过渡 + 交还官方 width/margin/正常流，瞬时测量准确的目标几何（避免读到 width 过渡中间值）
        el.style.transition = 'none'
        el.style.position = ''
        el.style.left = ''
        el.style.top = ''
        el.style.margin = ''
        el.style.height = ''
        el.style.width = this.mergedAttrs.width || ''
        el.style.marginTop = this.mergedAttrs.top || '15vh'
        const last = el.getBoundingClientRect()
        // Invert：钉回停靠条视觉几何，走 CSS 变量 + class（Element 内联 width 冲不掉）
        el.style.position = 'fixed'
        el.style.left = '0'
        el.style.top = '0'
        el.style.margin = '0'
        el.style.setProperty('--flip-w', first.width + 'px')
        el.style.setProperty('--flip-h', first.height + 'px')
        el.style.setProperty('--flip-x', first.left + 'px')
        el.style.setProperty('--flip-y', first.top + 'px')
        el.classList.add('is-flipping')
        void el.offsetWidth
        // Play：撤掉 Invert，三属性同步过渡到目标，消除「先胀大再位移」的抖动
        el.classList.remove('is-flipping')
        el.style.transition = `transform ${ANIM_MS}ms ${ANIM_EASE}, width ${ANIM_MS}ms ${ANIM_EASE}, height ${ANIM_MS}ms ${ANIM_EASE}`
        el.style.width = last.width + 'px'
        el.style.height = last.height + 'px'
        el.style.transform = `translate(${last.left}px, ${last.top}px)`
        this._animTimer = setTimeout(() => {
          this.resetInlineStyles()
          this.dragX = 0
          this.dragY = 0
          this.isAnimating = false
          this._animTimer = null
        }, ANIM_MS + 20)
      })
    },
    // 其余停靠条补位：横向重排（短过渡飞行），不打断拖拽
    repositionDock(index) {
      if (this.isAnimating || !this.isMinimized) return
      const el = this.getDialogEl()
      if (!el) return
      const bar = el.querySelector('.el-dialog__header')
      const barH = bar ? bar.offsetHeight : 36
      const dock = dockPosition(index, barH)
      el.style.transition = `transform ${ANIM_MS}ms ${ANIM_EASE}`
      el.style.transform = `translate(${dock.x}px, ${dock.y}px)`
      this.dragX = dock.x
      this.dragY = dock.y
      clearTimeout(this._reflowTimer)
      this._reflowTimer = setTimeout(() => {
        el.style.transition = ''
      }, ANIM_MS + 20)
    },
    // 清掉动画/最小化写入的内联样式，交还 Element 官方 width/margin-top（正常流）
    resetInlineStyles() {
      const el = this.getDialogEl()
      if (!el) return
      el.style.transition = ''
      el.style.position = ''
      el.style.left = ''
      el.style.top = ''
      el.style.margin = ''
      el.style.transformOrigin = ''
      el.style.transform = ''
      el.classList.remove('is-flipping')
      el.style.removeProperty('--flip-w')
      el.style.removeProperty('--flip-h')
      el.style.removeProperty('--flip-x')
      el.style.removeProperty('--flip-y')
      el.style.height = ''
      el.style.width = this.mergedAttrs.width || ''
      el.style.marginTop = this.mergedAttrs.top || '15vh'
    },
    // 最小化：释放本弹窗的遮罩与滚动锁，让页面可继续操作（复用 el-dialog 自身 Popup 方法，命中同一 PopupManager）
    enterMinimized() {
      const dlg = this.$refs.dialog
      // visible 被置 false 后 Element 会 v-show 隐藏 wrapper，由响应式 docked 让停靠条继续显示
      this.docked = true
      if (!dlg || this.mergedAttrs.modal === false) return
      if (typeof dlg.doAfterClose === 'function') dlg.doAfterClose()
      if (typeof dlg.restoreBodyStyle === 'function') dlg.restoreBodyStyle()
    },
    // 还原：重新挂回遮罩与滚动锁（opened 置假后走官方 open，按当前 props 重建 modal/lockScroll）
    exitMinimized() {
      const dlg = this.$refs.dialog
      if (!dlg || this.mergedAttrs.modal === false) return
      dlg.opened = false
      if (typeof dlg.open === 'function') dlg.open()
    },
    getDialogEl() {
      const ref = this.$refs.dialog
      return ref && ref.$el ? ref.$el.querySelector('.el-dialog') : null
    },
    resetDrag() {
      this.dragX = 0
      this.dragY = 0
      const el = this.getDialogEl()
      if (el) el.style.transform = ''
    },
    setupDrag() {
      this.teardownDrag()
      const el = this.getDialogEl()
      if (!el) return
      const header = el.querySelector('.el-dialog__header')
      if (!header) return
      this._dragEls = { el, header }
      if (this.draggable) {
        this._onHeaderMouseDown = this.onHeaderMouseDown.bind(this)
        header.addEventListener('mousedown', this._onHeaderMouseDown)
      }
      if (this.showMaximize) {
        this._onHeaderDblClick = this.onHeaderDblClick.bind(this)
        header.addEventListener('dblclick', this._onHeaderDblClick)
      }
    },
    teardownDrag() {
      if (this._dragEls) {
        if (this._onHeaderMouseDown) this._dragEls.header.removeEventListener('mousedown', this._onHeaderMouseDown)
        if (this._onHeaderDblClick) this._dragEls.header.removeEventListener('dblclick', this._onHeaderDblClick)
      }
      this._dragEls = null
      this._onHeaderMouseDown = null
      this._onHeaderDblClick = null
      this.endDrag()
    },
    onHeaderDblClick(e) {
      if (e.target.closest && e.target.closest('button')) return
      // 停靠态双击还原；正常态双击切换最大化
      if (this.isMinimized) {
        this.restoreFromMinimized()
        return
      }
      if (!this.showMaximize) return
      this.toggleMaximize()
    },
    onHeaderMouseDown(e) {
      if (!this.draggable || this.mergedFullscreen || this.isAnimating || e.button !== 0) return
      // 点在关闭 / 最大化等按钮上不触发拖动
      if (e.target.closest && e.target.closest('button')) return
      const el = this._dragEls.el
      const rect = el.getBoundingClientRect()
      this._drag = {
        startX: e.clientX,
        startY: e.clientY,
        originX: this.dragX,
        originY: this.dragY,
        baseLeft: rect.left - this.dragX,
        baseTop: rect.top - this.dragY,
        width: rect.width,
        height: rect.height
      }
      this._onDocMouseMove = this.onDragMove.bind(this)
      this._onDocMouseUp = this.onDragEnd.bind(this)
      document.addEventListener('mousemove', this._onDocMouseMove)
      document.addEventListener('mouseup', this._onDocMouseUp)
      e.preventDefault()
    },
    onDragMove(e) {
      const d = this._drag
      if (!d || !this._dragEls) return
      let nx = d.originX + (e.clientX - d.startX)
      let ny = d.originY + (e.clientY - d.startY)
      // 默认整窗限制在视口内；dragOutOfBounds=true 放开可拖出屏幕，但最小化停靠条强制不出界
      if (!this.dragOutOfBounds || this.isMinimized) {
        const vw = window.innerWidth
        const vh = window.innerHeight
        const maxLeft = Math.max(0, vw - d.width) // 窗体大于视口时该轴锁定为 0
        const maxTop = Math.max(0, vh - d.height)
        const left = Math.min(Math.max(d.baseLeft + nx, 0), maxLeft)
        const top = Math.min(Math.max(d.baseTop + ny, 0), maxTop)
        nx = left - d.baseLeft
        ny = top - d.baseTop
      }
      this.dragX = nx
      this.dragY = ny
      this._dragEls.el.style.transform = `translate(${nx}px, ${ny}px)`
    },
    onDragEnd() {
      this.endDrag()
    },
    endDrag() {
      if (this._onDocMouseMove) document.removeEventListener('mousemove', this._onDocMouseMove)
      if (this._onDocMouseUp) document.removeEventListener('mouseup', this._onDocMouseUp)
      this._onDocMouseMove = null
      this._onDocMouseUp = null
      this._drag = null
    }
  }
}
</script>

<!-- 非 scoped：弹窗默认 append-to-body 移出组件作用域，全部规则收敛在 .dream-dialog 命名空间下 -->
<style lang="scss">
.dream-dialog {
  display: flex;
  flex-direction: column;
  margin-bottom: 0;
  /* 整体高度 = 100vh - top - 30px，配合 margin-top:top 恰好留 30px 底距，外层 wrapper 不滚动 */
  max-height: calc(100vh - var(--dream-dialog-top, 15vh) - 30px);
  border-radius: var(--radius-lg, 8px);
  overflow: hidden; /* 让圆角裁切头/底背景与分割线 */
  /* 宽度走 CSS 过渡：最小化浓缩由 !important 类驱动，重渲染也不会被 Element 内联 width 撑回 */
  transition: width 0.34s cubic-bezier(0.22, 0.61, 0.36, 1);

  /* 飞行相位：高/位移过渡（拖动落定后移除，保证逐帧即时跟随） */
  &.is-animating {
    transition: width 0.34s cubic-bezier(0.22, 0.61, 0.36, 1), height 0.34s cubic-bezier(0.22, 0.61, 0.36, 1), transform 0.34s cubic-bezier(0.22, 0.61, 0.36, 1);
  }

  &.is-fullscreen {
    height: 100%;
    max-height: 100%;
    border-radius: 0;
  }

  /* 最小化：fixed 锚左上，宽度 !important 浓缩（抗重渲染），位置/高度由 JS 内联驱动飞行与拖拽 */
  &.is-minimized {
    position: fixed;
    left: 0;
    top: 0;
    width: 220px !important; /* 覆盖 Element 内联 width，重渲染不反弹 */
    margin: 0 !important; /* 覆盖 Element 内联 margin-top，停靠位置纯由 transform 决定 */
    max-height: none !important;
    box-shadow: var(--shadow-dropdown);

    /* FLIP Invert：CSS 变量覆盖宽度与几何，样式表 !important 压过 Element 内联非 important :style */
    &.is-flipping {
      width: var(--flip-w) !important;
      height: var(--flip-h) !important;
      transform: translate(var(--flip-x), var(--flip-y)) !important;
      transition: none !important;
    }

    .el-dialog__body,
    .el-dialog__footer {
      display: none;
    }
  }

  .el-dialog__header {
    flex: none;
    padding: 16px 20px;
    border-bottom: 1px solid var(--color-border-light);
    background: color-mix(in srgb, var(--color-text) 3%, var(--color-card-bg));
  }
  &.has-maximize .el-dialog__header,
  &.has-minimize .el-dialog__header {
    padding-right: 72px; /* 标题避开右上「动作按钮 + 关闭」 */
  }
  &.has-maximize.has-minimize .el-dialog__header {
    padding-right: 104px; /* 最小化 + 最大化 + 关闭 三枚 */
  }
  .el-dialog__title {
    color: var(--color-text);
    font-size: 16px;
    font-weight: 600;
    line-height: 24px;
  }
  .el-dialog__body {
    flex: 1 1 auto;
    min-height: 0; /* 关键：允许 flex 子项收缩到内容以下，overflow 才生效 */
    overflow-y: auto;
    padding: 20px;
    color: var(--color-text);
  }
  .el-dialog__footer {
    flex: none;
    padding: 12px 20px;
    border-top: 1px solid var(--color-border-light);
    background: color-mix(in srgb, var(--color-text) 3%, var(--color-card-bg));
  }
  .el-dialog__footer:empty {
    display: none;
    padding: 0;
    border-top: none;
  }

  &.is-draggable .el-dialog__header {
    cursor: move;
    user-select: none;
  }
  &.is-draggable .el-dialog__header button {
    cursor: pointer;
  }

  /* 停靠态用自绘 X 接管真关闭，隐藏官方 X 避免重复 */
  &.is-minimized .el-dialog__headerbtn {
    display: none;
  }

  /* 最小化态：紧凑标题栏（置于 is-draggable 之后以覆盖 padding；仍可拖拽故保留 move 光标） */
  &.is-minimized .el-dialog__header {
    padding: 8px 64px 8px 12px; /* 右侧给「还原 + 关闭」两枚按钮让位 */
    border-bottom: none;
  }
  &.is-minimized .el-dialog__title {
    display: block;
    overflow: hidden;
    font-size: 13px;
    line-height: 20px;
    white-space: nowrap;
    text-overflow: ellipsis; /* 浓缩：长标题省略，不撑宽停靠条 */
  }
  &.is-minimized .dream-dialog__actions {
    top: 10px;
    gap: 12px;
  }
  /* 关闭按钮随紧凑标题栏上移居中（Element 默认 top:20/right:20 在 36px 标题栏里偏低） */
  &.is-minimized   .el-dialog__headerbtn {
    top: 10px;
    right: 12px;
  }

  /* 还原动画的 Invert 帧：此时 is-minimized 已移除，仍需 CSS 变量钉住停靠几何 */
  &.is-flipping {
    width: var(--flip-w) !important;
    height: var(--flip-h) !important;
    transform: translate(var(--flip-x), var(--flip-y)) !important;
    transition: none !important;
  }
}

/* 最小化时业务 visible 被置回 false，Element 用 v-show 隐藏 wrapper；
   is-dialog-docked 用 !important 让停靠条继续显示（停靠态已压缩为紧凑标题条） */
.el-dialog__wrapper.is-dialog-docked {
  display: block !important;
  opacity: 1 !important;
}

/* FLIP 飞行 / 停靠期间禁用 Element 的 dialog-fade-in/out 动画：
   它作用在 wrapper 上、动的是 transform + opacity（0.3s），与本体的 FLIP 位移叠加，
   表现为缩小/还原时先跳一下再飞过去。动画期间由 FLIP 独占 transform，结束后恢复。 */
.el-dialog__wrapper.is-flying {
  animation: none !important;
}

/* 最小化释放遮罩后：wrapper 让点击穿透到页面，仅停靠条自身可交互 */
.dream-dialog-wrapper.is-minimized {
  pointer-events: none;
  overflow: visible;
}
.dream-dialog-wrapper.is-minimized .el-dialog {
  pointer-events: auto;
}

.dream-dialog__actions {
  position: absolute;
  top: 20px;
  display: flex;
  align-items: center;
  gap: 14px; /* right 由内联 style 下发（给关闭按钮让位） */
}
.dream-dialog__action {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-text-placeholder, #909399);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
  transition: color 0.2s;

  &:hover {
    color: var(--el-color-primary, #409eff);
  }
  &:focus {
    outline: none;
  }
}
</style>