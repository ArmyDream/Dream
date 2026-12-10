<template>
  <!-- 注册页：账号 / 密码 / 确认密码（后端暂未开放注册接口，前端占位） -->
  <div class="register-container">
    <el-form
      ref="registerForm"
      :model="registerForm"
      :rules="registerRules"
      class="register-form"
      label-position="left"
    >
      <div class="title-container">
        <h3 class="title">注册账号</h3>
      </div>
      <el-form-item prop="account">
        <el-input
          v-model="registerForm.account"
          placeholder="账号"
          prefix-icon="el-icon-user"
          autocomplete="off"
        />
      </el-form-item>
      <el-form-item prop="password">
        <el-input
          v-model="registerForm.password"
          type="password"
          placeholder="密码"
          prefix-icon="el-icon-lock"
          show-password
        />
      </el-form-item>
      <el-form-item prop="confirmPassword">
        <el-input
          v-model="registerForm.confirmPassword"
          type="password"
          placeholder="确认密码"
          prefix-icon="el-icon-lock"
          show-password
        />
      </el-form-item>
      <el-button
        :loading="loading"
        type="primary"
        style="width: 100%; margin-bottom: 20px"
        @click.native.prevent="handleRegister"
      >
        注 册
      </el-button>
      <div class="login-link">
        已有账号？<router-link to="/login">去登录</router-link>
      </div>
    </el-form>
  </div>
</template>

<script>
export default {
  name: 'RegisterPage',
  data() {
    const validateConfirm = (rule, value, callback) => {
      if (value !== this.registerForm.password) {
        callback(new Error('两次输入的密码不一致'))
      } else {
        callback()
      }
    }
    return {
      registerForm: {
        account: '',
        password: '',
        confirmPassword: ''
      },
      registerRules: {
        account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
        confirmPassword: [
          { required: true, message: '请再次输入密码', trigger: 'blur' },
          { validator: validateConfirm, trigger: 'blur' }
        ]
      },
      loading: false
    }
  },
  methods: {
    handleRegister() {
      this.$refs.registerForm.validate(valid => {
        if (!valid) return
        this.loading = true
        // 后端暂未开放注册接口，仅前端占位提示
        this.$message.info('注册功能暂未开放，请联系管理员')
        this.loading = false
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.register-container {
  min-height: 100%;
  width: 100%;
  background-color: #2d3a4b;
  display: flex;
  align-items: center;
  justify-content: center;
}
.register-form {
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
.login-link {
  text-align: center;
  font-size: 14px;
  color: #909399;
  a {
    color: #409eff;
  }
}
</style>