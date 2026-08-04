package com.trade.service;

import com.trade.config.PythonAIClient;
import com.trade.dto.BargainSessionView;
import com.trade.entity.BargainMessage;
import com.trade.entity.BargainSession;
import com.trade.entity.Item;
import com.trade.mapper.BargainMessageMapper;
import com.trade.mapper.BargainSessionMapper;
import com.trade.mapper.ItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 议价状态机服务：买家出价 -> 卖家还价 -> 成交确认。
 * <p>
 * 采用状态模式（State Pattern）：
 * - 状态接口 {@link BargainState}，三种实现 {@link NegotiatingState} / {@link AcceptedState} / {@link RejectedState}；
 * - 每次操作先取出会话当前状态，调用状态对象的方法完成"合法校验 + 状态迁移"，
 *   非法操作（终态后再议价）由状态对象抛出异常。
 * <p>
 * 状态流转：NEGOTIATING --accept--> ACCEPTED（同时商品置为 SOLD）
 *                   NEGOTIATING --reject--> REJECTED
 */
@Service
public class BargainStateMachine {

    /** 会话状态常量 */
    public static final String STATUS_NEGOTIATING = "NEGOTIATING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_REJECTED = "REJECTED";

    /** 商品状态常量 */
    public static final String ITEM_ON_SALE = "ON_SALE";
    public static final String ITEM_SOLD = "SOLD";

    private final BargainSessionMapper sessionMapper;
    private final BargainMessageMapper messageMapper;
    private final ItemMapper itemMapper;
    private final PythonAIClient pythonAIClient;

