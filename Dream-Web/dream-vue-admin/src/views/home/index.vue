<template>
  <!-- 首页：欢迎信息（昵称 / 租户 / 角色） -->
  <div class="home">
    <el-card class="app-card">
      <h2>您好，{{ displayName }}！</h2>
      <p>欢迎使用 Dream 后台管理系统。</p>
      <el-descriptions :column="2" border style="margin-top: 20px">
        <el-descriptions-item label="登录账号">{{ profile.account }}</el-descriptions-item>
        <el-descriptions-item label="显示名称">{{ profile.userName }}</el-descriptions-item>
        <el-descriptions-item label="所属租户">{{ profile.tenantName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="所属部门">{{ (profile.dept && profile.dept.deptName) || '-' }}</el-descriptions-item>
        <el-descriptions-item label="角色">
          <el-tag
            v-for="role in profile.roles || []"
            :key="role.id"
            size="small"
            style="margin-right: 5px"
          >{{ role.roleName }}</el-tag>
          <el-tag v-if="profile.superAdmin" type="danger" size="small">超级管理员</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ profile.email || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import { displayNameOf } from '@/utils/role'

export default {
  name: 'Home',
  computed: {
    ...mapGetters(['profile']),
    displayName() {
      return displayNameOf(this.profile)
    }
  }
}
</script>