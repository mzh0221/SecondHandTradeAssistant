<template>
  <div class="container page-body notfound-page">
    <div class="notfound-card njfu-card">
      <div class="nf-code">404</div>
      <div class="nf-title">页面不存在或已被移除</div>
      <div class="nf-desc">您访问的地址可能已失效，请返回首页继续逛逛。</div>
      <el-button type="primary" size="large" @click="$router.push('/')">
        <el-icon style="margin-right: 6px"><HomeFilled /></el-icon>
        返回首页
      </el-button>
    </div>
  </div>
</template>

<script>
import { HomeFilled } from '@element-plus/icons-vue'

export default {
  name: 'NotFoundView',
  components: { HomeFilled }
}
</script>

<style scoped>
.notfound-page {
  max-width: 720px;
  padding-top: 60px;
}

.notfound-card {
  padding: 60px 40px;
  text-align: center;
}

.nf-code {
  font-size: 72px;
  font-weight: 800;
  color: #006f4f;
  line-height: 1;
  margin-bottom: 12px;
  letter-spacing: 4px;
}

.nf-title {
  font-size: 20px;
  color: #333333;
  font-weight: 600;
  margin-bottom: 10px;
}

.nf-desc {
  font-size: 14px;
  color: #999999;
  margin-bottom: 28px;
}
</style>
