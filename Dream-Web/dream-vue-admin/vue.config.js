/**
 * vue-cli 配置文件
 * 1. 多后端代理：默认 /api -> 业务后端；额外代理通过 VUE_APP_PROXY 环境变量以 JSON 配置
 *    例如 VUE_APP_PROXY='{"api2":{"target":"http://localhost:9059","pathRewrite":{"^/api2":""}}}'
 * 2. SVG 雪碧图：src/icons/svg 下的 svg 走 svg-sprite-loader，其余 svg 仍走 file-loader
 * 3. 生产环境 gzip 压缩：compression-webpack-plugin
 */
'use strict'

const fs = require('fs')
const path = require('path')
const webpack = require('webpack')
const CompressionWebpackPlugin = require('compression-webpack-plugin')

const port = process.env.port || process.env.npm_config_port || 9528
const isProduction = process.env.NODE_ENV === 'production'

/**
 * vue-cli 的 friendly-errors 直接读 compilation.warnings 原始数组，
 * 不走 webpack 的 ignoreWarnings（processWarnings → stats）过滤链，
 * 因此在 afterSeal 原位剔除「样式空模块无导出」类无害告警
 */
class FilterStyleWarningsPlugin {
  apply(compiler) {
    const strip = compilation => {
      const warnings = compilation.warnings
      for (let i = warnings.length - 1; i >= 0; i--) {
        const msg = (warnings[i] && warnings[i].message) || ''
        if (/export 'default' \(imported as 'style\d*'\) was not found/.test(msg)) {
          warnings.splice(i, 1)
        }
      }
    }
    compiler.hooks.thisCompilation.tap('FilterStyleWarningsPlugin', compilation => {
      compilation.hooks.afterSeal.tap('FilterStyleWarningsPlugin', () => strip(compilation))
    })
  }
}

/**
 * 解析环境变量中的多代理配置：支持前缀 -> { target, changeOrigin?, pathRewrite? }
 * 额外代理既支持完整对象配置，也支持简写字符串（直接作为 target）
 * 例如 VUE_APP_PROXY = '{"api2":{"target":"http://localhost:9059","pathRewrite":{"^/api2":""}},"file":"http://localhost:9060"}'
 */
function resolveProxy() {
  const proxy = {}
  // 默认主代理
  proxy['/api'] = {
    target: process.env.VUE_APP_API_TARGET || 'http://localhost:9058',
    changeOrigin: true,
    pathRewrite: { '^/api': '' }
  }
  // 解析额外代理（VUE_APP_PROXY 为 JSON 字符串）
  if (process.env.VUE_APP_PROXY) {
    try {
      const extra = JSON.parse(process.env.VUE_APP_PROXY)
      Object.keys(extra).forEach(prefix => {
        const cfg = extra[prefix]
        // 简写：字符串直接作为 target，缺省不做 path 重写
        proxy[prefix] = typeof cfg === 'string'
          ? { target: cfg, changeOrigin: true }
          : {
              target: cfg.target,
              changeOrigin: cfg.changeOrigin !== false,
              pathRewrite: cfg.pathRewrite || {}
            }
      })
    } catch (e) {
      console.warn('[vue.config.js] VUE_APP_PROXY 解析失败，已忽略:', e.message)
    }
  }
  return proxy
}

/**
 * 从 element-ui 自带的 icon.css 中提取全部图标 class（如 el-icon-user）。
 * 构建期生成常量注入代码，图标清单随组件库升级自动同步，运行期无需再扫描样式表。
 */
function readElementIcons() {
  const cssPath = require.resolve('element-ui/lib/theme-chalk/icon.css')
  const css = fs.readFileSync(cssPath, 'utf8')
  const names = new Set()
  ;(css.match(/\.el-icon-[a-zA-Z0-9-]+/g) || []).forEach(cls => {
    const name = cls.slice(1)
    // 过滤 .el-icon--left / .el-icon--right 这类方向修饰类
    if (name.indexOf('--') > -1) return
    names.add(name)
  })
  return Array.from(names).sort()
}

module.exports = {
  publicPath: '/',
  outputDir: 'dist',
  assetsDir: 'static',
  lintOnSave: false,
  productionSourceMap: false,
  // sass-loader 走现代编译 API，消除 dart-sass「legacy JS API」弃用告警
  css: {
    loaderOptions: {
      scss: { api: 'modern' }
    }
  },
  devServer: {
    port: port,
    open: true,
    client: {
      overlay: { warnings: false, errors: true }
    },
    proxy: resolveProxy()
  },
  chainWebpack: config => {
    // svg-sprite-loader：仅处理 src/icons/svg 目录
    config.module
      .rule('svg')
      .exclude.add(path.resolve(__dirname, 'src/icons/svg'))
      .end()
    config.module
      .rule('icons')
      .test(/\.svg$/)
      .include.add(path.resolve(__dirname, 'src/icons/svg'))
      .end()
      .use('svg-sprite-loader')
      .loader('svg-sprite-loader')
      .options({ symbolId: 'icon-[name]' })
  },
  configureWebpack: () => {
    const config = {
      name: 'Dream Admin',
      resolve: {
        alias: {
          '@': path.resolve(__dirname, 'src')
        }
      },
      // vue-loader 会为每个 <style> 块注入 `import style0 from 'xxx.vue?vue&type=style...'`，
      // 生产构建下该模块由 mini-css-extract 处理：样式已被抽到 css 文件，模块运行期无导出属设计行为，
      // 但新版 webpack 的 ESM 链接检查会误报「module has no exports」。
      // 这里按 message 定向忽略（webpack 原生 stats 消费者走此配置），
      // vue-cli friendly-errors 的显示则由上方 FilterStyleWarningsPlugin 原位剔除
      ignoreWarnings: [
        /export 'default' \(imported as 'style\d*'\) was not found/
      ],
      optimization: {
        // 把 webpack runtime 拆成独立 chunk：业务代码变更不再重写整个 app 入口，
        // 同时消除「建议设置 optimization.runtimeChunk」的性能告警
        runtimeChunk: 'single'
      },
      plugins: [
        new FilterStyleWarningsPlugin(),
        // 注入 Element UI 全量图标清单：项目启动即可用，不依赖运行期扫描
        new webpack.DefinePlugin({
          __ELEMENT_ICONS__: JSON.stringify(readElementIcons())
        })
      ]
    }
    if (isProduction) {
      // 生产环境 gzip 压缩
      config.plugins.push(
        new CompressionWebpackPlugin({
          filename: '[path][base].gz',
          algorithm: 'gzip',
          test: /\.(js|css|html|svg)$/,
          threshold: 10240, // 超过 10KB 才压缩
          minRatio: 0.8
        })
      )
    }
    return config
  }
}
