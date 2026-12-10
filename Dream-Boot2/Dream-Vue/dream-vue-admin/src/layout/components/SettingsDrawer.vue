<template>
  <!-- 项目配置面板：主题模式 / 主题色 / 侧边栏主题 / 布局风格 / 标签页与页签图标 / 页签持久化开关 -->
  <!-- 用封装的 BaseDrawer：自带标题栏样式、统一图标按钮气泡；配置面板不需要缩放/停靠/底栏，全部关闭 -->
  <BaseDrawer
    :visible.sync="drawerVisible"
    title="项目配置"
    direction="rtl"
    size="280px"
    :maximizable="false"
    :minimizable="false"
    :resizable="false"
    :show-footer="false"
  >
    <div class="settings-drawer">
      <div class="setting-block">
        <div class="setting-label">主题模式</div>
        <div class="mode-list">
          <div
            v-for="item in modeOptions"
            :key="item.value"
            class="mode-item"
            :class="{ active: themeMode === item.value }"
            @click="setMode(item.value)"
          >
            <i :class="item.icon" />
            <span>{{ item.label }}</span>
          </div>
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label">侧边栏主题</div>
        <div class="sidebar-theme-list">
          <div
            v-for="item in sidebarThemes"
            :key="item.value"
            class="sidebar-theme-item"
            :class="{ active: sidebarTheme === item.value }"
            @click="setSidebarTheme(item.value)"
          >
            <span class="preview" :style="{ background: item.color }" />
            <span class="name">{{ item.label }}</span>
          </div>
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label">主题色</div>
        <div class="color-list">
          <span
            v-for="color in primaryColors"
            :key="color"
            class="color-dot"
            :class="{ active: color === themePrimary }"
            :style="{ background: color }"
            @click="setPrimary(color)"
          />
          <el-color-picker
            :value="themePrimary"
            size="small"
            class="color-picker"
            @change="setPrimary"
          />
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label">布局风格</div>
        <div class="layout-list">
          <div
            v-for="item in layoutOptions"
            :key="item.value"
            class="layout-item"
            :class="{ active: layoutStyle === item.value }"
            @click="handleLayout(item.value)"
          >
            <i :class="item.icon" />
            <span>{{ item.label }}</span>
          </div>
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label row">
          <span>显示标签页</span>
          <el-switch :value="showTagsView" @change="handleShowTags" />
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label row">
          <span>显示页签图标</span>
          <el-switch :value="showTagsIcon" @change="handleShowTagsIcon" />
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-label row">
          <span>刷新后保留页签</span>
          <el-switch :value="persistTags" @change="handlePersistTags" />
        </div>
        <div class="setting-tip">关闭后刷新只留当前页；已有的页签快照会一并清掉</div>
      </div>

      <div class="setting-block">
        <div class="setting-label row">
          <span>显示底部版权</span>
          <el-switch :value="showFooter" @change="handleShowFooter" />
        </div>
        <div class="setting-tip">默认关闭；开启后内容区底部显示「Copyright © 年份 + 系统名称」</div>
      </div>

      <el-button
        type="danger"
        plain
        size="small"
        icon="el-icon-refresh-left"
        class="reset-btn"
        @click="handleReset"
      >恢复默认</el-button>
    </div>
  </BaseDrawer>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'SettingsDrawer',
  props: {
    visible: { type: Boolean, default: false }
  },
  data() {
    return {
      primaryColors: [
        '#409EFF', '#1677FF', '#2F54EB', '#722ED1', '#EB2F96',
        '#F5222D', '#FA541C', '#FA8C16', '#FADB14', '#52C41A',
        '#13C2C2', '#667EEA'
      ],
      sidebarThemes: [
        { value: 'dark', label: '深蓝黑', color: '#001529' },
        { value: 'light', label: '浅色', color: '#ffffff' },
        { value: 'blue', label: '藏青蓝', color: '#0d2440' },
        { value: 'purple', label: '暗紫', color: '#241b3a' },
        { value: 'green', label: '墨绿', color: '#122b21' },
        { value: 'gray', label: '石墨灰', color: '#26292e' }
      ],
      modeOptions: [
        { value: 'light', label: '浅色', icon: 'el-icon-sunny' },
        { value: 'dark', label: '深色', icon: 'el-icon-moon' },
        { value: 'eye', label: '护眼', icon: 'el-icon-view' },
        { value: 'auto', label: '跟随系统', icon: 'el-icon-monitor' }
      ],
      layoutOptions: [
        { value: 'classic', label: '经典侧边', icon: 'el-icon-s-fold' },
        { value: 'topnav', label: '顶部导航', icon: 'el-icon-s-home' },
        { value: 'columns', label: '双列菜单', icon: 'el-icon-s-operation' },
        { value: 'mix', label: '混合导航', icon: 'el-icon-s-grid' },
        { value: 'full', label: '内容全屏', icon: 'el-icon-full-screen' }
      ]
    }
  },
  computed: {
    ...mapGetters(['themeMode', 'themePrimary', 'layoutStyle', 'sidebarTheme', 'showTagsView', 'showTagsIcon', 'persistTags', 'showFooter']),
    drawerVisible: {
      get() { return this.visible },
      set(val) { this.$emit('update:visible', val) }
    }
  },
  methods: {
    setMode(mode) {
      this.$store.dispatch('theme/setMode', mode)
    },
    setSidebarTheme(theme) {
      this.$store.dispatch('settings/setSidebarTheme', theme)
    },
    setPrimary(color) {
      if (color) this.$store.dispatch('theme/setPrimary', color)
    },
    handleLayout(style) {
      this.$store.dispatch('settings/setLayoutStyle', style)
    },
    handleShowTags(show) {
      this.$store.dispatch('settings/setShowTags', show)
    },
    handleShowTagsIcon(show) {
      this.$store.dispatch('settings/setShowTagsIcon', show)
    },
    handlePersistTags(show) {
      this.$store.dispatch('settings/setPersistTags', show)
    },
    handleShowFooter(show) {
      this.$store.dispatch('settings/setShowFooter', show)
    },
    /** 恢复默认：主题与布局设置全部还原 */
    handleReset() {
      this.$confirm('确定恢复默认配置吗？主题与布局设置将还原。', '提示', { type: 'warning' }).then(() => {
        this.$store.dispatch('theme/resetTheme')
        this.$store.dispatch('settings/resetSettings')
        this.$message.success('已恢复默认配置')
      }).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
/* BaseDrawer 的 .dream-drawer__content 自带 20px 内边距，内容无需再叠加 */
.setting-block {
  margin-bottom: 24px;
}
.setting-label {
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--color-text-secondary);
  &.row {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }
}
.color-list {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.color-dot {
  width: 20px;
  height: 20px;
  border-radius: 4px;
  cursor: pointer;
  border: 1px solid rgba(0, 0, 0, 0.08);
  transition: transform 0.15s, box-shadow 0.15s;
  &:hover {
    transform: scale(1.1);
  }
  &.active {
    box-shadow: 0 0 0 2px var(--color-card-bg), 0 0 0 4px var(--el-color-primary, #409eff);
    transform: scale(1.15);
    border-color: transparent;
  }
}
.color-picker {
  vertical-align: middle;
}
/* 侧边栏主题色卡 */
.sidebar-theme-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}
.sidebar-theme-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 8px 6px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-base);
  cursor: pointer;
  color: var(--color-text-secondary);
  transition: all 0.2s;
  .preview {
    width: 100%;
    height: 24px;
    border-radius: 3px;
    border: 1px solid var(--color-border-light);
    margin-bottom: 6px;
  }
  .name {
    font-size: 12px;
    white-space: nowrap;
  }
  &:hover {
    border-color: var(--el-color-primary, #409eff);
    color: var(--el-color-primary, #409eff);
  }
  &.active {
    border-color: var(--el-color-primary, #409eff);
    color: var(--el-color-primary, #409eff);
    background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.1);
    box-shadow: 0 0 0 1px var(--el-color-primary, #409eff) inset;
  }
}
.reset-btn {
  width: 100%;
  margin-bottom: 20px;
}
.setting-tip {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--color-text-placeholder);
}
.mode-list,
.layout-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}
.mode-item,
.layout-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 12px 4px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-base);
  cursor: pointer;
  color: var(--color-text-secondary);
  transition: all 0.2s;
  i {
    font-size: 20px;
    margin-bottom: 6px;
  }
  span {
    font-size: 12px;
    white-space: nowrap;
  }
  &:hover {
    border-color: var(--el-color-primary, #409eff);
    color: var(--el-color-primary, #409eff);
  }
  &.active {
    border-color: var(--el-color-primary, #409eff);
    color: var(--el-color-primary, #409eff);
    background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.1);
    box-shadow: 0 0 0 1px var(--el-color-primary, #409eff) inset;
  }
}
</style>