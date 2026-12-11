<template>
  <!-- 轻量图片裁剪：打开弹窗后拖动定位、滑块缩放、左右旋转/还原，确认后 canvas 导出新文件（无第三方依赖） -->
  <BaseDialog
    :visible.sync="dialogVisible"
    title="图片裁剪"
    width="700px"
    :maximizable="false"
    :minimizable="false"
    :show-confirm="!!imgUrl"
    confirm-text="确认裁剪"
    @confirm="confirm"
    @close="handleClose"
  >
    <div class="image-cropper">
      <div class="crop-main">
        <div
          class="crop-box"
          :style="{ width: `${boxWidth}px`, height: `${boxHeight}px` }"
          @mousedown="onMouseDown"
          @wheel.prevent="onWheel"
        >
          <img v-if="imgUrl" :src="imgUrl" :style="imgStyle" draggable="false" alt="裁剪预览">
          <div v-else class="crop-loading">
            <i class="el-icon-loading" />
            <span>图片加载中…</span>
          </div>
          <!-- 三分构图辅助线，便于对齐裁剪主体 -->
          <div v-if="imgUrl" class="crop-box__grid" aria-hidden="true" />
        </div>
        <div class="crop-toolbar">
          <el-tooltip content="左转 90°" placement="top" :open-delay="300">
            <button type="button" class="crop-toolbar__btn" :disabled="!imgUrl" @click="rotateImage(-90)">
              <i class="el-icon-refresh-left" />
            </button>
          </el-tooltip>
          <el-tooltip content="右转 90°" placement="top" :open-delay="300">
            <button type="button" class="crop-toolbar__btn" :disabled="!imgUrl" @click="rotateImage(90)">
              <i class="el-icon-refresh-right" />
            </button>
          </el-tooltip>
          <el-tooltip content="还原" placement="top" :open-delay="300">
            <button type="button" class="crop-toolbar__btn" :disabled="!imgUrl" @click="resetCrop">
              <i class="el-icon-refresh" />
            </button>
          </el-tooltip>
          <span class="crop-toolbar__divider" />
          <i class="crop-toolbar__icon el-icon-zoom-out" />
          <el-slider v-model="scale" :min="1" :max="3" :step="0.05" :show-tooltip="false" @input="clampOffsets" />
          <i class="crop-toolbar__icon el-icon-zoom-in" />
          <span class="crop-toolbar__value">{{ Math.round(scale * 100) }}%</span>
        </div>
        <p class="crop-tip">
          <i class="el-icon-info" />
          按住图片拖动可调整位置，滚动鼠标滚轮或拖动滑块缩放，也可左右旋转并还原。
        </p>
      </div>

      <!-- 右侧实时预览：大/小两种尺寸，头像（正方形）用圆形展示 -->
      <div class="crop-preview">
        <div class="crop-preview__title">裁剪效果</div>
        <div class="crop-preview__box crop-preview__box--large" :class="{ 'is-round': isSquare }">
          <img v-if="previewUrl" :src="previewUrl" alt="裁剪效果预览">
          <i v-else class="el-icon-picture-outline" />
        </div>
        <div class="crop-preview__box crop-preview__box--small" :class="{ 'is-round': isSquare }">
          <img v-if="previewUrl" :src="previewUrl" alt="小尺寸预览">
        </div>
        <p class="crop-preview__tip">右侧为实时裁剪效果</p>
      </div>
    </div>
  </BaseDialog>
</template>

<script>
import BaseDialog from '@/components/BaseDialog/index.vue'

