<template>
  <div class="bargain-chat njfu-card">
    <!-- 头部 -->
    <div class="chat-head">
      <div class="chat-head-left">
        <span class="chat-title">议价聊天</span>
        <span class="chat-item">{{ itemName }}</span>
      </div>
      <el-tag
        v-if="status"
        :type="statusTag.type"
        effect="light"
        size="small"
        round
      >{{ statusTag.text }}</el-tag>
    </div>

    <!-- 消息区 -->
    <div class="chat-body" ref="bodyRef">
      <div v-if="messages.length === 0" class="chat-welcome">
        与卖家「{{ sellerName }}」就「{{ itemName }}」议价，当前标价
        <b class="text-orange">¥{{ priceText(itemPrice) }}</b>
      </div>

      <div
        v-for="(m, i) in messages"
        :key="i"
        class="msg-row"
        :class="m.sender === 'BUYER' ? 'from-buyer' : 'from-seller'"
      >
        <div class="msg-avatar">{{ m.sender === 'BUYER' ? '买' : '卖' }}</div>
        <div class="msg-main">
          <div class="msg-meta">
            <span class="msg-role-tag" :class="roleTagClass(m.role)">{{ roleText(m.role) }}</span>
            <span v-if="m.price !== null && m.price !== undefined" class="msg-price">¥{{ priceText(m.price) }}</span>
            <span class="msg-time">{{ formatTime(m.createdAt) }}</span>
          </div>
          <div class="msg-bubble" v-if="m.content">{{ m.content }}</div>
        </div>
      </div>
    </div>

    <!-- 状态提示 -->
    <div v-if="status === 'ACCEPTED'" class="chat-tip tip-success">
      <el-icon><CircleCheckFilled /></el-icon>
      双方已达成一致，交易成交（¥{{ priceText(currentPrice) }}），商品已标记为已售。
    </div>
    <div v-else-if="status === 'REJECTED'" class="chat-tip tip-reject">
      <el-icon><CircleCloseFilled /></el-icon>
      本次议价已结束，双方可重新发起新的议价。
    </div>

    <!-- 操作区：按状态控制 -->
    <div class="chat-actions">
      <!-- 未发起议价 -->
      <div v-if="!sessionId" class="action-init">
        <div class="action-row">
          <span class="action-label">期望价格</span>
          <el-input-number
            v-model="initOffer"
            :min="1"
            :max="999999"
            :precision="2"
            :step="10"
            controls-position="right"
          />
          <el-button type="primary" :loading="sending" @click="startSession">
            发起议价
          </el-button>
        </div>
        <div class="action-hint">发起后卖家可还价，双方可通过 AI 辅助话术达成一致。</div>
      </div>

      <!-- 议价中 -->
      <div v-else-if="status === 'NEGOTIATING'" class="action-negotiating">
        <div class="action-row role-row">
          <span class="action-label">当前角色</span>
          <el-radio-group v-model="role" size="small">
            <el-radio-button label="BUYER">我是买家</el-radio-button>
            <el-radio-button label="SELLER">我是卖家</el-radio-button>
          </el-radio-group>
          <span class="action-current">当前协商价 ¥{{ priceText(currentPrice) }}</span>
        </div>

        <div class="action-row">
          <span class="action-label">{{ role === 'BUYER' ? '出价' : '还价' }}价格</span>
          <el-input-number
            v-model="priceInput"
            :min="1"
            :max="999999"
            :precision="2"
            :step="10"
            controls-position="right"
          />
        </div>

        <div class="action-row">
          <span class="action-label">留言</span>
          <el-input
            v-model="contentInput"
            type="textarea"
            :rows="2"
            maxlength="200"
            show-word-limit
            placeholder="说点什么…（可选）"
          />
        </div>

        <div class="action-btns">
          <el-button
            v-if="role === 'BUYER'"
            type="primary"
            :loading="sending"
            @click="sendOffer"
          >出价</el-button>
          <el-button
            v-else
            type="primary"
            :loading="sending"
            @click="sendCounter"
          >还价</el-button>
          <el-button
            v-if="role === 'BUYER'"
            type="success"
            plain
            :loading="sending"
            @click="sendAccept"
          >接受并成交</el-button>
          <el-button
            type="danger"
            plain
            :loading="sending"
            @click="sendReject"
          >拒绝</el-button>
          <el-button
            class="ai-btn"
            :loading="aiLoading"
            @click="askAi"
          >
            <el-icon style="margin-right: 4px"><MagicStick /></el-icon>
            AI 话术
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import {
  createBargainSession,
  getBargainSession,
  offerPrice,
  counterPrice,
  acceptBargain,
  rejectBargain,
  aiReply
} from '../api'
import { ElMessage } from 'element-plus'
import { CircleCheckFilled, CircleCloseFilled, MagicStick } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import auth from '../store/auth'
import { priceText, formatTime } from '../utils/format'

