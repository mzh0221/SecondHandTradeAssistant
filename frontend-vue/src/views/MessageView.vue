<template>
  <div class="container page-body msg-page">
    <div class="msg-layout njfu-card">
      <!-- 左侧：会话列表 -->
      <div class="conv-list">
        <div class="conv-header">消息</div>
        <div v-loading="loadingConvs" class="conv-body">
          <!-- 系统通知（固定置顶）：收藏/浏览类目的同类新品推荐 -->
          <div class="conv-item system-item" :class="{ active: systemActive }" @click="openSystem">
            <div class="conv-avatar system-avatar">
              <el-icon :size="18"><Bell /></el-icon>
            </div>
            <div class="conv-info">
              <div class="conv-top">
                <span class="conv-name">系统通知</span>
              </div>
              <div class="conv-last">
                <span class="conv-content">关注类目的新品推荐</span>
                <el-badge v-if="systemUnread > 0" :value="systemUnread" :max="99" class="conv-badge" />
              </div>
            </div>
          </div>
          <el-empty v-if="!loadingConvs && conversations.length === 0" description="暂无消息，去商品详情页联系卖家吧" :image-size="70" />
          <div
            v-for="c in conversations"
            :key="c.otherId"
            class="conv-item"
            :class="{ active: currentOtherId === c.otherId }"
            @click="openConversation(c)"
          >
            <div class="conv-avatar">{{ c.otherName.charAt(0) }}</div>
            <div class="conv-info">
              <div class="conv-top">
                <span class="conv-name">{{ c.otherName }}</span>
                <span class="conv-time">{{ shortTime(c.lastTime) }}</span>
              </div>
              <div class="conv-last">
                <span class="conv-content">{{ c.itemName ? '关于：' + c.itemName : c.lastContent }}</span>
                <el-badge v-if="c.unread > 0" :value="c.unread" :max="99" class="conv-badge" />
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧：聊天窗口 -->
      <div class="chat-panel">
        <!-- 系统通知面板 -->
        <template v-if="systemActive">
          <div class="chat-header">系统通知</div>
          <div class="chat-body noti-body" v-loading="loadingNoti">
            <el-empty v-if="!loadingNoti && notifications.length === 0" description="暂无系统通知，多收藏浏览喜欢的类别吧" :image-size="70" />
            <div v-for="n in notifications" :key="n.id" class="noti-card" @click="goDetail(n.itemId)">
              <span class="noti-dot" :class="{ 'is-read': n.read }"></span>
              <div class="noti-info">
                <div class="noti-content">{{ n.content }}</div>
                <div class="noti-time">{{ formatTime(n.createdAt) }}</div>
              </div>
              <span class="noti-go">查看商品 ›</span>
            </div>
          </div>
        </template>

        <!-- 用户会话（私信 + 议价） -->
        <template v-else-if="currentOther">
          <div class="chat-header">
            <span>{{ currentOther.otherName }}</span>
            <span v-if="sessionItemName" class="header-item">关于：{{ sessionItemName }}</span>
          </div>
          <div ref="msgBody" class="chat-body" v-loading="loadingMsgs">
            <el-empty v-if="!loadingMsgs && messages.length === 0" description="打个招呼，聊聊价格吧" :image-size="70" />
            <div
              v-for="(m, i) in messages"
              :key="m.type + '-' + m.id + '-' + i"
              class="msg-row"
              :class="isMine(m) ? 'mine' : 'theirs'"
            >
              <template v-if="m.type === 'BARGAIN'">
                <div class="bargain-bubble" :class="'bg-' + (m.role || 'offer').toLowerCase()">
                  <span class="bargain-tag">{{ roleText(m.role) }}</span>
                  <span v-if="m.price !== null && m.price !== undefined" class="bargain-price">
                    ¥{{ priceText(m.price) }}
                  </span>
                </div>
                <div v-if="m.content" class="msg-bubble bargain-text">{{ m.content }}</div>
                <div class="msg-time">{{ formatTime(m.createdAt) }}</div>
              </template>
              <template v-else>
                <div class="msg-bubble">{{ m.content }}</div>
                <div class="msg-time">{{ formatTime(m.createdAt) }}</div>
              </template>
            </div>
          </div>

          <!-- 议价面板：会话关联在售商品时展示（无角色选择，身份由后端判定） -->
          <div v-if="bargainEnabled" class="bargain-panel">
            <template v-if="!bargain || !bargain.sessionId">
              <div class="bp-row">
                <span class="bp-title">对「{{ sessionItemName }}」发起议价</span>
                <span v-if="currentItemPrice" class="bp-tag-price">标价 ¥{{ priceText(currentItemPrice) }}</span>
              </div>
              <div class="bp-row">
                <span class="bp-label">期望价格</span>
                <el-input-number
                  v-model="initOffer"
                  :min="1"
                  :max="999999"
                  :precision="2"
                  :step="10"
                  controls-position="right"
                  class="bp-input"
                />
                <el-button type="primary" :loading="sending" @click="startBargain">发起议价</el-button>
              </div>
            </template>

            <template v-else-if="bargain.status === 'NEGOTIATING'">
              <div class="bp-row">
                <span class="bp-title">议价中</span>
                <span class="bp-tag-price">当前协商价 ¥{{ priceText(bargain.currentPrice) }}</span>
              </div>
              <div class="bp-row">
                <span class="bp-label">{{ bargain.role === 'BUYER' ? '出价' : '还价' }}</span>
                <el-input-number
                  v-model="priceInput"
                  :min="1"
                  :max="999999"
                  :precision="2"
                  :step="10"
                  controls-position="right"
                  class="bp-input"
                />
                <el-button type="primary" :loading="sending" @click="sendPrice">
                  {{ bargain.role === 'BUYER' ? '出价' : '还价' }}
                </el-button>
                <span class="bp-hint">留言可在下方输入框填写，随议价一并发送</span>
              </div>
              <div class="bp-row bp-btns">
                <el-button
                  v-if="bargain.role === 'SELLER'"
                  type="success"
                  plain
                  :loading="sending"
                  @click="sendAccept"
                >接受并成交</el-button>
                <el-button type="danger" plain :loading="sending" @click="sendReject">拒绝</el-button>
                <el-button class="bp-ai" :loading="aiLoading" @click="askAi">
                  <el-icon style="margin-right: 4px"><MagicStick /></el-icon>
                  AI 话术
                </el-button>
              </div>
            </template>

            <template v-else-if="bargain.status === 'ACCEPTED'">
              <div class="bp-tip tip-success">
                <el-icon><CircleCheckFilled /></el-icon>
                双方已达成一致，交易成交（¥{{ priceText(bargain.currentPrice) }}），商品已标记为已售。
              </div>
            </template>

            <template v-else-if="bargain.status === 'REJECTED'">
              <div class="bp-tip tip-reject">
                <el-icon><CircleCloseFilled /></el-icon>
                本次议价已结束，可重新发起议价。
                <el-button size="small" type="primary" plain @click="resetBargain">重新议价</el-button>
              </div>
            </template>
          </div>

          <div class="chat-input">
            <el-input
              v-model="draft"
              type="textarea"
              :rows="2"
              maxlength="500"
              show-word-limit
              resize="none"
              :placeholder="inputPlaceholder"
              @keydown.enter.exact.prevent="onSend"
            />
            <div class="chat-input-actions">
              <el-button
                v-if="showBargainQuick"
                type="warning"
                plain
                :loading="sending"
                @click="quickOffer"
              >{{ quickOfferLabel }}</el-button>
              <el-button type="primary" :loading="sending" @click="onSend">发送</el-button>
            </div>
          </div>
        </template>

        <!-- 无选中会话 -->
        <div v-else class="chat-empty">
          <el-icon :size="56" color="#cfe0d8"><ChatDotRound /></el-icon>
          <p>选择一个会话开始聊天</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import {
  getConversations,
  getMessages,
  sendMessage,
  getUnreadCount,
  getNotifications,
  createBargainSession,
  offerPrice,
  counterPrice,
  acceptBargain,
  rejectBargain,
  aiReply,
  resetBargainSession
} from '../api'
import auth from '../store/auth'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Bell, MagicStick, CircleCheckFilled, CircleCloseFilled } from '@element-plus/icons-vue'
import { priceText, formatTime } from '../utils/format'

