<template>
  <!-- 标签页：卡片风格，超出宽度可滚轮/箭头横向滚动，右键 / 下拉菜单支持关闭当前/其它/左侧/右侧/全部 -->
  <div class="tags-view-container">
    <el-tooltip v-show="canScrollLeft" content="向左滚动" placement="bottom" :open-delay="300">
      <span class="tags-nav-btn" @click="scrollBy(-200)">
        <i class="el-icon-arrow-left" />
      </span>
    </el-tooltip>
    <!-- 原生横向滚动条隐藏，改用滚轮 + 箭头；flex 子项必须 min-width:0 才会收缩，否则标签多时整条被撑破 -->
    <div ref="scroll" class="tags-scroll" @wheel="handleWheel" @scroll.passive="updateNavState">
      <div class="tags-wrap">
        <!-- 标题用 el-tooltip 而不是原生 title：长菜单名悬浮时看的是同一套主题气泡 -->
        <el-tooltip
          v-for="tag in visitedViews"
          :key="tag.path"
          :content="tag.title"
          placement="bottom"
          :open-delay="400"
        >
          <router-link
            class="tags-view-item"
            :class="{ active: isActive(tag) }"
            :to="{ path: tag.path, query: tag.query }"
            @contextmenu.prevent.native="openMenu(tag, $event)"
          >
            <!-- 开启图标时用菜单图标替代首页圆点，关闭则完全恢复原样 -->
            <i v-if="showTagsIcon" class="tag-icon" :class="tagIcon(tag)" />
            <span v-else-if="tag.affix" class="affix-dot" />
            <span class="tag-title">{{ tag.title }}</span>
            <i v-if="!tag.affix" class="el-icon-close" @click.prevent.stop="closeSelectedTag(tag)" />
          </router-link>
        </el-tooltip>
      </div>
    </div>
    <el-tooltip v-show="canScrollRight" content="向右滚动" placement="bottom" :open-delay="300">
      <span class="tags-nav-btn" @click="scrollBy(200)">
        <i class="el-icon-arrow-right" />
      </span>
    </el-tooltip>

    <el-dropdown class="tags-options" trigger="click" @command="handleDropdownCommand">
      <span class="tags-options-btn"><i class="el-icon-arrow-down" /></span>
      <el-dropdown-menu slot="dropdown">
        <el-dropdown-item command="closeOthers" :disabled="visitedViews.length <= 1">关闭其它</el-dropdown-item>
        <el-dropdown-item command="closeLeft">关闭左侧</el-dropdown-item>
        <el-dropdown-item command="closeRight">关闭右侧</el-dropdown-item>
        <el-dropdown-item command="closeAll" :disabled="visitedViews.length <= 1">关闭全部</el-dropdown-item>
      </el-dropdown-menu>
    </el-dropdown>

    <ul v-show="visible" class="contextmenu" :style="{ left: left + 'px', top: top + 'px' }">
      <li @click="refreshSelectedTag(selectedTag)">刷新页面</li>
      <li @click="closeSelectedTag(selectedTag)">关闭当前</li>
      <li @click="closeOthersTags(selectedTag)">关闭其它</li>
      <li @click="closeLeftTags(selectedTag)">关闭左侧</li>
      <li @click="closeRightTags(selectedTag)">关闭右侧</li>
      <li @click="closeAllTags">关闭全部</li>
    </ul>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'TagsView',
  data() {
    return {
      visible: false,
      top: 0,
      left: 0,
      selectedTag: {},
      canScrollLeft: false,
      canScrollRight: false
    }
  },
  computed: {
    ...mapGetters(['visitedViews', 'showTagsIcon'])
  },
  watch: {
    $route() {
      this.addTags()
      this.closeMenu()
      // 切到已存在的标签时 visitedViews 不变，需主动滚过去
      this.$nextTick(() => {
        this.scrollToActive()
        this.updateNavState()
      })
    },
    visitedViews() {
      this.$nextTick(() => {
        this.scrollToActive()
        this.updateNavState()
      })
    }
  },
  mounted() {
    this.addTags()
    this.$nextTick(this.scrollToActive)
    document.addEventListener('click', this.closeMenu)
    this.observeNavState()
  },
  beforeDestroy() {
    document.removeEventListener('click', this.closeMenu)
    if (this.resizeObserver) this.resizeObserver.disconnect()
  },
  methods: {
    isActive(tag) {
      return tag.path === this.$route.path
    },
    /** 图标现取路由 meta：标签会跨会话持久化，存进去的话老标签永远补不上图标 */
    tagIcon(tag) {
      const meta = this.$router.resolve(tag.path).route.meta
      return (meta && meta.icon) || 'el-icon-menu'
    },
    /** 容器宽度变化（侧栏折叠、窗口缩放）后重新判断左右箭头是否需要 */
    observeNavState() {
      this.updateNavState()
      if (typeof ResizeObserver === 'undefined') return
      this.resizeObserver = new ResizeObserver(() => this.updateNavState())
      this.resizeObserver.observe(this.$el)
    },
    updateNavState() {
      const el = this.$refs.scroll
      if (!el) return
      this.canScrollLeft = el.scrollLeft > 0
      this.canScrollRight = el.scrollLeft + el.clientWidth < el.scrollWidth - 1
    },
    scrollBy(offset) {
      const el = this.$refs.scroll
      if (el) el.scrollBy({ left: offset, behavior: 'smooth' })
    },
    /** 鼠标滚轮默认纵向，转成标签横向滚动；触控板横滑保持原生行为 */
    handleWheel(e) {
      const el = this.$refs.scroll
      if (!el || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return
      e.preventDefault()
      el.scrollLeft += e.deltaMode === 1 ? e.deltaY * 16 : e.deltaY
    },
    /** 新标签/路由切换后把激活标签滚入可视区，否则溢出时看不见当前页 */
    scrollToActive() {
      const el = this.$refs.scroll
      const active = el && el.querySelector('.tags-view-item.active')
      if (!active) return
      const left = active.offsetLeft - el.offsetLeft
      const right = left + active.offsetWidth
      if (left < el.scrollLeft) el.scrollLeft = Math.max(0, left - 16)
      else if (right > el.scrollLeft + el.clientWidth) el.scrollLeft = right - el.clientWidth + 16
    },
    /** 当前路由加入标签，并在页面渲染后补写真实组件 name 供 keep-alive 缓存 */
    addTags() {
      const { name, path, fullPath, query } = this.$route
      // /redirect 中转路由也会触发本方法，放过它才不会留下一枚「中转刷新」标签（标签现在会持久化，残留就洗不掉）
      if (name && name !== 'Redirect') {
        this.$store.dispatch('tagsView/addView', {
          path,
          fullPath,
          query,
          name,
          title: this.$route.meta && this.$route.meta.title,
          affix: this.$route.meta && this.$route.meta.affix
        })
        this.syncCacheName(path)
      }
    },
    /** 从当前路由渲染实例中读取页面组件 name（路由 name 是菜单 ID，不能直接用于 keep-alive） */
    resolveCacheName() {
      const matched = this.$route.matched || []
      for (let i = matched.length - 1; i >= 0; i--) {
        const instances = matched[i].instances || {}
        const instance = instances.default || Object.values(instances)[0]
        const name = instance && instance.$options && instance.$options.name
        if (name) return name
      }
      return ''
    },
    /**
     * 异步组件首次进入时实例可能尚未就绪，渲染后重试几次；
     * path 已切换则停止，避免给新页面写入旧组件名。
     */
    syncCacheName(path, attempt = 0) {
      this.$nextTick(() => {
        if (this.$route.path !== path) return
        const cacheName = this.resolveCacheName()
        if (cacheName) {
          this.$store.dispatch('tagsView/setCacheName', { path, cacheName })
          return
        }
        if (attempt < 3) {
          setTimeout(() => this.syncCacheName(path, attempt + 1), 50)
        }
      })
    },
    openMenu(tag, e) {
      this.visible = true
      this.selectedTag = tag
      this.left = e.clientX
      this.top = e.clientY
    },
    closeMenu() {
      this.visible = false
    },
    /** 关闭后若当前页被关，跳到最后一个标签 */
    toLastView(views) {
      const latest = views[views.length - 1]
      if (latest) {
        this.$router.push(latest.fullPath || latest.path)
      } else {
        this.$router.push('/')
      }
    },
    closeSelectedTag(tag) {
      this.$store.dispatch('tagsView/delView', tag).then(views => {
        if (this.isActive(tag)) this.toLastView(views)
      })
    },
    /** 刷新当前：先移除缓存，经 /redirect 中转路由触发组件重挂载 */
    refreshSelectedTag(view) {
      this.$store.dispatch('tagsView/delCachedView', view).then(() => {
        const { fullPath } = view
        this.$nextTick(() => {
          this.$router.replace({ path: '/redirect' + fullPath })
        })
      })
    },
    closeOthersTags(tag) {
      this.$store.dispatch('tagsView/delOthersViews', tag).then(views => {
        if (!this.isActive(tag)) this.$router.push(tag.fullPath || tag.path)
      })
    },
    closeLeftTags(tag) {
      this.$store.dispatch('tagsView/delLeftViews', tag)
    },
    closeRightTags(tag) {
      this.$store.dispatch('tagsView/delRightViews', tag)
    },
    closeAllTags() {
      this.$store.dispatch('tagsView/delAllViews').then(views => {
        if (!views.some(v => v.path === this.$route.path)) this.toLastView(views)
      })
    },
    handleDropdownCommand(command) {
      const current = this.visitedViews.find(v => v.path === this.$route.path) || this.visitedViews[0]
      const handlers = {
        closeOthers: () => current && this.closeOthersTags(current),
        closeLeft: () => current && this.closeLeftTags(current),
        closeRight: () => current && this.closeRightTags(current),
        closeAll: () => this.closeAllTags()
      }
      handlers[command] && handlers[command]()
    }
  }
}
</script>

