<template>
  <!-- 递归渲染菜单项：单个子节点直接渲染，多个子节点渲染子菜单 -->
  <div v-if="!item.hidden">
    <template v-if="onlyOneChild && (!onlyOneChild.children || !onlyOneChild.children.length)">
      <el-menu-item :index="resolvePath(onlyOneChild.path)">
        <i :class="(onlyOneChild.meta && onlyOneChild.meta.icon) || (item.meta && item.meta.icon) || 'el-icon-menu'" />
        <span slot="title">{{ (onlyOneChild.meta && onlyOneChild.meta.title) || (item.meta && item.meta.title) }}</span>
      </el-menu-item>
    </template>
    <el-submenu v-else :index="resolvePath(item.path)">
      <template slot="title">
        <i :class="(item.meta && item.meta.icon) || 'el-icon-menu'" />
        <span slot="title">{{ item.meta && item.meta.title }}</span>
      </template>
      <SidebarItem
        v-for="child in visibleChildren"
        :key="child.path"
        :item="child"
        :base-path="resolvePath(child.path)"
      />
    </el-submenu>
  </div>
</template>

<script>
export default {
  name: 'SidebarItem',
  props: {
    item: {
      type: Object,
      required: true
    },
    basePath: {
      type: String,
      default: ''
    }
  },
  computed: {
    visibleChildren() {
      return (this.item.children || []).filter(c => !c.hidden)
    },
    // 只有一个可见子节点时直接渲染该子节点
    onlyOneChild() {
      if (this.visibleChildren.length === 1) {
        return this.visibleChildren[0]
      }
      if (this.visibleChildren.length === 0) {
        return { ...this.item, path: '', noShowingChildren: true }
      }
      return null
    }
  },
  methods: {
    resolvePath(routePath) {
      if (!routePath) return this.basePath
      if (routePath.startsWith('/')) return routePath
      // 拼接相对路径：basePath + '/' + routePath（去重斜杠）
      return `${this.basePath}/${routePath}`.replace(/\/+/g, '/')
    }
  }
}
</script>
