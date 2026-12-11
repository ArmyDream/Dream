<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="760px"
    @confirm="dialogValidate"
  >
    <el-form
      ref="form"
      :model="dialogForm"
      :rules="dialogRules"
      label-width="90px"
      :class="{ 'form-view': dialogMode === DIALOG_MODES.VIEW }"
    >
      <el-row :gutter="16">
        <el-col v-for="field in dialogVisibleFields" :key="field.prop" :span="field.span || 12">
          <el-form-item :label="field.label" :prop="field.prop">
            <!-- 部门使用树形级联：只提交部门 ID，不提交整条路径 -->
            <template v-if="field.prop === 'deptId'">
              <el-cascader
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.deptId"
                :options="deptTree"
                :props="deptTreeProps"
                :placeholder="field.placeholder || '请选择所属部门'"
                clearable
                filterable
                style="width: 100%"
              />
              <span v-else class="form-readonly">{{ deptDisplay }}</span>
            </template>

            <!-- 角色/岗位多选；授权追加由批量授权弹窗处理 -->
            <template v-else-if="field.prop === 'roleIds'">
              <el-select
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.roleIds"
                multiple
                placeholder="请选择角色"
                style="width: 100%"
              >
                <el-option
                  v-for="item in roleSelectOptions"
                  :key="item.id"
                  :label="item.roleName"
                  :value="item.id"
                />
              </el-select>
              <span v-else class="form-readonly">{{ roleDisplay }}</span>
            </template>

            <template v-else-if="field.prop === 'postIds'">
              <el-select
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.postIds"
                multiple
                placeholder="请选择岗位"
                style="width: 100%"
              >
                <el-option
                  v-for="item in postOptions"
                  :key="item.id"
                  :label="item.postName"
                  :value="item.id"
                />
              </el-select>
              <span v-else class="form-readonly">{{ postDisplay }}</span>
            </template>

            <FormField
              v-else
              v-model="dialogForm[field.prop]"
              :field="field"
              :editable="dialogEditable(field.prop)"
              @change="value => handleFieldChange(field, value)"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
  </BaseDialog>
</template>

<script>
import { postApi, userApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import { DICT_KEYS, DIALOG_MODES, ENABLE_STATUS, USER_GENDER } from '@/config'
import { filterAssignableRoles } from '@/utils/role'

export default {
  name: 'UserFormDialog',
  props: {
    /** 组织树（页面统一加载，避免弹窗重复请求） */
    deptTree: { type: Array, default: () => [] },
    /** 本租户角色/岗位候选 */
    roleOptions: { type: Array, default: () => [] },
    postOptions: { type: Array, default: () => [] }
  },
  dialogConfig: {
    entityName: '用户',
    api: {
      add: userApi.add,
      update: userApi.update,
      detail: userApi.get
    },
    fields: [
      {
        prop: 'account', label: '登录账号', span: 12, required: true,
        editable: mode => mode === DIALOG_MODES.ADD
      },
      {
        prop: 'password', label: '密码', span: 12, control: 'password', required: true,
        visible: mode => mode === DIALOG_MODES.ADD
      },
      { prop: 'userName', label: '显示名称', span: 12, required: true },
      { prop: 'realName', label: '真实姓名', span: 12 },
      { prop: 'deptId', label: '所属部门', span: 12, required: true },
      { prop: 'roleIds', label: '角色', span: 24 },
      { prop: 'postIds', label: '岗位', span: 24 },
      { prop: 'email', label: '邮箱', span: 12 },
      { prop: 'phone', label: '手机号', span: 12 },
      {
        prop: 'gender', label: '性别', span: 12, control: 'select',
        dictCode: DICT_KEYS.USER_GENDER
      },
      {
        prop: 'status', label: '状态', span: 12, control: 'radio',
        dictCode: DICT_KEYS.ENABLE_STATUS
      }
    ]
  },
  mixins: [formDialogMixin],
  data() {
    return {
      /** 级联只取叶子值本身，checkStrictly 允许选任意部门/机构 */
      deptTreeProps: {
        value: 'id',
        label: 'deptName',
        children: 'children',
        checkStrictly: true,
        emitPath: false
      }
    }
  },
  computed: {
    roleSelectOptions() {
      return filterAssignableRoles(this.roleOptions, this.$store.getters.superAdmin)
    },
    deptDisplay() {
      const node = this.findDept(this.deptTree, this.dialogForm.deptId)
      return node ? node.deptName : '-'
    },
    roleDisplay() {
      return this.displayNames(this.dialogForm.roleIds, this.roleOptions, 'roleName')
    },
    postDisplay() {
      return this.displayNames(this.dialogForm.postIds, this.postOptions, 'postName')
    }
  },
  methods: {
    /** 新增用户时继承左侧选中的部门 */
    dialogDefaultForm({ parent }) {
      return {
        deptId: parent ? parent.id : '',
        roleIds: [],
        postIds: [],
        gender: USER_GENDER.SECRET,
        status: ENABLE_STATUS.ENABLE
      }
    },
    /** 编辑/查看时补加载已有角色和岗位 */
    dialogAfterOpen(form, mode, { record }) {
      if (mode === DIALOG_MODES.ADD) return
      const userId = (record && record.id) || form.id
      if (!userId) return
      Promise.all([
        userApi.listRoleIds(userId).then(res => res.data || []).catch(() => null),
        postApi.listPostIdsByUser(userId).then(res => res.data || []).catch(() => null)
      ]).then(([roleIds, postIds]) => {
        // 加载失败时保持未提供，提交时后端跳过关联更新，避免误清空已有角色/岗位
        if (Array.isArray(roleIds)) this.$set(this.dialogForm, 'roleIds', roleIds)
        if (Array.isArray(postIds)) this.$set(this.dialogForm, 'postIds', postIds)
      })
    },
    /** 编辑时不提交密码；新增时确保关联字段为数组，编辑加载失败则省略 */
    dialogBuildPayload(mode, formData) {
      if (mode !== DIALOG_MODES.ADD) delete formData.password
      if (mode === DIALOG_MODES.ADD) {
        if (!Array.isArray(formData.roleIds)) formData.roleIds = []
        if (!Array.isArray(formData.postIds)) formData.postIds = []
      }
      return formData
    },
    findDept(nodes, id) {
      if (!id) return null
      for (const node of nodes || []) {
        if (node.id === id) return node
        const found = this.findDept(node.children, id)
        if (found) return found
      }
      return null
    },
    displayNames(ids, options, labelKey) {
      if (!Array.isArray(ids) || !ids.length) return '-'
      const names = ids.map(id => {
        const hit = (options || []).find(item => item.id === id)
        return hit ? hit[labelKey] : id
      })
      return names.join('、')
    }
  }
}
</script>

<style lang="scss" scoped>
.form-readonly {
  display: block;
  width: 100%;
  box-sizing: border-box;
  min-height: 32px;
  padding: 0 10px;
  border: 1px solid transparent;
  border-radius: 4px;
  background: var(--color-fill-light, #f5f7fa);
  color: var(--color-text, #303133);
  line-height: 30px;
  word-break: break-all;
}
</style>
