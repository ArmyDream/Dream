/**
 * SVG 图标自动注册：把 src/icons/svg 下所有 .svg 加载进 svg-sprite-loader
 * 新增图标只需把 svg 文件丢进该目录即可，组件用 <svg-icon icon-class="文件名" />
 */
const req = require.context('./svg', false, /\.svg$/)
const requireAll = requireContext => requireContext.keys().map(requireContext)
requireAll(req)
