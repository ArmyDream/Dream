/**
 * 主题工具：明暗模式切换 + Element UI 主色运行时覆盖
 * 主色相关组件通过注入 <style id="el-theme"> 覆盖 Element UI 默认色值
 */
import { hexToRgb, mix } from './color'

const STORAGE_KEY = 'dream-theme'
const PRIMARY_VAR = '--el-color-primary'
export const DEFAULT_PRIMARY = '#409EFF'
/** 合法主题模式：light 浅色 / dark 深色 / eye 护眼 / auto 跟随系统 */
const MODES = ['light', 'dark', 'eye', 'auto']
/** 主色只接受 #rgb / #rrggbb：非法值会被原样插进注入的覆盖样式表，让整段规则失效 */
const PRIMARY_PATTERN = /^#(?:[0-9a-f]{3}|[0-9a-f]{6})$/i

/**
 * 规范化主色：去空格 + 统一大写（预设色卡是大写、取色器返回小写，不统一则选中态匹配不上），
 * 非法值回落默认主色
 */
export function normalizePrimary(primary) {
  const text = typeof primary === 'string' ? primary.trim() : ''
  return PRIMARY_PATTERN.test(text) ? text.toUpperCase() : DEFAULT_PRIMARY
}

/** 系统明暗偏好媒体查询 */
const darkMedia = window.matchMedia('(prefers-color-scheme: dark)')
let autoListenerBound = false

/** 解析实际生效模式：auto 依系统明暗偏好解析为 light/dark */
export function resolveMode(mode) {
  return mode === 'auto' ? (darkMedia.matches ? 'dark' : 'light') : mode
}

/** 读取持久化主题，返回 { mode: 'light'|'dark'|'eye'|'auto', primary: '#xxxxxx' } */
export function getStoredTheme() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const theme = JSON.parse(raw)
      return {
        mode: MODES.includes(theme.mode) ? theme.mode : 'light',
        primary: normalizePrimary(theme.primary)
      }
    }
  } catch (e) {
    // ignore
  }
  return { mode: 'light', primary: DEFAULT_PRIMARY }
}

/** 持久化主题 */
export function storeTheme(theme) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(theme))
}

/** 应用主题到 DOM */
export function applyTheme({ mode, primary }) {
  // 注入样式表是字符串拼接，主色必须在这里收口成合法 hex，不能只依赖调用方
  const color = normalizePrimary(primary)
  const html = document.documentElement
  html.setAttribute('theme', resolveMode(mode))
  html.style.setProperty(PRIMARY_VAR, color)
  // 额外暴露 rgb 形式，方便 rgba(var(--el-color-primary-rgb), 0.x) 写法
  html.style.setProperty('--el-color-primary-rgb', hexToRgb(color))
  injectElementPrimaryStyle(color)
  // auto 模式：绑定一次系统明暗变化监听，持久化为 auto 时跟随切换
  if (!autoListenerBound) {
    autoListenerBound = true
    const onSystemChange = () => {
      const theme = getStoredTheme()
      if (theme.mode === 'auto') {
        document.documentElement.setAttribute('theme', resolveMode('auto'))
      }
    }
    if (darkMedia.addEventListener) {
      darkMedia.addEventListener('change', onSystemChange)
    } else if (darkMedia.addListener) {
      darkMedia.addListener(onSystemChange)
    }
  }
}

/** 主色相关选择器：Element UI 2.x 不使用 CSS 变量，故注入覆盖样式 */
function injectElementPrimaryStyle(primary) {
  const id = 'el-theme'
  let style = document.getElementById(id)
  if (!style) {
    style = document.createElement('style')
    style.id = id
    document.head.appendChild(style)
  }
  const hover = mix(primary, '#ffffff', 0.2)
  const active = mix(primary, '#000000', 0.1)
  const light = mix(primary, '#ffffff', 0.9)
  const rgb = hexToRgb(primary)
  style.textContent = `
.el-button--primary,
.el-checkbox__input.is-checked .el-checkbox__inner,
.el-radio__input.is-checked .el-radio__inner,
.el-switch.is-checked .el-switch__core,
.el-message-box__btns .el-button--primary {
  background-color: ${primary}; border-color: ${primary};
}
.el-button--primary:hover { background-color: ${hover}; border-color: ${hover}; }
.el-button--primary:active { background-color: ${active}; border-color: ${active}; }
.el-button.is-plain.el-button--primary { color: ${primary}; background: ${light}; border-color: ${rgb ? `rgba(${rgb},0.5)` : primary}; }
.el-button.is-plain.el-button--primary:hover { color:#fff; background:${primary}; border-color:${primary}; }
.el-checkbox__input.is-checked .el-checkbox__inner,
.el-checkbox__input.is-indeterminate .el-checkbox__inner,
.el-radio__input.is-checked .el-radio__inner { border-color: ${primary}; }
.el-checkbox__input.is-checked+.el-checkbox__label,
.el-radio__input.is-checked+.el-radio__label { color: ${primary}; }
.el-input__inner:focus, .el-textarea__inner:focus { border-color: ${primary}; }
.el-tag--primary { background-color: ${light}; border-color: ${rgb ? `rgba(${rgb},0.3)` : primary}; color: ${primary}; }
.el-link.el-link--primary { color: ${primary}; }
.el-tabs__active-bar { background-color: ${primary}; }
.el-tabs__item.is-active { color: ${primary}; }
.el-tabs__item:hover { color: ${primary}; }
.el-pagination.is-background .el-pager li:not(.disabled).active { background-color: ${primary}; }
.el-pager li.active, .el-pager li.active:hover { color: ${primary}; }
.el-dropdown-menu__item:hover { background-color: ${light}; color: ${primary}; }
.el-date-table td.current:not(.disabled) span { background-color: ${primary}; }
.el-select-dropdown__item.selected { color: ${primary}; }
.el-progress-bar__inner { background-color: ${primary}; }
.el-loading-spinner .el-loading-text { color: ${primary}; }
.el-loading-spinner .circular { color: ${primary}; }
.el-slider__runway { background-color: ${rgb ? `rgba(${rgb},0.3)` : primary}; }
.el-slider__bar { background-color: ${primary}; }
.el-slider__button { border-color: ${primary}; }
`
}