export default {
  name: 'MessageView',
  components: { ChatDotRound, Bell, MagicStick, CircleCheckFilled, CircleCloseFilled },
  data() {
    return {
      auth,
      conversations: [],
      currentOtherId: null,
      currentOther: null,
      messages: [],
      draft: '',
      loadingConvs: false,
      loadingMsgs: false,
      sending: false,
      unreadTotal: 0,
      systemActive: false,
      systemUnread: 0,
      notifications: [],
      loadingNoti: false,
      // 议价状态（来自混合聊天接口 bargain 字段）
      bargain: null,
      initOffer: null,
      priceInput: null,
      aiLoading: false,
      refreshing: false
    }
  },
  computed: {
    isLoggedIn() {
      return auth.isLoggedIn
    },
    /** 当前会话关联商品名（来自会话摘要或详情页跳转 query） */
    sessionItemName() {
      return this.currentOther && this.currentOther.itemName ? this.currentOther.itemName : this.$route.query.itemName || ''
    },
    /** 当前会话关联商品标价 */
    currentItemPrice() {
      return this.currentOther && this.currentOther.itemPrice
    },
    /** 是否展示议价面板：已关联商品且商品在售（已售仅展示成交结果，不展示操作） */
    bargainEnabled() {
      if (!this.sessionItemName) return false
      if (this.bargain && this.bargain.sessionId) return true // 已有议价会话（含已成交/已结束）
      return this.currentOther && this.currentOther.itemStatus === 'ON_SALE'
    },
    /** 议价进行中（可出价/还价） */
    bargaining() {
      return this.bargain && this.bargain.sessionId && this.bargain.status === 'NEGOTIATING'
    },
    /** 输入框 placeholder：议价进行中提示可填留言，否则普通聊天 */
    inputPlaceholder() {
      if (this.bargaining) {
        return this.bargain.role === 'SELLER'
          ? '输入还价留言或聊天内容，回车发送'
          : '输入出价留言或聊天内容，回车发送'
      }
      return '输入消息，Enter 发送（Shift+Enter 换行）'
    },
    /** 是否显示"快捷出价/还价"按钮：议价进行中时显示，输入内容随议价发送 */
    showBargainQuick() {
      return this.bargaining && !!(this.draft && this.draft.trim())
    },
    quickOfferLabel() {
      if (!this.bargaining) return '出价'
      return this.bargain.role === 'SELLER' ? '还价' : '出价'
    }
  },
  created() {
    this.init()
    // 轮询刷新：对方新发消息/新会话/未读角标自动出现，无需手动刷新页面
    this.pollTimer = setInterval(() => {
      if (auth.isLoggedIn) this.refresh()
    }, 5000)
  },
  beforeUnmount() {
    if (this.pollTimer) clearInterval(this.pollTimer)
  },
  methods: {
    /** 静默轮询：会话列表 + 当前会话聊天流 + 系统通知角标（不闪 loading、不打扰输入、防重入） */
    async refresh() {
      if (this.sending || this.refreshing) return
      this.refreshing = true
      try {
        await this.loadConversations(true)
        this.loadSystemNotifications(true)
        if (this.currentOtherId && !this.systemActive) {
          await this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
        }
      } finally {
        this.refreshing = false
      }
    },
    async init() {
      await this.loadConversations()
      // 初始化系统通知未读角标（只读不标记，避免误吞红点）
      this.loadSystemNotifications(true)
      // 支持从商品详情页"联系卖家"进入：?to={userId}&itemId={itemId}
      const to = this.$route.query.to
      if (!to) return
      const otherId = Number(to)
      // 详情页携带的商品上下文优先：与同一用户再次建立新交易时，
      // 不沿用会话列表的旧商品（否则会停留在上一笔交易的议价状态）
      const qItemId = this.$route.query.itemId ? Number(this.$route.query.itemId) : null
      const found = this.conversations.find((c) => String(c.otherId) === String(to))
      let conv
      if (found) {
        conv = { ...found, itemId: qItemId || found.itemId }
        if (this.$route.query.itemName) conv.itemName = this.$route.query.itemName
      } else {
        conv = {
          otherId,
          otherName: this.$route.query.name || '用户',
          itemId: qItemId,
          itemName: this.$route.query.itemName || ''
        }
      }
      this.systemActive = false
      this.currentOtherId = conv.otherId
      this.currentOther = conv
      // 重置议价输入与消息草稿，打开新会话
      this.initOffer = null
      this.priceInput = null
      this.draft = ''
      await this.loadChat(conv.otherId, conv.itemId)
    },
    /** 系统通知：onlyUnread=true 只查未读角标（不标记已读）；false 拉取完整列表并标记已读 */
    async loadSystemNotifications(onlyUnread) {
      this.loadingNoti = true
      try {
        const data = await getNotifications(auth.userId, {
          params: { markRead: !onlyUnread },
          silent: true
        })
        if (onlyUnread) {
          this.systemUnread = (data && data.unread) || 0
        } else {
          this.notifications = (data && data.list) || []
          this.systemUnread = (data && data.unread) || 0
        }
      } catch (e) {
        // 静默降级
      } finally {
        this.loadingNoti = false
      }
    },
    /** 打开系统通知面板（标记已读） */
    async openSystem() {
      this.systemActive = true
      this.currentOther = null
      this.currentOtherId = null
      await this.loadSystemNotifications(false)
    },
    /** @param silent 轮询静默模式：不显示加载遮罩，避免每 5 秒闪烁 */
    async loadConversations(silent) {
      if (!silent) this.loadingConvs = true
      try {
        const data = await getConversations({ silent: true })
        this.conversations = data || []
        // 会话列表返回后刷新未读总数（供导航栏使用，这里仅保留最新值）
        getUnreadCount({ silent: true })
          .then((d) => {
            this.unreadTotal = (d && d.unread) || 0
          })
          .catch(() => {})
      } catch (e) {
        if (!silent) this.conversations = []
      } finally {
        this.loadingConvs = false
      }
    },
    async openConversation(conv) {
      this.systemActive = false
      this.currentOtherId = conv.otherId
      this.currentOther = conv
      // 切换会话时重置议价输入与消息草稿
      this.initOffer = null
      this.priceInput = null
      this.draft = ''
      await this.loadChat(conv.otherId, conv.itemId)
      // 已读后刷新会话列表未读数
      this.loadConversations()
    },
    /** 加载混合聊天流（私信 + 议价）
     *  @param silent 轮询静默模式：不显示加载遮罩；仅在消息有变化时滚动到底部
     *  失败时保留旧数据（不清空聊天区/议价面板），由下次轮询自动恢复，避免"聊天框消失"
     */
    async loadChat(otherId, itemId, silent) {
      if (!silent) this.loadingMsgs = true
      const prevCount = this.messages.length
      const prevLast = this.messages.length ? this.messages[this.messages.length - 1].id : null
      try {
        const data = await getMessages(otherId, itemId)
        this.messages = (data && data.messages) || []
        this.bargain = (data && data.bargain) || null
        if (this.bargain && !this.priceInput) {
          this.priceInput = this.bargain.currentPrice
        }
        // 商品上下文以后端返回为准（详情页跳转的新会话也能正确展示议价面板）
        if (data && data.itemId && this.currentOther) {
          this.currentOther.itemId = data.itemId
          this.currentOther.itemName = data.itemName
          this.currentOther.itemPrice = data.itemPrice
          this.currentOther.itemStatus = data.itemStatus
        }
        // 消息有新增/变化才滚底；轮询中用户正在查看历史时保持不动
        const newLast = this.messages.length ? this.messages[this.messages.length - 1].id : null
        if (this.messages.length !== prevCount || newLast !== prevLast) {
          this.scrollBottom()
        }
      } catch (e) {
        // 保留旧数据：网络抖动/瞬时失败不清空聊天区，避免"聊天框消失"
      } finally {
        this.loadingMsgs = false
      }
    },
    // ---------- 私信 ----------
    async onSend() {
      const content = (this.draft || '').trim()
      if (!content) return
      if (!this.currentOtherId) return
      if (!this.isLoggedIn) return
      this.sending = true
      try {
        // 议价进行中：输入的内容优先作为议价留言（出价/还价随附），否则作为普通消息
        if (this.bargaining) {
          await this.sendBargainWithNote(content)
        } else {
          await sendMessage({
            receiverId: this.currentOtherId,
            content,
            itemId: this.currentOther && this.currentOther.itemId
          })
        }
        this.draft = ''
        await this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
        this.loadConversations()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    /** 快捷出价/还价：用输入框内容作为议价留言，按当前协商价出价/还价 */
    async quickOffer() {
      const content = (this.draft || '').trim()
      if (!content) return
      if (!this.bargaining) return
      this.sending = true
      try {
        await this.sendBargainWithNote(content)
        this.draft = ''
        await this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
        this.loadConversations()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    /** 以当前协商价为报价、输入框内容为留言，执行出价/还价 */
    async sendBargainWithNote(note) {
      const sid = this.bargain.sessionId
      const price = this.priceInput || this.bargain.currentPrice
      if (this.bargain.role === 'SELLER') {
        await counterPrice(sid, { price, content: note || `我的还价：¥${this.priceText(price)}` })
      } else {
        await offerPrice(sid, { price, content: note || `我的出价：¥${this.priceText(price)}` })
      }
    },
    // ---------- 议价 ----------
    async startBargain() {
      if (!this.initOffer || this.initOffer <= 0) {
        ElMessage.warning('请填写期望价格')
        return
      }
      this.sending = true
      try {
        const res = await createBargainSession({
          itemId: this.currentOther.itemId,
          offerPrice: this.initOffer
        })
        this.initOffer = null
        // 发起者必为买家，直接用返回会话视图驱动界面
        this.applyBargainView(res, 'BUYER')
        this.loadChat(this.currentOtherId, this.currentOther.itemId, true)
        this.loadConversations()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendPrice() {
      if (!this.priceInput || this.priceInput <= 0) {
        ElMessage.warning('请填写价格')
        return
      }
      const sid = this.bargain && this.bargain.sessionId
      if (!sid) {
        ElMessage.warning('议价会话不存在，请重新发起')
        return
      }
      this.sending = true
      try {
        const note = (this.draft || '').trim()
        const isSeller = this.bargain.role === 'SELLER'
        const res = isSeller
          ? await counterPrice(sid, {
              price: this.priceInput,
              content: note || `我的还价：¥${this.priceText(this.priceInput)}`
            })
          : await offerPrice(sid, {
              price: this.priceInput,
              content: note || `我的出价：¥${this.priceText(this.priceInput)}`
            })
        this.draft = ''
        // 用后端返回的会话视图直接刷新议价状态与消息（不依赖可能失败的重拉，杜绝"聊天框消失"）
        this.applyBargainView(res)
        // 静默后台补齐私信合并流
        this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
        this.loadConversations()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendAccept() {
      this.sending = true
      try {
        const note = (this.draft || '').trim()
        const res = await acceptBargain(this.bargain.sessionId, {
          content: note || '成交！'
        })
        this.draft = ''
        this.applyBargainView(res)
        this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    async sendReject() {
      this.sending = true
      try {
        const note = (this.draft || '').trim()
        const res = await rejectBargain(this.bargain.sessionId, {
          content: note || '算了，不议了'
        })
        this.draft = ''
        this.applyBargainView(res)
        this.loadChat(this.currentOtherId, this.currentOther && this.currentOther.itemId, true)
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.sending = false
      }
    },
    /**
     * 用后端返回的会话视图（BargainSessionView）直接刷新本地议价面板与消息流。
     * 不依赖可能失败的二次重拉，任何议价操作后聊天区/面板都立即可见。
     * @param view  { sessionId, status, currentPrice, messages:[BargainMessage] }
     * @param defaultRole 视图不含角色字段时使用（发起议价传 'BUYER'，其余保留当前）
     */
    applyBargainView(view, defaultRole) {
      if (!view || !view.sessionId) return
      const prevRole = this.bargain ? this.bargain.role : null
      this.bargain = {
        sessionId: view.sessionId,
        status: view.status,
        currentPrice: view.currentPrice,
        role: prevRole || defaultRole || 'BUYER'
      }
      // 合并议价消息：保留私信，议价消息以后端返回为准（去重防叠加）
      const chats = this.messages.filter((m) => m.type !== 'BARGAIN')
      const bms = (view.messages || []).map((bm) => ({
        id: 'b' + bm.id,
        type: 'BARGAIN',
        sender: bm.sender,
        role: bm.role,
        price: bm.price,
        content: bm.content,
        createdAt: bm.createdAt
      }))
      this.messages = [...chats, ...bms].sort((a, b) => {
        const t = String(a.createdAt).localeCompare(String(b.createdAt))
        if (t !== 0) return t
        return a.type === 'BARGAIN' ? -1 : 1 // 同一时刻议价消息在前
      })
      this.scrollBottom()
    },
    /** REJECTED 后重新发起：删除后端旧会话（避免轮询拉回旧状态），并清空本地议价态回到发起表单 */
    async resetBargain() {
      const itemId = this.currentOther && this.currentOther.itemId
      if (!itemId) return
      this.sending = true
      try {
        // 后端删除该商品上自己参与的旧会话，从源头回到“未议价”状态，
        // 否则 5s 轮询会把 REJECTED 旧会话拉回来，面板闪回“已结束”
        await resetBargainSession({ itemId })
        this.bargain = null
        this.initOffer = null
        this.priceInput = null
        this.draft = ''
        // 移除本地议价消息，避免“已结束”气泡残留
        this.messages = this.messages.filter((m) => m.type !== 'BARGAIN')
      } catch (e) {
        // 拦截器已提示；失败则保持原状
      } finally {
        this.sending = false
      }
    },
    /** AI 话术：取最近几条议价消息作为上下文，填入输入框（可编辑后发送） */
    async askAi() {
      const recent = this.messages.filter((m) => m.type === 'BARGAIN').slice(-4)
      const lines = recent.map((m) => {
        const who = m.sender === 'BUYER' ? '买家' : '卖家'
        const price = m.price !== null && m.price !== undefined ? `（¥${this.priceText(m.price)}）` : ''
        return `${who}${price}: ${m.content || ''}`
      })
      this.aiLoading = true
      try {
        const data = await aiReply(this.bargain.sessionId, { context: lines.join('\n') })
        this.draft = data.content || '不好意思，当前网络繁忙，请稍后再试。'
      } catch (e) {
        this.draft = 'AI 服务暂不可用，请手动输入您的想法。'
      } finally {
        this.aiLoading = false
      }
    },
    // ---------- 展示辅助 ----------
    /** 是否我方发出的消息：CHAT 看 ME，BARGAIN 看是否与我的角色一致 */
    isMine(m) {
      if (m.type === 'CHAT') return m.sender === 'ME'
      return !!this.bargain && m.sender === this.bargain.role
    },
    roleText(role) {
      return { OFFER: '出价', COUNTER: '还价', ACCEPT: '接受', REJECT: '拒绝' }[role] || role
    },
    scrollBottom() {
      this.$nextTick(() => {
        const el = this.$refs.msgBody
        if (el) el.scrollTop = el.scrollHeight
      })
    },
    goDetail(itemId) {
      if (!itemId) return
      this.$router.push(`/detail/${itemId}`)
    },
    shortTime(time) {
      if (!time) return ''
      const d = new Date(time)
      const now = new Date()
      const sameDay = d.toDateString() === now.toDateString()
      const pad = (n) => String(n).padStart(2, '0')
      if (sameDay) return `${pad(d.getHours())}:${pad(d.getMinutes())}`
      return `${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
    },
    priceText,
    formatTime
  }
}
</script>

<style scoped>
.msg-page {
  max-width: 1080px;
  /* 消息页占满视口（隐藏页脚）：导航栏 72px + 页面顶部留白 24px，聊天界面从导航栏下延伸到视口底部 */
  height: calc(100vh - 96px);
  display: flex;
  flex-direction: column;
  padding-bottom: 0;
}

.msg-layout {
  display: grid;
  grid-template-columns: 320px 1fr;
  /* 占满 .msg-page 剩余高度；min-height: 0 允许 flex 子项收缩，保证内部滚动生效 */
  flex: 1;
  min-height: 0;
  overflow: hidden;
  padding: 0;
}

/* ---------- 会话列表 ---------- */
.conv-list {
  border-right: 1px solid #eef1e7;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.conv-header {
  padding: 16px 18px;
  font-size: 17px;
  font-weight: 700;
  color: #333333;
  border-bottom: 1px solid #eef1e7;
}

.conv-body {
  flex: 1;
  overflow-y: auto;
  padding: 6px 0;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.conv-item:hover {
  background-color: #f7f9f3;
}

.conv-item.active {
  background-color: #eef5ee;
}

.conv-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: linear-gradient(135deg, #006f4f, #308a70);
  color: #ffffff;
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

/* 系统通知：置顶会话项 */
.system-item {
  border-bottom: 1px solid #eef1e7;
}

.system-avatar {
  background: linear-gradient(135deg, #e6901e, #f0b35e);
}

.conv-info {
  flex: 1;
  min-width: 0;
}

.conv-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-name {
  font-size: 14px;
  font-weight: 600;
  color: #333333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conv-time {
  font-size: 11px;
  color: #aaaaaa;
  flex-shrink: 0;
}

.conv-last {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 4px;
}

.conv-content {
  font-size: 13px;
  color: #999999;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
  min-width: 0;
}

.conv-badge {
  flex-shrink: 0;
}

/* ---------- 聊天窗口 ---------- */
.chat-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.chat-header {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 20px;
  font-size: 16px;
  font-weight: 700;
  color: #333333;
  border-bottom: 1px solid #eef1e7;
  background: #fbfcf8;
}

.header-item {
  font-size: 12px;
  font-weight: 400;
  color: #308a70;
  background: #e9f4ee;
  border-radius: 10px;
  padding: 2px 10px;
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  background: #fdfefb;
  /* 滚动容器：禁止子项被 flex 压缩，保证消息按自然高度排列、内容超高时可正常滚动翻页 */
  min-height: 0;
}

.chat-body > * {
  flex-shrink: 0;
}

/* 消息过多时底部留白，最后一条消息不贴底 */
.chat-body::after {
  content: '';
  flex-shrink: 0;
  height: 4px;
}

.msg-row {
  display: flex;
  flex-direction: column;
  max-width: 72%;
}

.msg-row.mine {
  align-self: flex-end;
  align-items: flex-end;
}

.msg-row.theirs {
  align-self: flex-start;
  align-items: flex-start;
}

.msg-bubble {
  padding: 9px 14px;
  border-radius: 10px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}

.msg-row.mine .msg-bubble {
  background: linear-gradient(135deg, #006f4f, #0a7d5c);
  color: #ffffff;
  border-top-right-radius: 2px;
}

.msg-row.theirs .msg-bubble {
  background: #eef2ea;
  color: #333333;
  border-top-left-radius: 2px;
}

.msg-time {
  font-size: 11px;
  color: #bbbbbb;
  margin-top: 4px;
}

/* 议价消息气泡 */
.bargain-bubble {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px;
  border-radius: 20px;
  color: #ffffff;
  font-size: 13px;
  font-weight: 600;
}

.bg-offer { background: #006f4f; }
.bg-counter { background: #308a70; }
.bg-accept { background: #009dab; }
.bg-reject { background: #b0b4a8; }

.bargain-price {
  font-size: 15px;
}

.bargain-text {
  margin-top: 6px;
  background: #ffffff !important;
  border: 1px solid #e6e8df;
  color: #333333 !important;
}

/* ---------- 系统通知卡片 ---------- */
.noti-body {
  gap: 10px;
}

.noti-body > * {
  flex-shrink: 0;
}

.noti-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  background: #ffffff;
  border: 1px solid #eef1e7;
  border-radius: 8px;
  cursor: pointer;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.noti-card:hover {
  border-color: #8cbbae;
  box-shadow: 0 2px 8px rgba(0, 111, 79, 0.08);
}

.noti-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #e6901e;
  flex-shrink: 0;
  margin-top: 6px;
}

.noti-dot.is-read {
  background: #d5e0d9;
}

.noti-info {
  flex: 1;
  min-width: 0;
}

.noti-content {
  font-size: 14px;
  color: #333333;
  line-height: 1.6;
  word-break: break-word;
}

.noti-time {
  font-size: 12px;
  color: #999999;
  margin-top: 4px;
}

.noti-go {
  font-size: 13px;
  color: #009dab;
  flex-shrink: 0;
  margin-top: 2px;
}

/* ---------- 议价面板 ---------- */
.bargain-panel {
  border-top: 1px solid #eef1e7;
  background: #fbfcf8;
  padding: 12px 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.bp-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.bp-title {
  font-size: 14px;
  font-weight: 600;
  color: #333333;
}

.bp-tag-price {
  font-size: 13px;
  color: #e6901e;
  font-weight: 600;
}

.bp-label {
  font-size: 13px;
  color: #666666;
  flex-shrink: 0;
}

.bp-input {
  width: 160px;
}

/* 议价面板提示：留言统一走下方聊天输入框，避免功能重叠 */
.bp-hint {
  font-size: 12px;
  color: #9aa79f;
}

.bp-btns {
  gap: 8px;
}

.bp-ai {
  margin-left: auto;
}

.bp-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 6px;
  font-size: 13px;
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

/* ---------- 输入区 ---------- */
.chat-input {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  padding: 14px 18px;
  border-top: 1px solid #eef1e7;
  background: #fbfcf8;
}

.chat-input .el-textarea {
  flex: 1;
}

/* 输入框操作按钮：议价进行中额外显示"出价/还价"快捷按钮 */
.chat-input-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.chat-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: #999999;
}

.chat-empty p {
  margin: 0;
  font-size: 14px;
}
</style>
