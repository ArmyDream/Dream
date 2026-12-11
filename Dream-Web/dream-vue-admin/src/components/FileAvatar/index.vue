<template>
  <!--
    文件头像：avatar 等字段统一存文件 id，本组件负责异步解析成可展示地址。
    - value 支持：文件 id / 存储路径 / 完整 URL / 逗号分隔多值（默认取第一个）
    - 加载失败或无值时由 el-avatar 兜底显示 icon，不出现破图
  -->
  <el-avatar :size="size" :src="url" :icon="icon" :shape="shape" v-bind="$attrs" v-on="$listeners" />
</template>

<script>
import { resolveFileSource, splitFileRefs } from '@/utils/file'

export default {
  name: 'FileAvatar',
  props: {
    /** 文件引用：id / 路径 / URL / 逗号分隔（取第一个） */
    value: { type: [String, Number], default: '' },
    /** 头像尺寸，同 el-avatar */
    size: { type: [Number, String], default: 36 },
    /** 无图时的兜底图标 */
    icon: { type: String, default: 'el-icon-user-solid' },
    /** 形状：circle / square */
    shape: { type: String, default: 'circle' }
  },
  data() {
    return {
      url: '',
      /** 解析序号：竞态时只采用最后一次解析结果 */
      resolveSeq: 0
    }
  },
  watch: {
    value: {
      immediate: true,
      handler(value) {
        this.resolve(value)
      }
    }
  },
  methods: {
    async resolve(value) {
      const seq = ++this.resolveSeq
      // 逗号分隔的多文件引用，头像场景默认显示第一个
      const first = splitFileRefs(value)[0] || ''
      const url = await resolveFileSource(first)
      if (seq === this.resolveSeq) this.url = url
    }
  }
}
</script>
