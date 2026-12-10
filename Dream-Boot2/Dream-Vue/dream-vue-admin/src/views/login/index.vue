<template>
  <!-- 登录页：账号 / 密码 / 租户编码（选填） -->
  <div class="login-container">
    <el-form
      ref="loginForm"
      :model="loginForm"
      :rules="loginRules"
      class="login-form"
      label-position="left"
    >
      <div class="title-container">
        <h3 class="title">Dream 后台管理</h3>
      </div>
      <el-form-item prop="account">
        <el-input
          v-model="loginForm.account"
          placeholder="账号"
          prefix-icon="el-icon-user"
          autocomplete="off"
        />
      </el-form-item>
      <el-form-item prop="password">
        <el-input
          v-model="loginForm.password"
          type="password"
          placeholder="密码"
          prefix-icon="el-icon-lock"
          show-password
          @keyup.enter.native="handleLogin"
        />
      </el-form-item>
      <el-form-item>
        <el-input
          v-model="loginForm.tenantCode"
          placeholder="租户编码（选填）"
          prefix-icon="el-icon-office-building"
        />
      </el-form-item>
      <el-button
        :loading="loading"
        type="primary"
        style="width: 100%; margin-bottom: 20px"
        @click.native.prevent="handleLogin"
      >
        登 录
      </el-button>
    </el-form>
  </div>
</template>

<script>
import { isNavigationFailure, NavigationFailureType } from 'vue-router'

export default {
  name: 'LoginPage',
  data() {
    return {
      loginForm: {
        account: '',
        password: '',
        tenantCode: ''
      },
      loginRules: {
        account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      },
      loading: false
    }
  },
  methods: {
    handleLogin() {
      this.$refs.loginForm.validate(valid => {
        if (!valid) return
        this.loading = true
        const data = { ...this.loginForm }
        if (!data.tenantCode) delete data.tenantCode
        this.$store.dispatch('user/login', data).then(() => {
          // 首次登录会由全局守卫注入动态路由并 replace 到目标页，
          // 原 push 会以 redirected 失败结束，这里识别为正常导航而不是异常。
          this.$router.push(this.$route.query.redirect || '/').catch(err => {
            if (!isNavigationFailure(err, NavigationFailureType.redirected) &&
                !isNavigationFailure(err, NavigationFailureType.duplicated)) {
              console.error(err)
            }
          })
        }).catch(() => {}).finally(() => {
          this.loading = false
        })
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.login-container {
  min-height: 100%;
  width: 100%;
  background-color: #2d3a4b;
  display: flex;
  align-items: center;
  justify-content: center;
}
.login-form {
  width: 400px;
  padding: 35px;
  background: #fff;
  border-radius: 6px;
}
.title-container {
  margin-bottom: 25px;
  .title {
    margin: 0;
    text-align: center;
    font-size: 22px;
    color: #303133;
  }
}
</style>
