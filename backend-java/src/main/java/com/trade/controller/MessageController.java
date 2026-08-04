package com.trade.controller;

import com.trade.dto.ChatView;
import com.trade.dto.Conversation;
import com.trade.dto.Result;
import com.trade.dto.SendMessageRequest;
import com.trade.entity.Message;
import com.trade.entity.User;
import com.trade.exception.UnauthorizedException;
import com.trade.service.AuthService;
import com.trade.service.MessageService;
import com.trade.util.AuthTokenUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 站内信接口：发送消息 / 会话列表 / 与某人的混合聊天（私信+议价） / 未读数。
 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;
    private final AuthService authService;

    public MessageController(MessageService messageService, AuthService authService) {
        this.messageService = messageService;
        this.authService = authService;
    }

    /** 当前登录用户 */
    private User requireLogin(String auth) {
        User user = authService.getUserByToken(AuthTokenUtil.extract(auth));
        if (user == null) {
            throw new UnauthorizedException("请先登录");
        }
        return user;
    }

    /** 发送消息（发送方为当前登录用户） */
    @PostMapping
    public Result<Message> send(@RequestBody SendMessageRequest req,
                                @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(messageService.send(user.getId(), req.getReceiverId(), req.getContent(), req.getItemId()));
    }

    /** 会话列表 */
    @GetMapping("/conversations")
    public Result<List<Conversation>> conversations(@RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(messageService.conversations(user.getId()));
    }

    /**
     * 与某人的混合聊天视图（自动把对方发来的私信标记为已读）。
     * Query 参数 itemId（可选）：来自详情页“联系卖家”，用于合并该商品的议价消息与议价面板状态。
     * 返回 { messages: [统一聊天流], bargain: { sessionId, status, currentPrice, role } }。
     */
    @GetMapping("/with/{userId}")
    public Result<ChatView> messages(@PathVariable Long userId,
                                     @RequestParam(required = false) Long itemId,
                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(messageService.chatWith(user.getId(), userId, itemId));
    }

    /** 未读总数（导航栏红点） */
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount(@RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(Map.of("unread", messageService.unreadCount(user.getId())));
    }
}
