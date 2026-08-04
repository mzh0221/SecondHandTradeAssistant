package com.trade.service;

import com.trade.dto.BargainBrief;
import com.trade.dto.ChatMessage;
import com.trade.dto.ChatView;
import com.trade.dto.Conversation;
import com.trade.entity.BargainMessage;
import com.trade.entity.BargainSession;
import com.trade.entity.Item;
import com.trade.entity.Message;
import com.trade.entity.User;
import com.trade.mapper.BargainMessageMapper;
import com.trade.mapper.BargainSessionMapper;
import com.trade.mapper.ItemMapper;
import com.trade.mapper.MessageMapper;
import com.trade.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内信服务：用户间私信（买家/卖家在详情页“联系卖家”或消息页发起）。
 * 会话列表在 Java 侧聚合：取该用户全部相关消息（按时间倒序），按对方分组，
 * 每组第一条（最新）作为会话摘要，累计未读数。
 * <p>
 * 自议价并入联系商家后，本服务同时承担“混合聊天流”：私信与议价消息合并展示，
 * 议价状态摘要（BargainBrief）供聊天窗底部议价面板使用。
 */
@Service
public class MessageService {

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final ItemMapper itemMapper;
    private final BargainSessionMapper bargainSessionMapper;
    private final BargainMessageMapper bargainMessageMapper;

    public MessageService(MessageMapper messageMapper,
                          UserMapper userMapper,
                          ItemMapper itemMapper,
                          BargainSessionMapper bargainSessionMapper,
                          BargainMessageMapper bargainMessageMapper) {
        this.messageMapper = messageMapper;
        this.userMapper = userMapper;
        this.itemMapper = itemMapper;
        this.bargainSessionMapper = bargainSessionMapper;
        this.bargainMessageMapper = bargainMessageMapper;
    }

    /**
     * 发送消息。
     *
     * @param senderId   发送方（当前登录用户）
     * @param receiverId 接收方
     * @param content    内容（非空）
     * @param itemId     关联商品（可空）
     * @return 完整消息（含 id/createdAt）
     */
    public Message send(Long senderId, Long receiverId, String content, Long itemId) {
        if (senderId == null || receiverId == null) {
            throw new IllegalArgumentException("发送方/接收方不能为空");
        }
        if (senderId.equals(receiverId)) {
            throw new IllegalArgumentException("不能给自己发消息");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        User receiver = userMapper.findById(receiverId);
        if (receiver == null) {
            throw new IllegalArgumentException("接收方用户不存在");
        }
        if (content.length() > 500) {
            content = content.substring(0, 500);
        }
        Message message = new Message();
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(content.trim());
        message.setItemId(itemId);
        message.setIsRead(false);
        messageMapper.insert(message);
        return message;
    }

    /**
     * 会话列表（按最后消息时间倒序）。
     * 每组会话取最近一条带 itemId 的消息，附带商品上下文（消息页议价面板用）。
     */
    public List<Conversation> conversations(Long userId) {
        List<Message> related = messageMapper.findRelated(userId);
        // 保持倒序遍历，LinkedHashMap 保证会话按最新消息时间排序
        Map<Long, Conversation> map = new LinkedHashMap<>();
        for (Message m : related) {
            Long otherId = m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId();
            Conversation conv = map.get(otherId);
            if (conv == null) {
                User other = userMapper.findById(otherId);
                if (other == null) {
                    continue; // 对方已被删除（理论上外键级联已清理消息，兜底跳过）
                }
                conv = new Conversation();
                conv.setOtherId(otherId);
                conv.setOtherName(other.getName());
                conv.setLastContent(m.getContent());
                conv.setLastTime(m.getCreatedAt());
                conv.setUnread(0);
                map.put(otherId, conv);
            }
            // 记录会话关联商品：取最近一条带 itemId 的消息（倒序遍历中先遇到的即最新）
            if (conv.getItemId() == null && m.getItemId() != null) {
                Item item = itemMapper.findById(m.getItemId());
                if (item != null) {
                    conv.setItemId(item.getId());
                    conv.setItemName(item.getName());
                    conv.setItemPrice(item.getPrice());
                    conv.setItemStatus(item.getStatus());
                }
            }
            if (Boolean.FALSE.equals(m.getIsRead()) && m.getReceiverId().equals(userId)) {
                conv.setUnread(conv.getUnread() + 1);
            }
        }
        return new ArrayList<>(map.values());
    }

    /**
     * 与某人的消息列表（自动把对方发来的未读标记为已读）。
     */
    public List<Message> messages(Long userId, Long otherId) {
        if (otherId == null) {
            throw new IllegalArgumentException("缺少对方用户ID");
        }
        messageMapper.markRead(userId, otherId);
        return messageMapper.findBetween(userId, otherId);
    }

    /**
     * 混合聊天视图：私信 + 议价消息合并为统一时间轴，附议价面板状态。
     *
     * @param userId  当前登录用户
     * @param otherId 聊天对象
     * @param itemId  关联商品（来自详情页“联系卖家”，可空）
     */
    public ChatView chatWith(Long userId, Long otherId, Long itemId) {
        List<ChatMessage> merged = new ArrayList<>();
        // 1) 私信：统一为 CHAT 消息
        List<Message> chats = messages(userId, otherId);
        for (Message m : chats) {
            ChatMessage cm = new ChatMessage();
            cm.setId(m.getId());
            cm.setType("CHAT");
            cm.setSender(m.getSenderId().equals(userId) ? "ME" : "OTHER");
            cm.setContent(m.getContent());
            cm.setCreatedAt(m.getCreatedAt());
            merged.add(cm);
        }
        // 2) 议价：该商品上与双方相关的会话（买家=自己发起的，卖家=自己商品被发起的）
        BargainBrief brief = null;
        Item item = null;
        if (itemId != null) {
            item = itemMapper.findById(itemId);
            BargainSession session = bargainSessionMapper.findLatestByItemAndParty(itemId, userId);
            if (session != null) {
                for (BargainMessage bm : bargainMessageMapper.findBySessionId(session.getId())) {
                    ChatMessage cm = new ChatMessage();
                    cm.setId(bm.getId());
                    cm.setType("BARGAIN");
                    cm.setSender(bm.getSender());
                    cm.setRole(bm.getRole());
                    cm.setPrice(bm.getPrice());
                    cm.setContent(bm.getContent());
                    cm.setCreatedAt(bm.getCreatedAt());
                    merged.add(cm);
                }
                brief = new BargainBrief();
                brief.setSessionId(session.getId());
                brief.setStatus(session.getStatus());
                brief.setCurrentPrice(session.getCurrentPrice());
                // 角色由后端判定：当前用户是商品卖家 -> SELLER，否则 BUYER
                brief.setRole(item != null && userId.equals(item.getSellerId()) ? "SELLER" : "BUYER");
            }
        }
        // 3) 合并排序（时间升序，同一时刻议价消息在前，语义更清晰）
        merged.sort(Comparator.comparing(ChatMessage::getCreatedAt)
                .thenComparing(m -> "BARGAIN".equals(m.getType()) ? 0 : 1));
        ChatView view = new ChatView();
        view.setMessages(merged);
        view.setBargain(brief);
        // 4) 商品上下文（供前端议价面板展示，即使从消息列表进入新会话也能正确显示）
        if (item != null) {
            view.setItemId(item.getId());
            view.setItemName(item.getName());
            view.setItemPrice(item.getPrice());
            view.setItemStatus(item.getStatus());
        }
        return view;
    }

    /** 未读总数（导航栏红点） */
    public long unreadCount(Long userId) {
        return messageMapper.countUnread(userId);
    }
}
