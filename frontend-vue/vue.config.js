const { defineConfig } = require('@vue/cli-service')

module.exports = defineConfig({
  transpileDependencies: true,
  lintOnSave: false,
  productionSourceMap: false,
  devServer: {
    port: 3000,
    proxy: {
      // Java Spring Boot 后端（商品/议价/用户行为）
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // Python FastAPI AI 服务（/health /polish /generate）
      '/ai': {
        target: 'http://localhost:8000',
        changeOrigin: true,
        pathRewrite: { '^/ai': '' }
      }
    }
  }
})
