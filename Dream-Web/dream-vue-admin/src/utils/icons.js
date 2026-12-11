/**
 * Element UI 图标清单：
 * 构建期由 vue.config.js 从 element-ui/lib/theme-chalk/icon.css 提取全部 .el-icon-* 类名，
 * 经 DefinePlugin 注入 __ELEMENT_ICONS__，项目启动即可用，不依赖运行期扫描；
 * 常量缺失时（如单测环境）退回扫描已加载的样式表。
 */
/* global __ELEMENT_ICONS__ */

let cache = null

/** 匹配样式选择器里的图标类名（含前导点） */
const ICON_CLASS_RE = /\.el-icon-[a-zA-Z0-9-]+/g

/** 递归收集规则中的图标类名：媒体查询等分组规则需要向下展开 */
function collectIcons(rules, names) {
  for (const rule of rules) {
    try {
      if (rule.cssRules && rule.cssRules.length) {
        collectIcons(rule.cssRules, names)
        continue
      }
      const selector = rule.selectorText
      if (!selector || selector.indexOf('.el-icon-') === -1) continue
      const matched = selector.match(ICON_CLASS_RE) || []
      matched.forEach(cls => {
        const name = cls.slice(1)
        // 过滤 .el-icon--left / .el-icon--right 这类方向修饰类，它们不是图标
        if (name.indexOf('--') > -1) return
        names.add(name)
      })
    } catch (e) {
      // 跨域样式表或不可读规则：跳过
    }
  }
}

/** 运行期兜底：扫描 style 标签与可读样式表 */
function scanIcons() {
  const names = new Set()
  if (typeof document === 'undefined') return []
  Array.from(document.styleSheets || []).forEach(sheet => {
    try {
      if (sheet.cssRules) collectIcons(sheet.cssRules, names)
    } catch (e) {
      // 跨域样式表无法读取，跳过
    }
  })
  if (!names.size) {
    Array.from(document.querySelectorAll('style')).forEach(el => {
      const matched = (el.textContent || '').match(ICON_CLASS_RE) || []
      matched.forEach(cls => {
        const name = cls.slice(1)
        if (name.indexOf('--') === -1) names.add(name)
      })
    })
  }
  return Array.from(names).sort()
}

/**
 * 获取全部图标 class（如 el-icon-user），结果按字母排序并缓存。
 */
export function getElementIcons() {
  if (cache && cache.length) return cache
  if (typeof __ELEMENT_ICONS__ !== 'undefined' && __ELEMENT_ICONS__.length) {
    cache = __ELEMENT_ICONS__
    return cache
  }
  cache = scanIcons()
  return cache
}
