<template>
  <!-- 内容区全屏切换：置于表格工具栏，图标按钮风格与其它工具栏按钮一致（提示同样用 el-tooltip 气泡） -->
  <el-tooltip :content="isFullscreen ? '退出全屏' : '全屏'" placement="bottom" :open-delay="300">
    <el-button
      icon="el-icon-full-screen"
      circle
      :class="{ 'is-full': isFullscreen }"
      @click="toggle"
    />
  </el-tooltip>
</template>

<script>
/**
 * 内容区全屏：body 加 content-fullscreen 隐藏侧栏/顶栏/标签让正文铺满，同时调用原生全屏 API 去掉浏览器外壳。
 * 全屏目标必须是 documentElement 而不是正文容器——el-select、日期面板等弹层挂在 body 下，
 * 若只对子元素原生全屏会被浏览器裁掉；ESC 退出由 fullscreenchange 兜底同步状态。
 */
export default {
  name: 'FullscreenToggle',
  data() {
    return {
      /** 当前是否处于全屏（含仅隐藏导航的降级全屏） */
      isFullscreen: false
    }
  },
  /** 挂载时监听原生全屏变化，用于 ESC 退出时同步状态 */
  mounted() {
    document.addEventListener('fullscreenchange', this.syncState)
  },
  /** 卸载时移除监听，避免内存泄漏 */
  beforeDestroy() {
    document.removeEventListener('fullscreenchange', this.syncState)
  },
  methods: {
    /**
     * 进入全屏：body 加 content-fullscreen 隐藏导航，同时请求原生全屏。
     * iframe 未授权 fullscreen 时原生 API 会 reject，保留仅隐藏导航的效果。
     */
    enter() {
      this.isFullscreen = true
      document.body.classList.add('content-fullscreen')
      const promise = document.documentElement.requestFullscreen && document.documentElement.requestFullscreen()
      // iframe 未授权 allow="fullscreen" 时 reject，保留仅隐藏导航的全屏效果
      if (promise && promise.catch) promise.catch(() => {})
    },
    /** 退出全屏：移除 body 样式类并退出原生全屏 */
    exit() {
      this.isFullscreen = false
      document.body.classList.remove('content-fullscreen')
      if (document.fullscreenElement) document.exitFullscreen()
    },
    /** 切换全屏状态 */
    toggle() {
      if (this.isFullscreen) this.exit()
      else this.enter()
    },
    /** 用户按 ESC 退出原生全屏时，浏览器不会通知 JS 之外的状态，需同步移除样式类 */
    syncState() {
      if (!document.fullscreenElement && this.isFullscreen) this.exit()
    }
  }
}
</script>

<style lang="scss" scoped>
/* 全屏态高亮，提示再次点击可退出（Element 图标库没有「退出全屏」图标） */
.el-button.is-full {
  color: var(--el-color-primary, #409eff);
  border-color: var(--el-color-primary, #409eff);
}
</style>
