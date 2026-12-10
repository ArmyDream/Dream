<template>
  <!--
    图标选择：el-popover + 图标网格，输入框展示已选图标。
    - 图标清单构建期从 element-ui 注入，项目启动即可用
    - v-model / :value.sync 存图标 class 全名（如 el-icon-setting）；支持搜索、点击选中高亮、清空
  -->
  <el-popover
    v-model="visible"
    placement="bottom-start"
    trigger="click"
    width="360"
    append-to-body
    popper-class="icon-select-popper"
    :disabled="disabled"
  >
    <div class="icon-select">
      <!-- 搜索 + 清空：选中后可通过清空按钮移除图标 -->
      <div class="icon-select__head">
        <el-input
          ref="searchInput"
          v-model="keyword"
          size="small"
          placeholder="搜索图标"
          prefix-icon="el-icon-search"
          clearable
        />
        <el-button size="mini" type="text" :disabled="!value" @click="clearIcon">清空</el-button>
      </div>
      <div v-if="!filteredIcons.length" class="icon-select__empty">无匹配图标</div>
      <ul v-else class="icon-select__list">
        <el-tooltip
          v-for="name in filteredIcons"
          :key="name"
          :content="name"
          placement="top"
          :open-delay="300"
        >
          <li
            class="icon-select__item"
            :class="{ 'is-active': name === value }"
            @click="selectIcon(name)"
          >
            <i :class="name" />
            <span>{{ shortName(name) }}</span>
          </li>
        </el-tooltip>
      </ul>
    </div>
    <el-input
      slot="reference"
      :value="value"
      :disabled="disabled"
      placeholder="点击选择图标"
      readonly
    >
      <i v-if="value" slot="prefix" :class="value" />
    </el-input>
  </el-popover>
</template>

<script>
/**
 * IconSelect —— Element UI 图标选择器：el-popover + 搜索框 + 图标网格。
 * 图标清单从 Element UI 样式表动态提取（getElementIcons），不写死；选中 emit input/change。
 */
import { getElementIcons } from '@/utils/icons'

export default {
  name: 'IconSelect',
  props: {
    /** 选中的图标 class 全名（v-model），如 el-icon-user */
    value: { type: String, default: '' },
    /** 是否禁用选择 */
    disabled: { type: Boolean, default: false }
  },
  data() {
    return {
      /** 弹层显示状态 */
      visible: false,
      /** 搜索关键词 */
      keyword: '',
      /** 图标清单在挂载时从 Element UI 样式表中提取，避免写死 */
      icons: []
    }
  },
  computed: {
    /** 按关键词过滤图标名（大小写不敏感） */
    filteredIcons() {
      const keyword = this.keyword.trim().toLowerCase()
      return keyword ? this.icons.filter(name => name.indexOf(keyword) > -1) : this.icons
    }
  },
  created() {
    this.icons = getElementIcons()
  },
  watch: {
    visible(val) {
      // 关闭时清空关键词；打开时自动聚焦搜索框，直接输入即可过滤
      if (!val) {
        this.keyword = ''
        return
      }
      this.$nextTick(() => {
        const input = this.$refs.searchInput
        if (input) input.focus()
      })
    }
  },
  methods: {
    /**
     * 图标全名 -> 短名（去掉 el-icon- 前缀，仅用于列表展示）。
     *
     * @param {String} name 图标 class 全名
     */
    shortName(name) {
      return name.replace(/^el-icon-/, '')
    },
    /**
     * 选中图标：emit input/change 并关闭弹层。
     *
     * @param {String} name 图标 class 全名
     */
    selectIcon(name) {
      if (this.disabled) return
      this.$emit('input', name)
      this.$emit('change', name)
      this.visible = false
    },
    /** 清空已选图标 */
    clearIcon() {
      this.selectIcon('')
    }
  }
}
</script>

<style lang="scss">
/* popper 渲染到 body，需全局选择器（类名唯一，不影响其他组件） */
.icon-select-popper {
  .icon-select {
    /* 搜索框与清空按钮同一行 */
    &__head {
      display: flex;
      align-items: center;

      .el-input {
        flex: 1;
        min-width: 0;
      }
      .el-button {
        margin-left: 8px;
        padding: 0 4px;
      }
    }
    &__list {
      max-height: 260px;
      overflow-y: auto;
      overflow-x: hidden;
      display: grid;
      /* minmax(0, 1fr) 允许列宽压缩，避免长名称撑出横向滚动条 */
      grid-template-columns: repeat(5, minmax(0, 1fr));
      gap: 2px 4px;
      padding: 0;
      margin: 8px 0 0;
      list-style: none;
    }
    &__item {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      min-width: 0;
      box-sizing: border-box;
      padding: 6px 2px;
      font-size: 20px;
      color: var(--color-text-secondary, #606266);
      border: 1px solid transparent;
      border-radius: 4px;
      cursor: pointer;

      span {
        margin-top: 4px;
        width: 100%;
        font-size: 11px;
        text-align: center;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }
      &:hover {
        color: var(--color-primary, #409eff);
        background: var(--color-bg, #f5f7fa);
      }
      &.is-active {
        color: var(--color-primary, #409eff);
        border-color: var(--color-primary, #409eff);
        background: var(--color-bg, #f5f7fa);
      }
    }
    &__empty {
      padding: 24px 0;
      text-align: center;
      font-size: 12px;
      color: var(--color-text-secondary, #909399);
    }
  }
}
</style>