    public BargainStateMachine(BargainSessionMapper sessionMapper,
                               BargainMessageMapper messageMapper,
                               ItemMapper itemMapper,
                               PythonAIClient pythonAIClient) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.itemMapper = itemMapper;
        this.pythonAIClient = pythonAIClient;
    }

    /**
     * 发起议价：校验商品在售、买家未对该商品重复议价、出价不高于标价，
     * 创建 NEGOTIATING 会话并落首条 OFFER 消息。
     */
    @Transactional
    public BargainSessionView createSession(Long itemId, Long buyerId, BigDecimal offerPrice) {
        if (buyerId == null) {
            throw new IllegalArgumentException("买家ID(buyerId)不能为空");
        }
        if (offerPrice == null || offerPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("出价(offerPrice)必须大于 0");
        }
        Item item = itemMapper.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("商品不存在: id=" + itemId);
        }
        if (!ITEM_ON_SALE.equals(item.getStatus())) {
            throw new IllegalArgumentException("商品不在售，无法发起议价");
        }
        if (offerPrice.compareTo(item.getPrice()) > 0) {
            throw new IllegalArgumentException("出价不能高于商品标价 " + item.getPrice() + " 元");
        }
        if (sessionMapper.countActiveByItemAndBuyer(itemId, buyerId) > 0) {
            throw new IllegalArgumentException("你已对该商品发起过议价，请勿重复发起");
        }
        BargainSession session = new BargainSession();
        session.setItemId(itemId);
        session.setBuyerId(buyerId);
        session.setSellerName(item.getSeller());
        session.setItemName(item.getName());
        session.setCurrentPrice(offerPrice);
        session.setStatus(STATUS_NEGOTIATING);
        sessionMapper.insert(session);

        // 首条消息：买家出价
        BargainMessage first = new BargainMessage();
        first.setSessionId(session.getId());
        first.setSender("BUYER");
        first.setRole("OFFER");
        first.setPrice(offerPrice);
        first.setContent("买家出价 " + offerPrice + " 元");
        messageMapper.insert(first);

        return getSession(session.getId());
    }

    /**
     * 查询会话（含消息列表）。
     */
    public BargainSessionView getSession(Long sessionId) {
        BargainSession session = mustGetSession(sessionId);
        List<BargainMessage> messages = messageMapper.findBySessionId(sessionId);
        return toView(session, messages);
    }

    /**
     * 买家出价：校验状态机允许且不高于标价 -> 更新当前价 -> 落 OFFER 消息。
     */
    @Transactional
    public BargainSessionView offer(Long sessionId, BigDecimal price, String content) {
        BargainSession session = mustGetSession(sessionId);
        // 状态校验：非议价中会抛出异常
        stateOf(session.getStatus()).offer();
        checkPriceWithinTag(price, session.getItemId());
        sessionMapper.updatePrice(sessionId, price);
        saveMessage(sessionId, "BUYER", "OFFER", price, content);
        return getSession(sessionId);
    }

    /**
     * 卖家还价：校验状态机允许，价格不高于标价且不低于当前协商价
     * （卖家不应把价格越还越低）-> 更新当前价 -> 落 COUNTER 消息。
     */
    @Transactional
    public BargainSessionView counter(Long sessionId, BigDecimal price, String content) {
        BargainSession session = mustGetSession(sessionId);
        stateOf(session.getStatus()).counter();
        checkPriceWithinTag(price, session.getItemId());
        if (price.compareTo(session.getCurrentPrice()) < 0) {
            throw new IllegalArgumentException("还价不能低于当前协商价 " + session.getCurrentPrice() + " 元");
        }
        sessionMapper.updatePrice(sessionId, price);
        saveMessage(sessionId, "SELLER", "COUNTER", price, content);
        return getSession(sessionId);
    }

    /**
     * 卖家接受（成交确认）：状态 NEGOTIATING -> ACCEPTED，商品状态 -> SOLD。
     * <p>
     * 接受方仅限卖家本人（身份校验在 Controller 完成）：买家发起议价后不能自成交，
     * 由卖家确认成交。并发防护：商品置 SOLD 使用条件更新（仅 ON_SALE 时生效），
     * 若商品已被其他买家成交（影响行数 0），本次接受失败并回滚，
     * 从数据库层面杜绝"一物多卖"。
     */
    @Transactional
    public BargainSessionView accept(Long sessionId, String content) {
        BargainSession session = mustGetSession(sessionId);
        // 状态校验 + 迁移
        stateOf(session.getStatus()).accept();
        int rows = itemMapper.updateStatusIfOnSale(session.getItemId(), ITEM_SOLD);
        if (rows == 0) {
            throw new IllegalArgumentException("商品已被其他买家成交或已下架，无法接受");
        }
        sessionMapper.updateStatus(sessionId, STATUS_ACCEPTED);
        saveMessage(sessionId, "SELLER", "ACCEPT", null, content != null ? content : "成交！");
        return getSession(sessionId);
    }

    /**
     * 拒绝（结束议价）：状态 NEGOTIATING -> REJECTED，落 REJECT 消息。
     *
     * @param by 拒绝方：BUYER / SELLER
     */
    @Transactional
    public BargainSessionView reject(Long sessionId, String by, String content) {
        BargainSession session = mustGetSession(sessionId);
        stateOf(session.getStatus()).reject();
        String sender = "SELLER".equalsIgnoreCase(by) ? "SELLER" : "BUYER";
        sessionMapper.updateStatus(sessionId, STATUS_REJECTED);
        saveMessage(sessionId, sender, "REJECT", null, content);
        return getSession(sessionId);
    }

    /**
     * AI 议价话术：调用 Python 服务 /generate；服务不可用时返回降级话术。
     */
    public String aiReply(Long sessionId, String sender, String context) {
        mustGetSession(sessionId);
        String reply = pythonAIClient.generate(sender, context);
        if (reply == null || reply.isBlank()) {
            // 降级话术（Python 服务不可用或未配置 LLM）
            if ("SELLER".equalsIgnoreCase(sender)) {
                reply = "这个价格已经很实惠啦，可以再送个小礼物～";
            } else {
                reply = "我再考虑一下，能不能再便宜一点？";
            }
        }
        return reply;
    }

    // ---------- 私有工具方法 ----------

    /** 按状态码映射状态对象 */
    private BargainState stateOf(String code) {
        if (STATUS_ACCEPTED.equals(code)) {
            return new AcceptedState();
        }
        if (STATUS_REJECTED.equals(code)) {
            return new RejectedState();
        }
        return new NegotiatingState();
    }

    /** 查询会话，不存在则抛异常 */
    private BargainSession mustGetSession(Long sessionId) {
        BargainSession session = sessionMapper.findById(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("议价会话不存在: sessionId=" + sessionId);
        }
        return session;
    }

    /** 校验报价合法且不高于商品标价 */
    private void checkPriceWithinTag(BigDecimal price, Long itemId) {
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("报价必须大于 0");
        }
        Item item = itemMapper.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("商品不存在: id=" + itemId);
        }
        if (price.compareTo(item.getPrice()) > 0) {
            throw new IllegalArgumentException("报价不能高于商品标价 " + item.getPrice() + " 元");
        }
    }

    /** 落一条议价消息 */
    private void saveMessage(Long sessionId, String sender, String role,
                             BigDecimal price, String content) {
        BargainMessage msg = new BargainMessage();
        msg.setSessionId(sessionId);
        msg.setSender(sender);
        msg.setRole(role);
        msg.setPrice(price);
        msg.setContent(content);
        messageMapper.insert(msg);
    }

    /** 组装会话视图 */
    private BargainSessionView toView(BargainSession session, List<BargainMessage> messages) {
        BargainSessionView view = new BargainSessionView();
        view.setSessionId(session.getId());
        view.setItemId(session.getItemId());
        view.setBuyerId(session.getBuyerId());
        view.setSellerName(session.getSellerName());
        view.setItemName(session.getItemName());
        view.setCurrentPrice(session.getCurrentPrice());
        view.setStatus(session.getStatus());
        view.setMessages(messages);
        return view;
    }
}
