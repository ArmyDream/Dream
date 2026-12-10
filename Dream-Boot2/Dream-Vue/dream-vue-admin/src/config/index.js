/**
 * 全局配置常量统一出口：与 @/components/index.js 同一模式，
 * 业务页面/全局混入统一从 '@/config' 引入，避免散落多处子文件 import。
 * 后续新增配置常量（如按钮位置枚举）在此登记导出即可。
 */
import Vue from 'vue'
import { PAGE_KEYS, PAGE_KEY_VALUES, isPageKey } from './pageKeys'
import { PERMS, PERMISSION_VALUES, isKnownPermission } from './permissions'
import {
  DICT_KEYS,
  MENU_TYPES,
  CRUD_MODES,
  DIALOG_MODES,
  ROLE_CODES,
  ACTION_CLICKS,
  ACTION_CLICK_ALIASES,
  BUTTON_TYPES,
  BUTTON_TEXTS,
  BUTTON_POSITIONS,
  ENABLE_STATUS,
  NOTICE_TYPES,
  NOTICE_TYPE_LABELS,
  NOTICE_TYPE_TAG_TYPES,
  TENANT_TYPES,
  AREA_LEVELS,
  USER_GENDER,
  YES_NO,
  VISIBLE_STATUS,
  MUST_SHOW,
  COLUMN_SORTABLE,
  COLUMN_FLAGS,
  COLUMN_SHOW_TYPES,
  COLUMN_ALIGNS,
  COLUMN_FIXED,
  COLUMN_MAX_WIDTH,
  DEFAULT_SORT_NO
} from './constants'

export {
  PAGE_KEYS,
  PAGE_KEY_VALUES,
  isPageKey,
  PERMS,
  PERMISSION_VALUES,
  isKnownPermission,
  DICT_KEYS,
  MENU_TYPES,
  CRUD_MODES,
  DIALOG_MODES,
  ROLE_CODES,
  ACTION_CLICKS,
  ACTION_CLICK_ALIASES,
  BUTTON_TYPES,
  BUTTON_TEXTS,
  BUTTON_POSITIONS,
  ENABLE_STATUS,
  NOTICE_TYPES,
  NOTICE_TYPE_LABELS,
  NOTICE_TYPE_TAG_TYPES,
  TENANT_TYPES,
  AREA_LEVELS,
  USER_GENDER,
  YES_NO,
  VISIBLE_STATUS,
  MUST_SHOW,
  COLUMN_SORTABLE,
  COLUMN_FLAGS,
  COLUMN_SHOW_TYPES,
  COLUMN_ALIGNS,
  COLUMN_FIXED,
  COLUMN_MAX_WIDTH,
  DEFAULT_SORT_NO
}

/**
 * 全局常量混入：模板直接使用 PAGE_KEYS.SYS.XXX / PERMS.SYS.XXX，每页无需重复 import。
 * 用 computed 混入而非挂原型：不污染 Vue 实例原型链；
 * 组件 data/computed 中勿再声明同名属性（否则遮蔽混入并触发 Vue 警告）。
 * 与 @/components 的 registerComponents() 一样在 main.js 启动时调用一次。
 */
export function registerConfigMixins() {
  Vue.mixin({
    computed: {
      PAGE_KEYS: () => PAGE_KEYS,
      PERMS: () => PERMS,
      DICT_KEYS: () => DICT_KEYS,
      MENU_TYPES: () => MENU_TYPES,
      CRUD_MODES: () => CRUD_MODES,
      DIALOG_MODES: () => DIALOG_MODES,
      ROLE_CODES: () => ROLE_CODES,
      ACTION_CLICKS: () => ACTION_CLICKS,
      ACTION_CLICK_ALIASES: () => ACTION_CLICK_ALIASES,
      BUTTON_TYPES: () => BUTTON_TYPES,
      BUTTON_TEXTS: () => BUTTON_TEXTS,
      BUTTON_POSITIONS: () => BUTTON_POSITIONS,
      ENABLE_STATUS: () => ENABLE_STATUS,
      NOTICE_TYPES: () => NOTICE_TYPES,
      NOTICE_TYPE_LABELS: () => NOTICE_TYPE_LABELS,
      NOTICE_TYPE_TAG_TYPES: () => NOTICE_TYPE_TAG_TYPES,
      TENANT_TYPES: () => TENANT_TYPES,
      AREA_LEVELS: () => AREA_LEVELS,
      USER_GENDER: () => USER_GENDER,
      YES_NO: () => YES_NO,
      VISIBLE_STATUS: () => VISIBLE_STATUS,
      MUST_SHOW: () => MUST_SHOW,
      COLUMN_SORTABLE: () => COLUMN_SORTABLE,
      COLUMN_FLAGS: () => COLUMN_FLAGS,
      COLUMN_SHOW_TYPES: () => COLUMN_SHOW_TYPES,
      COLUMN_ALIGNS: () => COLUMN_ALIGNS,
      COLUMN_FIXED: () => COLUMN_FIXED,
      COLUMN_MAX_WIDTH: () => COLUMN_MAX_WIDTH,
      DEFAULT_SORT_NO: () => DEFAULT_SORT_NO
    }
  })
}