export default {
  name: 'BargainChat',
  components: { CircleCheckFilled, CircleCloseFilled, MagicStick },
  setup() {
    const router = useRouter()
    return { router }
  },
  props: {
    itemId: { type: [Number, String], required: true },
    itemName: { type: String, default: '' },
    sellerName: { type: String, default: '' },
    itemPrice: { type: Number, default: 0 }
  },
  data() {
    return {
      sessionId: null,
      status: null,
      currentPrice: 0,
      messages: [],
      role: 'BUYER',
      initOffer: null,
      priceInput: null,
      contentInput: '',
      loading: false,
      sending: false,
      aiLoading: false
    }
  },
  computed: {
    statusTag() {
      if (this.status === 'ACCEPTED') return { type: 'success', text: '已成交' }
      if (this.status === 'REJECTED') return { type: 'info', text: '已结束' }
      return { type: 'warning', text: '议价中' }
    }
  },
  created() {
    if (!this.initOffer && this.itemPrice > 0) {
      this.initOffer = Math.round(this.itemPrice * 0.9 * 100) / 100
    }
  },
  methods: {
    roleText(role) {
      return { OFFER: '出价', COUNTER: '还价', ACCEPT: '接受', REJECT: '拒绝' }[role] || role
    },
    roleTagClass(role) {
      return { OFFER: 'tag-offer', COUNTER: 'tag-counter', ACCEPT: 'tag-accept', REJECT: 'tag-reject' }[role] || ''
    },
    applySession(data) {
      this.sessionId = data.sessionId || data.id || this.sessionId
      this.status = data.status || null
      this.currentPrice = data.currentPrice ?? this.currentPrice
      this.messages = data.messages || []
      this.scrollToBottom()
    },
    scrollToBottom() {
      this.$nextTick(() => {
        const el = this.$refs.bodyRef
        if (el) el.scrollTop = el.scrollHeight
      })
    },
    async startSession() {
      // 发起议价需要登录
      if (!auth.isLoggedIn) {
        this.router.push({ name: 'login', query: { redirect: this.$route.fullPath } })
        return
      }
      if (!this.initOffer || this.initOffer <= 0) {
        ElMessage.warning('请填写期望价格')
        return
      }
      this.sending = true
      try {
        const data = await createBargainSession({
          itemId: this.itemId,
          buyerId: auth.userId,
          offerPrice: this.initOffer
        })
        this.applySession(data)
        this.priceInput = this.initOffer
        ElMessage.success('已发起议价')
      } catch (e) {
        // 错误提示已在拦截器处理
      } finally {
        this.sending = false
      }
    },
    async reloadSession() {
      if (!this.sessionId) return
      try {
        const data = await getBargainSession(this.sessionId)
        this.applySession(data)
      } catch (e) {
        // 忽略，保留本地状态
      }
    },
    async sendOffer() {
      if (!this.priceInput || this.priceInput <= 0) {
        ElMessage.warning('请填写出价价格')
        return
      }
      this.sending = true
      try {
        await offerPrice(this.sessionId, {
          price: this.priceInput,
          content: this.contentInput || `我的出价：¥${this.priceText(this.priceInput)}`
        })
        this.contentInput = ''
        await this.reloadSession()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendCounter() {
      if (!this.priceInput || this.priceInput <= 0) {
        ElMessage.warning('请填写还价价格')
        return
      }
      this.sending = true
      try {
        await counterPrice(this.sessionId, {
          price: this.priceInput,
          content: this.contentInput || `我的还价：¥${this.priceText(this.priceInput)}`
        })
        this.contentInput = ''
        await this.reloadSession()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendAccept() {
      this.sending = true
      try {
        await acceptBargain(this.sessionId, {
          content: this.contentInput || '成交！'
        })
        this.contentInput = ''
        await this.reloadSession()
        ElMessage.success('交易成交')
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendReject() {
      this.sending = true
      try {
        await rejectBargain(this.sessionId, {
          by: this.role,
          content: this.contentInput || '算了，不议了'
        })
        this.contentInput = ''
        await this.reloadSession()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    buildContext() {
      const recent = this.messages.slice(-4)
      const lines = recent.map((m) => {
        const who = m.sender === 'BUYER' ? '买家' : '卖家'
        const price = m.price !== null && m.price !== undefined ? `（¥${this.priceText(m.price)}）` : ''
        return `${who}${price}: ${m.content || ''}`
      })
      return lines.join('\n')
    },
    async askAi() {
      this.aiLoading = true
      try {
        const data = await aiReply(this.sessionId, {
          sender: this.role,
          context: this.buildContext()
        })
        this.contentInput = data.content || '不好意思，当前网络繁忙，请稍后再试。'
      } catch (e) {
        this.contentInput = 'AI 服务暂不可用，请手动输入您的想法。'
      } finally {
        this.aiLoading = false
      }
    },
    priceText,
    formatTime
  }
}
</script>

<style scoped>
.bargain-chat {
  padding: 18px 18px 16px;
  display: flex;
  flex-direction: column;
}

.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 2px solid #006f4f;
  margin-bottom: 14px;
}

.chat-head-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.chat-title {
  font-size: 17px;
  font-weight: 700;
  color: #333333;
}

.chat-item {
  font-size: 13px;
  color: #666666;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 180px;
}

.chat-body {
  height: 320px;
  overflow-y: auto;
  padding: 8px 2px;
  background: #f8faf4;
  border-radius: 6px;
  border: 1px solid #eef0e6;
  margin-bottom: 12px;
}

.chat-welcome {
  text-align: center;
  color: #888888;
  font-size: 13px;
  padding: 30px 10px;
  line-height: 1.8;
}

.msg-row {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
  align-items: flex-start;
}

.from-buyer .msg-main {
  order: 2;
}

.from-buyer .msg-avatar {
  order: 1;
  background: #006f4f;
}

.from-seller .msg-avatar {
  background: #e6901e;
}

.msg-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  flex-shrink: 0;
}

.msg-main {
  max-width: 72%;
  min-width: 0;
}

.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 12px;
  color: #999999;
}

.msg-role-tag {
  display: inline-block;
  padding: 1px 8px;
  border-radius: 10px;
  font-size: 11px;
  line-height: 1.6;
  color: #ffffff;
}

.tag-offer { background: #006f4f; }
.tag-counter { background: #308a70; }
.tag-accept { background: #009dab; }
.tag-reject { background: #b0b4a8; }

.msg-price {
  color: #e6901e;
  font-weight: 700;
}

.msg-bubble {
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 14px;
  color: #333333;
  background: #ffffff;
  border: 1px solid #e6e8df;
  word-break: break-word;
  line-height: 1.6;
}

.from-buyer .msg-bubble {
  background: #e9f4ee;
  border-color: #cfe6dc;
}

.chat-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 12px;
  border-radius: 6px;
  font-size: 13px;
  margin-bottom: 12px;
}

.tip-success {
  background: #e7f4ec;
  color: #006f4f;
  border: 1px solid #bfe0d0;
}

.tip-reject {
  background: #f3f4ee;
  color: #888888;
  border: 1px solid #e3e5da;
}

.action-init,
.action-negotiating {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.action-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.action-label {
  font-size: 13px;
  color: #666666;
  width: 60px;
  flex-shrink: 0;
}

.action-hint {
  font-size: 12px;
  color: #999999;
}

.role-row {
  gap: 8px;
}

.action-current {
  font-size: 13px;
  color: #e6901e;
  font-weight: 600;
  margin-left: auto;
}

.action-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.ai-btn {
  margin-left: auto;
}
</style>