<style lang="scss" scoped>
.tags-view-container {
  position: relative;
  display: flex;
  align-items: center;
  height: 42px;
  padding: 0 12px;
  background: var(--color-header-bg);
  border-bottom: 1px solid var(--color-header-border, var(--color-border-light));
}
.tags-scroll {
  flex: 1;
  min-width: 0;
  height: 100%;
  overflow-x: auto;
  overflow-y: hidden;
  white-space: nowrap;
  /* 滚动条隐藏，横向浏览交给滚轮与左右箭头 */
  scrollbar-width: none;
  -ms-overflow-style: none;
  &::-webkit-scrollbar {
    display: none;
  }
}
.tags-nav-btn {
  flex-shrink: 0;
  width: 24px;
  height: 28px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: var(--color-text-secondary);
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
  &:hover {
    color: var(--el-color-primary, #409eff);
    background: var(--color-bg);
  }
}
.tags-wrap {
  display: inline-flex;
  align-items: center;
  height: 100%;
  /* 用 gap 统一控制标签间距，最后一枚不再残留 margin-right 造成的空白；4px 取若依的 margin-left */
  gap: 4px;
}
.tags-view-item {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  height: 28px;
  padding: 0 10px;
  font-size: 13px;
  color: var(--color-text-secondary);
  background: transparent;
  /* 保留透明边框只占位，视觉上不显示边框，避免 hover 时元素跳动 */
  border: 1px solid transparent;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
  .tag-title {
    line-height: 1;
    /* 长菜单名截断，保证一屏能容纳更多标签 */
    max-width: 120px;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  .tag-icon {
    margin-right: 6px;
    font-size: 14px;
  }
  .affix-dot {
    width: 8px;
    height: 8px;
    margin-right: 6px;
    border-radius: 50%;
    background: var(--el-color-primary, #409eff);
  }
  .el-icon-close {
    margin-left: 4px;
    font-size: 14px;
    border-radius: 50%;
    opacity: 0;
    transition: all 0.2s;
    &:hover {
      color: #fff;
      background-color: #c0c4cc;
    }
  }
  &:hover {
    color: var(--el-color-primary, #409eff);
    background: color-mix(in srgb, var(--el-color-primary, #409eff) 12%, transparent);
    .el-icon-close {
      opacity: 1;
    }
  }
  &.active {
    color: var(--el-color-primary, #409eff);
    /* 选中只在标签底部加主题色指示线，背景与边框保持原样，不整块染色 */
    box-shadow: inset 0 -2px 0 var(--el-color-primary, #409eff);
    .el-icon-close {
      opacity: 1;
    }
  }
}
.tags-options {
  flex-shrink: 0;
  margin-left: 4px;
  .tags-options-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 28px;
    height: 28px;
    font-size: 14px;
    color: var(--color-text-secondary);
    cursor: pointer;
    transition: all 0.2s;
    &:hover {
      color: var(--el-color-primary, #409eff);
      background: var(--color-bg);
      border-radius: 4px;
    }
  }
}
.contextmenu {
  position: fixed;
  z-index: 3000;
  min-width: 110px;
  margin: 0;
  padding: 4px 0;
  list-style: none;
  background: var(--color-card-bg);
  border-radius: 4px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.15);
  li {
    padding: 6px 14px;
    font-size: 13px;
    color: var(--color-text);
    cursor: pointer;
    &:hover {
      color: var(--el-color-primary, #409eff);
      background: var(--color-bg);
    }
  }
}
</style>