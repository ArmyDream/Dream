<template>
  <!--
    单元格渲染器：按列定义的渲染元数据出内容，业务没给 #col-xxx 插槽时才有它。
    - show_type 互斥：text（默认）/ tag / switch / image，未识别一律按 text
    - copyable / clickable / change_confirm / format 是正交开关，任何 show_type 都能叠加
    - 标志位同时接受后端的 true 和前端默认列习惯写的 '1'（1=是）
    - image 的值可以是逗号分隔的多个地址/路径/文件 id：显示首图缩略 +「+N」角标，点开预览可翻页看全部；
      文件 id 通过批量接口异步解析成地址，加载期间不显示破图
    - 复制的是原始值（编码/URI/IP 这类要粘出去的内容）；切换与点击只发事件，落库由业务决定
  -->
  <span class="table-cell">
    <el-switch
      v-if="isSwitch"
      :value="switchOn"
      @change="handleSwitch"
    />
    <span v-else-if="isImage" class="cell-images">
      <el-image
        v-if="imageUrls.length"
        :src="imageUrls[0]"
        :preview-src-list="imageUrls"
        fit="cover"
        class="cell-image"
      />
      <!-- 解析中/解析失败：显示占位图标，避免把文件 id 原文或破图渲染到表格里 -->
      <span v-else-if="!isEmptyValue" class="cell-image cell-image--empty"><i class="el-icon-picture-outline" /></span>
      <span v-if="imageUrls.length > 1" class="cell-image-count">+{{ imageUrls.length - 1 }}</span>
    </span>
    <span v-else :class="contentClass" @click="handleClick">
      <DictTag v-if="isTag && col.dictCode" :value="value" :dict-code="col.dictCode" />
      <el-tag v-else-if="isTag" size="small" type="info">{{ displayText }}</el-tag>
      <template v-else>{{ displayText }}</template>
    </span>
    <CopyText
      v-if="isCopyable"
      class="cell-copy"
      :text="value"
      :show-text="false"
      tooltip="复制本列值"
    />
  </span>
</template>

<script>
import { formatTime } from '@/utils'
import { getDictItem } from '@/utils/dict'
import { resolveFileSources } from '@/utils/file'

export default {
  name: 'TableCell',
  props: {
    /** 列配置（后端合并视图或前端 defaultColumns 的一项） */
    col: {
      type: Object,
      required: true
    },
    /** 当前行数据 */
    row: {
      type: Object,
      required: true
    }
  },
  data() {
    return {
      /** image 列的展示地址：文件 id 需异步解析（含逗号分隔多值） */
      imageUrls: [],
      imageSeq: 0
    }
  },
  created() {
    // 预热本页字典：switch 的确认文案要标签文本，第一次点击时字典还没 loaded 会念出原值
    if (this.col.dictCode) getDictItem(this.col.dictCode, this.value)
  },
  watch: {
    value: {
      immediate: true,
      handler(value) {
        this.resolveImages(value)
      }
    }
  },
  computed: {
    value() {
      return this.row[this.col.field]
    },
    showType() {
      return this.col.showType || 'text'
    },
    isSwitch() {
      return this.showType === 'switch'
    },
    isImage() {
      return this.showType === 'image'
    },
    isTag() {
      return this.showType === 'tag'
    },
    isCopyable() {
      return this.flagOn(this.col.copyable) && !this.isEmptyValue
    },
    isLink() {
      return this.flagOn(this.col.clickable) && !this.isEmptyValue
    },
    isEmptyValue() {
      return this.value === null || this.value === undefined || this.value === ''
    },
    /** image 列地址由 watch 异步解析（支持文件 id），此处不再同步计算 */
    /** 文本列可点就变蓝；tag/image 自带配色，只给手型光标 */
    contentClass() {
      if (!this.isLink) return ''
      return this.isTag ? 'cell-clickable' : 'cell-link'
    },
    /** 开关当前状态：值等于开启值才算打开，未配 activeValue 时不为真 */
    switchOn() {
      const on = this.col.activeValue
      return on !== null && on !== undefined && String(this.value) === String(on)
    },
    displayText() {
      return this.formatValue(this.value)
    }
  },
  methods: {
    /** image 列异步解析：逗号拆开逐个解（id/路径/URL 混合），竞态只取最后一次结果 */
    async resolveImages(value) {
      const seq = ++this.imageSeq
      if (!this.isImage) return
      const urls = await resolveFileSources(value)
      if (seq === this.imageSeq) this.imageUrls = urls
    },
    /** 后端下发 Boolean、前端默认列可能写 '1'（1=是），两种都认 */
    flagOn(flag) {
      return flag === true || flag === '1'
    },
    /**
     * 只格式化时间戳/数字：接口已返回格式化好的字符串就原样输出，
     * 否则会把 '2026-01-02 03:04:05' 再解析一遍，多一次无谓的时区换算。
     */
    formatValue(value) {
      const pattern = this.col.format
      if (!pattern || value === null || value === undefined || value === '') {
        return value
      }
      const isRawTime = value instanceof Date || (typeof value === 'number' && value > 0)
      if (isRawTime && /[YMDHms]/.test(pattern)) {
        return formatTime(value, pattern)
      }
      const isNumber = typeof value === 'number' || (typeof value === 'string' && /^-?\d+(\.\d+)?$/.test(value))
      if (isNumber && /[#0]/.test(pattern) && !/[YMDHms]/.test(pattern)) {
        return this.formatNumber(Number(value), pattern)
      }
      return value
    },
    /** 数字模式按小数位数生效，#,##0.00 额外加千分位 */
    formatNumber(num, pattern) {
      const decimals = (pattern.split('.')[1] || '').replace(/[^0#]/g, '').length
      let text = num.toFixed(decimals)
      if (pattern.indexOf(',') !== -1) {
        const parts = text.split('.')
        parts[0] = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',')
        text = parts.join('.')
      }
      return text
    },
    /** 字典标签文本，查不到就显示原值 */
    labelOf(dictCode, value) {
      const item = dictCode ? getDictItem(dictCode, value) : null
      return item ? item.dictLabel : value
    },
    handleClick() {
      if (!this.isLink) return
      this.$emit('cell-click', this.col, this.row)
    },
    handleSwitch(on) {
      const next = on ? this.col.activeValue : this.col.inactiveValue
      this.withConfirm(this.labelOf(this.col.dictCode, next), () => this.$emit('cell-switch', this.col, this.row, next))
    },
    /** 值会变的操作先过二次确认，业务落库后 refresh 才看得到状态变化 */
    withConfirm(text, run) {
      if (!this.flagOn(this.col.changeConfirm)) {
        run()
        return
      }
      this.$confirm(`确定将「${this.col.label}」改为「${text}」吗？`, '提示', { type: 'warning' })
        .then(run)
        .catch(() => {})
    }
  }
}
</script>
