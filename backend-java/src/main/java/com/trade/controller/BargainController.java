package com.trade.controller;

import com.trade.dto.AcceptRequest;
import com.trade.dto.AiReplyRequest;
import com.trade.dto.BargainSessionView;
import com.trade.dto.OfferRequest;
import com.trade.dto.RejectRequest;
import com.trade.dto.Result;
import com.trade.dto.SessionCreateRequest;
import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.exception.ForbiddenException;
import com.trade.exception.UnauthorizedException;
import com.trade.mapper.ItemMapper;
import com.trade.service.AuthService;
import com.trade.service.BargainStateMachine;
import com.trade.util.AuthTokenUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 议价接口：发起议价 / 查询会话 / 出价 / 还价 / 接受 / 拒绝 / AI 话术。
 * 状态机逻辑全部收敛在 BargainStateMachine（状态模式）。
 * <p>
 * 安全约定：所有接口要求登录；买家侧操作（创建/出价/接受/AI 话术）校验
 * Token 与会话买家一致，防止越权操控他人议价。
 */
@RestController
@RequestMapping("/api/bargain")
public class BargainController {

    private final BargainStateMachine stateMachine;
    private final AuthService authService;
    private final ItemMapper itemMapper;

    public BargainController(BargainStateMachine stateMachine, AuthService authService, ItemMapper itemMapper) {
        this.stateMachine = stateMachine;
        this.authService = authService;
        this.itemMapper = itemMapper;
    }

    /**
     * 2.1 发起议价（买家出价创建会话）。
     */
    @PostMapping("/sessions")
    public Result<BargainSessionView> createSession(@RequestBody SessionCreateRequest req,
                                                    @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        if (req.getBuyerId() == null || !user.getId().equals(req.getBuyerId())) {
            throw new ForbiddenException("无权以他人身份发起议价");
        }
        return Result.ok(stateMachine.createSession(req.getItemId(), req.getBuyerId(), req.getOfferPrice()));
    }

    /**
     * 2.2 查询会话（含消息列表）：仅买家本人可查看。
     */
    @GetMapping("/sessions/{sessionId}")
    public Result<BargainSessionView> getSession(@PathVariable Long sessionId,
                                                 @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(requireBuyerSession(sessionId, user));
    }

    /**
     * 2.3 买家出价。
     */
    @PostMapping("/sessions/{sessionId}/offer")
    public Result<BargainSessionView> offer(@PathVariable Long sessionId,
                                            @RequestBody OfferRequest req,
                                            @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        requireBuyerSession(sessionId, user);
        return Result.ok(stateMachine.offer(sessionId, req.getPrice(), req.getContent()));
    }

    /**
     * 2.4 卖家还价（卖家身份校验：商品绑定账号时仅卖家本人可还价；
     * 种子数据 seller_id 为空时保持演示可模拟，仅要求登录）。
     */
    @PostMapping("/sessions/{sessionId}/counter")
    public Result<BargainSessionView> counter(@PathVariable Long sessionId,
                                              @RequestBody OfferRequest req,
                                              @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        requireSeller(sessionId, user);
        return Result.ok(stateMachine.counter(sessionId, req.getPrice(), req.getContent()));
    }

    /**
     * 2.5 买家接受（成交确认）：status -> ACCEPTED，item.status -> SOLD。
     */
    @PostMapping("/sessions/{sessionId}/accept")
    public Result<BargainSessionView> accept(@PathVariable Long sessionId,
                                             @RequestBody AcceptRequest req,
                                             @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        requireBuyerSession(sessionId, user);
        return Result.ok(stateMachine.accept(sessionId, req.getContent()));
    }

    /**
     * 2.6 拒绝（结束议价）：status -> REJECTED。买家/卖家均可结束，买家侧校验归属。
     */
    @PostMapping("/sessions/{sessionId}/reject")
    public Result<BargainSessionView> reject(@PathVariable Long sessionId,
                                             @RequestBody RejectRequest req,
                                             @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        if ("BUYER".equalsIgnoreCase(req.getBy())) {
            requireBuyerSession(sessionId, user);
        } else if ("SELLER".equalsIgnoreCase(req.getBy())) {
            requireSeller(sessionId, user);
        }
        return Result.ok(stateMachine.reject(sessionId, req.getBy(), req.getContent()));
    }

    /**
     * 2.7 AI 议价话术（调用 Python 服务，不可用时返回降级话术）。买家侧校验归属。
     */
    @PostMapping("/sessions/{sessionId}/ai-reply")
    public Result<Map<String, String>> aiReply(@PathVariable Long sessionId,
                                               @RequestBody AiReplyRequest req,
                                               @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        if ("BUYER".equalsIgnoreCase(req.getSender())) {
            requireBuyerSession(sessionId, user);
        }
        String content = stateMachine.aiReply(sessionId, req.getSender(), req.getContext());
        return Result.ok(Map.of("content", content));
    }

    /** 登录校验：未登录抛 401 */
    private User requireLogin(String auth) {
        User user = authService.getUserByToken(AuthTokenUtil.extract(auth));
        if (user == null) {
            throw new UnauthorizedException("请先登录");
        }
        return user;
    }

    /** 会话归属校验：仅买家本人可操作 */
    private BargainSessionView requireBuyerSession(Long sessionId, User user) {
        BargainSessionView view = stateMachine.getSession(sessionId);
        if (!user.getId().equals(view.getBuyerId())) {
            throw new ForbiddenException("无权操作该议价会话");
        }
        return view;
    }

    /**
     * 卖家身份校验：商品绑定账号（seller_id 非空）时，仅卖家本人可还价/拒绝；
     * 种子数据 seller_id 为空时保持演示可模拟（仅要求登录）。
     */
    private void requireSeller(Long sessionId, User user) {
        BargainSessionView view = stateMachine.getSession(sessionId);
        Item item = itemMapper.findById(view.getItemId());
        if (item == null) {
            throw new IllegalArgumentException("商品不存在: id=" + view.getItemId());
        }
        if (item.getSellerId() != null && !item.getSellerId().equals(user.getId())) {
            throw new ForbiddenException("仅卖家本人可进行该操作");
        }
    }
}