export default {
  name: 'ImageCropper',
  components: { BaseDialog },
  props: {
    visible: { type: Boolean, default: false },
    /** 待裁剪的 File 对象 */
    file: { type: Object, default: null },
    /** 裁剪比例（宽/高），默认正方形 */
    aspect: { type: Number, default: 1 },
    /** 导出图片边长（像素） */
    outputSize: { type: Number, default: 600 }
  },
  data() {
    return {
      boxWidth: 360,
      imgUrl: '',
      naturalWidth: 0,
      naturalHeight: 0,
      baseScale: 1,
      scale: 1,
      /** 顺时针旋转角度：0 / 90 / 180 / 270 */
      rotation: 0,
      offsetX: 0,
      offsetY: 0,
      dragging: false,
      startX: 0,
      startY: 0,
      /** 右侧实时预览 dataURL */
      previewUrl: '',
      /** requestAnimationFrame 句柄：拖动/缩放时节流，避免高频绘制 */
      previewFrame: null,
      /** 标记确认关闭，避免关闭事件再派发一次 cancel */
      confirming: false
    }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(val) { this.$emit('update:visible', val) }
    },
    boxHeight() {
      return Math.round(this.boxWidth / (this.aspect || 1))
    },
    isSquare() {
      return Math.abs((this.aspect || 1) - 1) < 0.001
    },
    /** 旋转 90/270 后宽高互换，用于计算铺满裁剪框所需的初始缩放和拖动边界 */
    effectiveNaturalSize() {
      const swapped = this.rotation % 180 !== 0
      return swapped
        ? { width: this.naturalHeight, height: this.naturalWidth }
        : { width: this.naturalWidth, height: this.naturalHeight }
    },
    imgStyle() {
      return {
        width: `${this.naturalWidth * this.baseScale}px`,
        height: `${this.naturalHeight * this.baseScale}px`,
        transform: `translate(-50%, -50%) translate(${this.offsetX}px, ${this.offsetY}px) rotate(${this.rotation}deg) scale(${this.scale})`
      }
    }
  },
  watch: {
    visible(value) {
      if (value && this.file) {
        this.confirming = false
        this.load(this.file)
      }
    },
    // 任何裁剪参数变化都刷新右侧预览
    scale: 'updatePreview',
    offsetX: 'updatePreview',
    offsetY: 'updatePreview'
  },
  beforeDestroy() {
    this.removeDragListeners()
    if (this.previewFrame) cancelAnimationFrame(this.previewFrame)
  },
  methods: {
    /** FileReader 读成 Image，按 cover 方式计算初始缩放（保证裁剪框被铺满） */
    load(file) {
      this.imgUrl = ''
      this.previewUrl = ''
      const reader = new FileReader()
      reader.onload = event => {
        const image = new Image()
        image.onload = () => {
          this.image = image
          this.naturalWidth = image.naturalWidth
          this.naturalHeight = image.naturalHeight
          this.rotation = 0
          this.computeBaseScale()
          this.scale = 1
          this.offsetX = 0
          this.offsetY = 0
          this.imgUrl = event.target.result
          this.updatePreview()
        }
        image.src = event.target.result
      }
      reader.readAsDataURL(file)
    },
    /** 图片可移动范围：任意时刻都必须盖住裁剪框，不能露出空白 */
    maxOffset(axis) {
      const size = axis === 'x' ? this.boxWidth : this.boxHeight
      const naturalSize = this.effectiveNaturalSize
      const natural = axis === 'x' ? naturalSize.width : naturalSize.height
      return Math.max(0, (natural * this.baseScale * this.scale - size) / 2)
    },
    clampOffsets() {
      this.offsetX = Math.max(-this.maxOffset('x'), Math.min(this.maxOffset('x'), this.offsetX))
      this.offsetY = Math.max(-this.maxOffset('y'), Math.min(this.maxOffset('y'), this.offsetY))
    },
    /** 按当前旋转后的可见尺寸重算初始缩放，保证裁剪框始终被图片铺满 */
    computeBaseScale() {
      const naturalSize = this.effectiveNaturalSize
      this.baseScale = Math.max(this.boxWidth / naturalSize.width, this.boxHeight / naturalSize.height)
    },
    /** 左右旋转 90°：保留缩放比例，位置回中后按新方向重新贴边 */
    rotateImage(degrees) {
      if (!this.image) return
      this.rotation = (this.rotation + degrees + 360) % 360
      this.computeBaseScale()
      this.offsetX = 0
      this.offsetY = 0
      this.clampOffsets()
      this.updatePreview()
    },
    /** 还原：旋转、缩放、位置全部回到打开弹窗时的状态 */
    resetCrop() {
      if (!this.image) return
      this.rotation = 0
      this.scale = 1
      this.offsetX = 0
      this.offsetY = 0
      this.computeBaseScale()
      this.updatePreview()
    },
    onMouseDown(event) {
      if (!this.imgUrl) return
      this.dragging = true
      this.startX = event.clientX - this.offsetX
      this.startY = event.clientY - this.offsetY
      window.addEventListener('mousemove', this.onMouseMove)
      window.addEventListener('mouseup', this.onMouseUp)
    },
    onMouseMove(event) {
      if (!this.dragging) return
      this.offsetX = event.clientX - this.startX
      this.offsetY = event.clientY - this.startY
      this.clampOffsets()
    },
    onMouseUp() {
      this.dragging = false
      this.removeDragListeners()
    },
    removeDragListeners() {
      window.removeEventListener('mousemove', this.onMouseMove)
      window.removeEventListener('mouseup', this.onMouseUp)
    },
    onWheel(event) {
      const next = this.scale + (event.deltaY > 0 ? -0.1 : 0.1)
      this.scale = Math.max(1, Math.min(3, next))
      this.clampOffsets()
    },
    /** 按当前裁剪参数把裁剪框区域绘制到 ctx（size 为导出边长），预览与导出共用 */
    drawCrop(ctx, size) {
      const ratio = size / this.boxWidth
      const drawWidth = this.naturalWidth * this.baseScale * this.scale * ratio
      const drawHeight = this.naturalHeight * this.baseScale * this.scale * ratio
      const height = Math.round(size / (this.aspect || 1))
      ctx.save()
      ctx.translate(size / 2 + this.offsetX * ratio, height / 2 + this.offsetY * ratio)
      ctx.rotate(this.rotation * Math.PI / 180)
      ctx.drawImage(this.image, -drawWidth / 2, -drawHeight / 2, drawWidth, drawHeight)
      ctx.restore()
    },
    /** 右侧实时预览：rAF 节流，拖动/缩放过程中每帧最多绘制一次 */
    updatePreview() {
      if (!this.image || this.previewFrame) return
      this.previewFrame = requestAnimationFrame(() => {
        this.previewFrame = null
        if (!this.image) return
        const size = 160
        if (!this.previewCanvas) this.previewCanvas = document.createElement('canvas')
        const canvas = this.previewCanvas
        canvas.width = size
        canvas.height = Math.round(size / (this.aspect || 1))
        const ctx = canvas.getContext('2d')
        ctx.clearRect(0, 0, canvas.width, canvas.height)
        this.drawCrop(ctx, size)
        this.previewUrl = canvas.toDataURL('image/png')
      })
    },
    /** 按裁剪框区域绘制到 canvas，导出 File 交回上传流程 */
    confirm() {
      if (!this.image) return
      const canvas = document.createElement('canvas')
      canvas.width = this.outputSize
      canvas.height = Math.round(this.outputSize / (this.aspect || 1))
      this.drawCrop(canvas.getContext('2d'), this.outputSize)
      const mime = this.file && this.file.type ? this.file.type : 'image/png'
      canvas.toBlob(blob => {
        const name = (this.file && this.file.name) || 'cropped.png'
        this.confirming = true
        this.$emit('confirm', new File([blob], name, { type: mime }))
        this.dialogVisible = false
      }, mime)
    },
    /** 弹窗关闭（X / 取消 / Esc）：确认 crop 流程中不重复派发 cancel */
    handleClose() {
      if (this.confirming) {
        this.confirming = false
        return
      }
      this.$emit('cancel')
    }
  }
}
</script>

