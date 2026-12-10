import store from '@/store'
import { tenantApi } from '@/api/system'
import { ENABLE_STATUS } from '@/config'

/** 超管专用租户查询条件：普通管理员不渲染，也不发租户候选请求 */
export const TENANT_SEARCH_ITEM = Object.freeze({
  prop: 'tenantId',
  label: '租户',
  type: 'select',
  hidden: () => !store.getters.superAdmin,
  options: () => {
    if (!store.getters.superAdmin) return Promise.resolve([])
    return tenantApi.list({ status: ENABLE_STATUS.ENABLE }).then(res => {
      return (res.data || []).map(item => ({
        value: item.id,
        label: item.tenantCode
          ? `${item.tenantName}（${item.tenantCode}）`
          : item.tenantName
      }))
    })
  }
})
