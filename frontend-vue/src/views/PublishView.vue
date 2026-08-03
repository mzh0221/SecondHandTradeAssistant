<template>
  <div class="container page-body publish-page">
    <div class="section-header">
      <span class="title">发布商品</span>
      <span class="more">填写描述后可使用「智能提取」自动识别类别 / 价格 / 成色</span>
    </div>

    <div class="publish-card njfu-card">
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="90px"
        label-position="left"
      >
        <el-form-item label="商品名称" prop="name">
          <el-input v-model="form.name" placeholder="如：10.1寸安卓平板 3+32G" maxlength="100" show-word-limit />
        </el-form-item>

        <el-form-item label="商品描述" prop="description">
          <div class="desc-box">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="5"
              placeholder="描述商品的品牌、配置、使用情况、转让原因等，越详细越容易被智能识别，如：出个10.1寸安卓平板，八成新，350块，追剧上网课都流畅"
              maxlength="1000"
              show-word-limit
            />
            <div class="desc-actions">
              <el-button type="primary" plain :loading="extracting" @click="onExtract">
                <el-icon style="margin-right: 4px"><MagicStick /></el-icon>
                智能提取
              </el-button>
              <span class="extract-hint" v-if="extractKeywords.length">
                已识别关键词：
                <el-tag
                  v-for="k in extractKeywords"
                  :key="k"
                  size="small"
                  class="kw-tag"
                  effect="plain"
                >{{ k }}</el-tag>
              </span>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="类别" prop="category">
          <el-select v-model="form.category" placeholder="请选择类别" style="width: 240px">
            <el-option v-for="c in categoryOptions" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>

        <el-form-item label="成色" prop="itemCondition">
          <el-select v-model="form.itemCondition" placeholder="请选择成色" style="width: 240px">
            <el-option v-for="c in conditionOptions" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>

        <el-form-item label="价格（元）" prop="price">
          <el-input-number
            v-model="form.price"
            :min="0"
            :max="999999"
            :precision="2"
            :step="10"
            controls-position="right"
            style="width: 240px"
          />
        </el-form-item>

        <el-form-item label="卖家昵称" prop="seller">
          <el-input v-model="form.seller" disabled maxlength="50" style="width: 240px" />
          <div class="seller-tip">卖家身份以登录账号为准，发布后自动绑定，不可修改</div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" size="large" :loading="submitting" @click="onSubmit">
            发布商品
          </el-button>
          <el-button size="large" @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
      <div class="seller-tip">提示：类别、成色、价格未识别时必须手动填写后才能发布</div>
    </div>
  </div>
</template>

<script>
import { createItem, extractItem } from '../api'
import { ElMessage } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import auth from '../store/auth'

export default {
  name: 'PublishView',
  components: { MagicStick },
  data() {
    return {
      categoryOptions: ['数码电子', '教材书籍', '生活用品', '运动户外', '服饰箱包'],
      conditionOptions: ['全新', '九成新', '八成新', '七成新', '六成新'],
      form: {
        name: '',
        description: '',
        category: '',
        itemCondition: '',
        price: null,
        // 默认取登录用户昵称（路由守卫已保证登录）
        seller: auth.displayName || '水杉学长'
      },
      rules: {
        name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
        description: [{ required: true, message: '请输入商品描述', trigger: 'blur' }],
        category: [{ required: true, message: '请选择类别', trigger: 'change' }],
        itemCondition: [{ required: true, message: '请选择成色', trigger: 'change' }],
        price: [{ required: true, message: '请填写价格', trigger: 'blur' }],
        seller: [{ required: true, message: '请填写卖家昵称', trigger: 'blur' }]
      },
      extractKeywords: [],
      extracting: false,
      submitting: false
    }
  },
  methods: {
    async onExtract() {
      if (!this.form.description || !this.form.description.trim()) {
        ElMessage.warning('请先填写商品描述，再点击「智能提取」')
        return
      }
      this.extracting = true
      try {
        const data = await extractItem(this.form.description)
        if (data.category) this.form.category = data.category
        if (data.price !== null && data.price !== undefined) this.form.price = data.price
        if (data.itemCondition) this.form.itemCondition = data.itemCondition
        this.extractKeywords = data.keywords || []
        ElMessage.success('智能提取完成，请核对信息')
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.extracting = false
      }
    },
    onSubmit() {
      this.$refs.formRef.validate(async (valid) => {
        if (!valid) return
        this.submitting = true
        try {
          const item = await createItem({ ...this.form })
          ElMessage.success('发布成功')
          this.$router.push(`/detail/${item.id}`)
        } catch (e) {
          // 拦截器已提示
        } finally {
          this.submitting = false
        }
      })
    },
    onReset() {
      this.form = {
        name: '',
        description: '',
        category: '',
        itemCondition: '',
        price: null,
        seller: auth.displayName || '水杉学长'
      }
      this.extractKeywords = []
      this.$refs.formRef.clearValidate()
    }
  }
}
</script>

<style scoped>
.publish-page {
  max-width: 900px;
}

.publish-card {
  padding: 28px 32px 20px;
}

.desc-box {
  width: 100%;
}

.desc-actions {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.extract-hint {
  font-size: 13px;
  color: #666666;
}

.seller-tip {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 18px;
}

.kw-tag {
  margin-right: 6px;
}
</style>
