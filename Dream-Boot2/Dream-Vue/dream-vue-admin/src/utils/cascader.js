/**
 * 级联工具：把「按父值查子级」的接口适配成 el-cascader 的懒加载。
 * 与控件解耦，页面可直接 import 复用，也便于离线断言。
 */

/**
 * 把「按父值查子级」的简单接口适配成 el-cascader 的 lazyLoad(node, resolve)。
 * 用法：lazyLoad: cascaderLazyLoad(parentCode => areaApi.list({ parentCode }), { leafLevel: 3 })
 * @param {Function} fetchChildren (parentValue, node) => Promise<数组 | { data: 数组 }>，根级 parentValue 为空
 * @param {Object} [options]
 * @param {number} [options.leafLevel] 叶子层级（省市区=3）：到达该层的节点标记 leaf，停止展开
 * @param {string} [options.valueKey='value'] 接口返回里作为 value 的字段
 * @param {string} [options.labelKey='label'] 接口返回里作为 label 的字段
 * @returns {Function} el-cascader props.lazyLoad
 */
export function cascaderLazyLoad(fetchChildren, options = {}) {
  const { leafLevel, valueKey = 'value', labelKey = 'label' } = options
  return (node, resolve) => {
    const { level, value } = node
    Promise.resolve()
      .then(() => fetchChildren(value, node))
      .then(result => {
        const list = Array.isArray(result) ? result : ((result && Array.isArray(result.data)) ? result.data : [])
        resolve(list.map(it => ({
          ...it,
          value: it[valueKey],
          label: it[labelKey],
          leaf: typeof it.leaf === 'boolean' ? it.leaf : (leafLevel ? level + 1 >= leafLevel : false)
        })))
      })
      .catch(() => resolve([]))
  }
}