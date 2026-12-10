/**
 * 通用 CRUD api 工厂：生成标准 page/list/get/add/update/delete 请求方法
 * 后端所有业务模块 Controller 均继承 CommonController，接口路径一致
 */
import request from '@/utils/request'

export function createCrudApi(base) {
  return {
    /** 分页查询：body { pageNum, pageSize, params } */
    page(params) {
      return request({ url: `${base}/page`, method: 'post', data: params })
    },
    /**
     * 列表查询：body 查询实体，pageKey 直接合入 body（后端从实体取，不再走 query 参数）
     *
     * @param {Object} data    查询条件
     * @param {String} [pageKey] 页面标识（可选，用于下发页面按钮）
     */
    list(data, pageKey) {
      const body = { ...(data || {}) }
      if (pageKey) body.pageKey = pageKey
      return request({ url: `${base}/list`, method: 'post', data: body })
    },
    /** 按 id 查询（body: { id }） */
    get(id) {
      return request({ url: `${base}/get`, method: 'post', data: { id } })
    },
    /** 新增 */
    add(data) {
      return request({ url: `${base}/add`, method: 'post', data })
    },
    /** 修改 */
    update(data) {
      return request({ url: `${base}/update`, method: 'post', data })
    },
    /** 按 id 删除（body: { id }） */
    delete(id) {
      return request({ url: `${base}/delete`, method: 'post', data: { id } })
    },
    /** 批量删除：body ["id1","id2"] */
    deleteBatch(ids) {
      return request({ url: `${base}/delete/batch`, method: 'post', data: ids })
    }
  }
}
