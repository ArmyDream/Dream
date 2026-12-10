<template>
  <!-- 底部版权条：由「项目配置 → 显示底部版权」控制，默认关闭 -->
  <footer class="app-footer">
    Copyright © {{ year }} {{ appName }}
  </footer>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'AppFooter',
  computed: {
    ...mapGetters(['appName']),
    year() {
      return new Date().getFullYear()
    }
  }
}
</script>

<style lang="scss" scoped>
.app-footer {
  flex-shrink: 0;
  height: 34px;
  line-height: 34px;
  text-align: center;
  font-size: 12px;
  color: var(--color-text-placeholder);
  background: var(--color-bg);
  border-top: 1px solid var(--color-border);
}
</style>
