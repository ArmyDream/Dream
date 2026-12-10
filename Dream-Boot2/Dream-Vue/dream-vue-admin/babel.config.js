// Babel 配置：使用 @vue/cli 预设，按需引入 core-js
module.exports = {
  presets: [
    [
      '@vue/cli-plugin-babel/preset',
      {
        useBuiltIns: 'usage',
        corejs: 3
      }
    ]
  ]
}