<style lang="scss" scoped>
.image-cropper {
  display: flex;
  align-items: flex-start;
  gap: 24px;
}

.crop-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
}

/* 右侧实时预览 */
.crop-preview {
  flex: none;
  width: 152px;
  padding-left: 24px;
  border-left: 1px solid var(--color-border-light, #ebeef5);
  text-align: center;

  &__title {
    margin-bottom: 14px;
    font-size: 13px;
    font-weight: 500;
    color: var(--color-text, #303133);
  }

  &__box {
    margin: 0 auto;
    overflow: hidden;
    border: 1px solid var(--color-border-light, #ebeef5);
    background: var(--color-fill-light, #f5f7fa);
    display: flex;
    align-items: center;
    justify-content: center;
    color: var(--color-text-placeholder, #c0c4cc);

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }

    &--large {
      width: 120px;
      height: 120px;
      border-radius: 8px;

      &.is-round { border-radius: 50%; }
    }

    &--small {
      width: 44px;
      height: 44px;
      margin-top: 16px;
      border-radius: 6px;

      &.is-round { border-radius: 50%; }
    }
  }

  &__tip {
    margin: 14px 0 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-text-secondary, #909399);
  }
}

.crop-box {
  position: relative;
  max-width: 100%;
  overflow: hidden;
  border: 1px solid var(--color-border-light, #ebeef5);
  border-radius: 8px;
  background: var(--color-fill-light, #f5f7fa);
  box-shadow: inset 0 0 0 1px rgba(0, 0, 0, 0.02);
  cursor: move;
  user-select: none;

  img {
    position: absolute;
    left: 50%;
    top: 50%;
    transform-origin: center center;
    pointer-events: none;
  }
}

/* 三分构图辅助线 */
.crop-box__grid {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(to right, rgba(255, 255, 255, 0.45) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(255, 255, 255, 0.45) 1px, transparent 1px);
  background-size: 33.333% 33.333%;
}

.crop-loading {
  position: absolute;
  left: 0;
  right: 0;
  top: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--color-text-secondary, #909399);
  font-size: 13px;
  transform: translateY(-50%);
}

.crop-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  max-width: 360px;
  margin-top: 16px;

  &__icon {
    flex: none;
    color: var(--color-text-placeholder, #c0c4cc);
    font-size: 16px;
  }
  &__btn {
    flex: none;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 26px;
    height: 26px;
    padding: 0;
    border: none;
    border-radius: 50%;
    background: transparent;
    color: var(--color-text-regular, #606266);
    font-size: 15px;
    cursor: pointer;
    transition: color 0.2s, background 0.2s;

    &:hover:not(:disabled) {
      color: var(--el-color-primary, #409eff);
      background: var(--color-fill-light, #f5f7fa);
    }
    &:disabled {
      color: var(--color-text-placeholder, #c0c4cc);
      cursor: not-allowed;
    }
  }
  &__divider {
    flex: none;
    width: 1px;
    height: 16px;
    margin: 0 2px;
    background: var(--color-border-light, #ebeef5);
  }
  &__value {
    flex: none;
    min-width: 44px;
    color: var(--color-text-secondary, #909399);
    font-size: 12px;
    text-align: right;
  }
  .el-slider { flex: 1; }
}

.crop-tip {
  margin: 10px 0 0;
  color: var(--color-text-secondary, #909399);
  font-size: 12px;
  text-align: center;
  line-height: 1.6;

  i { margin-right: 4px; }
}
</style>
