<template>
  <PageContainer class="profile-page">
    <el-row :gutter="16">
      <!-- 左侧：个人信息卡片 -->
      <el-col :xs="24" :sm="8" :md="7" :lg="6">
        <el-card shadow="never" class="profile-card">
          <div slot="header" class="profile-card__title">个人信息</div>
          <div class="profile-card__header">
            <!-- 头像：点击触发选择 -> 裁剪 -> 上传 -> 保存 -->
            <div v-loading="avatarSaving" class="profile-avatar" title="点击更换头像" @click="openAvatarPicker">
              <FileAvatar :value="profile.avatar" :size="88" class="profile-avatar__img" />
              <div class="profile-avatar__mask">
                <i class="el-icon-camera" />
                <span>更换头像</span>
              </div>
            </div>
            <!-- 纯上传入口：不显示工具栏与文件列表，裁剪后自动上传 -->
            <FileUploader
              ref="avatarUploader"
              v-model="avatarFiles"
              value-format="objects"
              accept="image/*"
              croppable
              :crop-aspect="1"
              :crop-output-size="400"
              :limit="1"
              :max-size="5"
              :show-file-list="false"
              :show-limit-tip="false"
              :buttons="[]"
              business-type="avatar"
              @upload-success="handleAvatarUploaded"
            />
            <div class="profile-card__name">{{ displayName }}</div>
            <div class="profile-card__tags">
              <el-tag v-if="superAdmin" type="danger" size="mini">超级管理员</el-tag>
              <el-tag
                v-for="role in roleList"
                v-else
                :key="role.id || role"
                size="mini"
                type="info"
                class="profile-card__tag"
              >{{ role.roleName || role.name || role }}</el-tag>
            </div>
          </div>

          <el-divider />

          <ul class="profile-info">
            <li class="profile-info__item">
              <i class="el-icon-user" /><span class="profile-info__label">登录账号</span>
              <span class="profile-info__value">{{ profile.account || '-' }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-mobile-phone" /><span class="profile-info__label">手机号码</span>
              <span class="profile-info__value">{{ profile.mobile || '-' }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-message" /><span class="profile-info__label">用户邮箱</span>
              <span class="profile-info__value" :title="profile.email">{{ profile.email || '-' }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-office-building" /><span class="profile-info__label">所属部门</span>
              <span class="profile-info__value">{{ deptName }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-s-check" /><span class="profile-info__label">所属角色</span>
              <span class="profile-info__value" :title="roleText">{{ roleText }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-collection-tag" /><span class="profile-info__label">所属租户</span>
              <span class="profile-info__value">{{ profile.tenantName || '-' }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-time" /><span class="profile-info__label">登录时间</span>
              <span class="profile-info__value">{{ lastLoginText }}</span>
            </li>
            <li class="profile-info__item">
              <i class="el-icon-location-outline" /><span class="profile-info__label">登录 IP</span>
              <span class="profile-info__value">{{ profile.lastLoginIp || '-' }}</span>
            </li>
          </ul>
        </el-card>
      </el-col>

      <!-- 右侧：基本资料 / 修改密码 -->
      <el-col :xs="24" :sm="16" :md="17" :lg="18">
        <el-card shadow="never" class="profile-main">
          <el-tabs v-model="activeTab">
            <el-tab-pane label="基本资料" name="profile">
              <el-form
                ref="profileForm"
                :model="profileForm"
                :rules="profileRules"
                label-width="90px"
                class="profile-form"
              >
                <el-form-item label="用户昵称" prop="userName">
                  <el-input v-model="profileForm.userName" maxlength="30" show-word-limit placeholder="请输入用户昵称" />
                </el-form-item>
                <el-form-item label="手机号码" prop="mobile">
                  <el-input v-model="profileForm.mobile" maxlength="11" placeholder="请输入手机号码" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="profileForm.email" maxlength="50" placeholder="请输入邮箱" />
                </el-form-item>
                <el-form-item label="性别" prop="gender">
                  <DictSelect v-model="profileForm.gender" :dict-code="DICT_KEYS.USER_GENDER" class="profile-form__gender" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" icon="el-icon-check" :loading="profileSaving" @click="submitProfile">保存修改</el-button>
                  <el-button icon="el-icon-refresh-left" @click="resetProfileForm">重置</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>

            <el-tab-pane label="修改密码" name="password">
              <el-form
                ref="pwdForm"
                :model="pwdForm"
                :rules="pwdRules"
                label-width="90px"
                class="profile-form"
              >
                <el-form-item label="当前密码" prop="oldPassword">
                  <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="off" placeholder="请输入当前密码" />
                </el-form-item>
                <el-form-item label="新密码" prop="newPassword">
                  <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="off" placeholder="请输入新密码（6-32 位）" />
                </el-form-item>
                <el-form-item label="确认密码" prop="confirmPassword">
                  <el-input v-model="pwdForm.confirmPassword" type="password" show-password autocomplete="off" placeholder="请再次输入新密码" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" icon="el-icon-lock" :loading="pwdSaving" @click="submitPassword">确认修改</el-button>
                  <span class="profile-form__tip">修改成功后需要重新登录</span>
                </el-form-item>
              </el-form>
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </el-col>
    </el-row>
  </PageContainer>
</template>

<script>
import { mapGetters } from 'vuex'
import { updateProfile, updatePassword } from '@/api/auth'
import { formatTime } from '@/utils'
import { displayNameOf } from '@/utils/role'
import { DICT_KEYS } from '@/config'

export default {
  name: 'UserProfile',
  data() {
    const validateConfirm = (rule, value, callback) => {
      if (value !== this.pwdForm.newPassword) {
        callback(new Error('两次输入的密码不一致'))
      } else {
        callback()
      }
    }
    return {
      DICT_KEYS,
      activeTab: 'profile',
      avatarFiles: [],
      avatarSaving: false,
      profileSaving: false,
      pwdSaving: false,
      profileForm: {
        userName: '',
        mobile: '',
        email: '',
        gender: ''
      },
      profileRules: {
        userName: [
          { required: true, message: '请输入用户昵称', trigger: 'blur' },
          { min: 2, max: 30, message: '长度在 2 到 30 个字符', trigger: 'blur' }
        ],
        mobile: [
          { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号码', trigger: 'blur' }
        ],
        email: [
          { type: 'email', message: '请输入正确的邮箱地址', trigger: ['blur', 'change'] }
        ]
      },
      pwdForm: {
        oldPassword: '',
        newPassword: '',
        confirmPassword: ''
      },
      pwdRules: {
        oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
        newPassword: [
          { required: true, message: '请输入新密码', trigger: 'blur' },
          { min: 6, max: 32, message: '长度在 6 到 32 个字符', trigger: 'blur' }
        ],
        confirmPassword: [
          { required: true, message: '请再次输入新密码', trigger: 'blur' },
          { validator: validateConfirm, trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    ...mapGetters(['profile', 'superAdmin']),
    displayName() {
      return displayNameOf(this.profile)
    },
    roleList() {
      return (this.profile && this.profile.roles) || []
    },
    /** 角色名称拼接（信息行展示） */
    roleText() {
      if (this.superAdmin) return '超级管理员'
      const names = this.roleList.map(r => r.roleName || r.name || r).filter(Boolean)
      return names.length ? names.join('、') : '-'
    },
    deptName() {
      const dept = this.profile && this.profile.dept
      return (dept && (dept.name || dept.deptName)) || '-'
    },
    /** 最近登录时间：yyyy-MM-dd HH:mm:ss（年月日时分秒），统一走 formatTime */
    lastLoginText() {
      const time = this.profile && this.profile.lastLoginTime
      if (!time) return '-'
      const text = String(time)
      // 时间戳（含数字字符串）格式化；日期字符串（历史缓存）原样展示到秒
      if (/^\d+$/.test(text)) return formatTime(Number(text)) || '-'
      return text.length > 19 ? text.slice(0, 19) : text
    }
  },
  watch: {
    profile: {
      immediate: true,
      handler() {
        this.resetProfileForm()
      }
    }
  },
  methods: {
    resetProfileForm() {
      const p = this.profile || {}
      this.profileForm = {
        userName: p.userName || '',
        mobile: p.mobile || '',
        email: p.email || '',
        gender: p.gender || ''
      }
      if (this.$refs.profileForm) this.$refs.profileForm.clearValidate()
    },
    openAvatarPicker() {
      if (this.avatarSaving) return
      this.$refs.avatarUploader.openPicker()
    },
    /** 头像裁剪上传成功后立即保存：avatar 存文件 id（只更新头像，其余字段带当前档案原值） */
    handleAvatarUploaded(file) {
      const avatar = (file && file.id) || ''
      if (!avatar) return
      const p = this.profile || {}
      this.avatarSaving = true
      updateProfile({
        userName: p.userName,
        phone: p.mobile,
        email: p.email,
        gender: p.gender,
        avatar
      }).then(() => {
        this.$message.success('头像已更新')
        // 服务端已刷新档案缓存，重新拉取同步 Navbar 与本页显示
        return this.$store.dispatch('user/getProfile')
      }).catch(() => {}).finally(() => {
        this.avatarSaving = false
      })
    },
    submitProfile() {
      this.$refs.profileForm.validate(valid => {
        if (!valid) return
        this.profileSaving = true
        updateProfile({
          userName: this.profileForm.userName,
          phone: this.profileForm.mobile,
          email: this.profileForm.email,
          gender: this.profileForm.gender,
          // 头像走单独入口保存，这里带上原值避免被清空
          avatar: (this.profile && this.profile.avatar) || null
        }).then(() => {
          this.$message.success('资料已保存')
          return this.$store.dispatch('user/getProfile')
        }).catch(() => {}).finally(() => {
          this.profileSaving = false
        })
      })
    },
    submitPassword() {
      this.$refs.pwdForm.validate(valid => {
        if (!valid) return
        this.pwdSaving = true
        updatePassword({
          oldPassword: this.pwdForm.oldPassword,
          newPassword: this.pwdForm.newPassword
        }).then(() => {
          // 服务端已登出，本地仅清理登录态并跳登录页
          this.$message.success('密码已修改，请重新登录')
          return this.$store.dispatch('user/resetToken').then(() => {
            this.$router.push('/login')
          })
        }).catch(() => {}).finally(() => {
          this.pwdSaving = false
        })
      })
    }
  }
}
</script>

<style lang="scss" scoped>
/* 左侧卡片整体收紧，避免低高度视口出现纵向滚动条 */
.profile-card {
  ::v-deep .el-card__header {
    padding: 12px 20px;
  }
  ::v-deep .el-card__body {
    padding: 14px 20px;
  }
  ::v-deep .el-divider--horizontal {
    margin: 14px 0;
  }
}
.profile-card__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text, #303133);
}
.profile-card__header {
  text-align: center;
}
.profile-avatar {
  position: relative;
  display: inline-block;
  border-radius: 50%;
  cursor: pointer;

  &__img {
    border: 1px solid var(--color-border-light, #ebeef5);
    background: var(--color-fill-light, #f5f7fa);
  }

  &__mask {
    position: absolute;
    inset: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 4px;
    border-radius: 50%;
    background: rgba(0, 0, 0, 0.45);
    color: #fff;
    font-size: 12px;
    opacity: 0;
    transition: opacity 0.2s;

    i {
      font-size: 20px;
    }
  }

  &:hover &__mask {
    opacity: 1;
  }
}
.profile-card__name {
  margin-top: 10px;
  font-size: 20px;
  font-weight: 600;
  color: var(--color-text, #303133);
}
.profile-card__tags {
  margin-top: 6px;
  min-height: 20px;
}
.profile-card__tag {
  margin: 0 4px 4px 0;
}
.profile-info {
  margin: 0;
  padding: 0;
  list-style: none;

  &__item {
    display: flex;
    align-items: center;
    padding: 8px 0;
    font-size: 14px;
    border-bottom: 1px solid var(--color-border-light, #ebeef5);

    &:last-child {
      border-bottom: none;
    }

    i {
      margin-right: 8px;
      font-size: 15px;
      color: var(--color-text-regular, #606266);
    }
  }

  &__label {
    flex: none;
    width: 70px;
    color: var(--color-text, #303133);
  }

  &__value {
    flex: 1;
    min-width: 0;
    text-align: right;
    color: var(--color-text-regular, #606266);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}
.profile-main {
  min-height: 420px;

  ::v-deep .el-tabs__item {
    font-size: 15px;
  }
}
.profile-form {
  max-width: 480px;
  padding-top: 8px;

  ::v-deep .el-form-item__label {
    font-size: 14px;
    font-weight: 600;
  }

  &__gender {
    width: 100%;
  }

  &__tip {
    margin-left: 12px;
    font-size: 12px;
    color: var(--color-text-secondary, #909399);
  }
}
@media (max-width: 767px) {
  .profile-main {
    margin-top: 16px;
  }
}
</style>
