/**
 * 弹窗注册表 mixin：只负责弹窗的打开 / 关闭状态，不处理表单校验与接口提交。
 *
 * 使用方式：
 *   import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
 *   data() { return { dialogs: { form: createDialogState() } } }
 *   mixins: [dialogRegistryMixin]
 *   this.openDialog('form', { mode: DIALOG_MODES.EDIT, record: row })
 *   <UserFormDialog :visible.sync="dialogs.form.visible" :mode="dialogs.form.mode"
 *                   :title="dialogs.form.title" ... />
 *
 * 语义约定（避免一个参数两种含义）：
 * - record：编辑 / 查看的当前行
 * - parent：新增时的父节点（树形业务用）
 * - title：自定义弹窗标题，留空由弹窗按模式生成
 */
import { DIALOG_MODES } from '@/config'

/**
 * 创建单个弹窗的初始状态，供页面在 data.dialogs 中按 key 注册。
 *
 * @returns {Object} { visible, mode, record, parent, title }
 */
export function createDialogState() {
  return { visible: false, mode: DIALOG_MODES.ADD, record: null, parent: null, title: '' }
}

export default {
  methods: {
    /**
     * 打开指定弹窗：整体替换该 key 的状态，保证 mode/record/parent 不残留上一次的值。
     * key 不存在时用 $set 新增，确保响应式；当前业务统一使用 'form'。
     *
     * @param {String} key            弹窗标识（对应 data.dialogs 的 key）
     * @param {Object} [options]
     * @param {String} [options.mode]   add / edit / view
     * @param {Object} [options.record] 编辑 / 查看的当前行
     * @param {Object} [options.parent] 新增时的父节点
     * @param {String} [options.title]  自定义标题，留空由弹窗按模式生成
     */
    openDialog(key, { mode = DIALOG_MODES.ADD, record = null, parent = null, title = '' } = {}) {
      if (!this.dialogs[key]) this.$set(this.dialogs, key, {})
      this.dialogs[key] = { visible: true, mode, record, parent, title }
    },

    /**
     * 关闭指定弹窗：只置 visible=false，保留 mode/record/parent 便于下次打开前读取。
     * 弹窗内部 :visible.sync 也会直接改这个值。
     *
     * @param {String} key 弹窗标识
     */
    closeDialog(key) {
      const dialog = this.dialogs[key]
      if (dialog) dialog.visible = false
    }
  }
}
