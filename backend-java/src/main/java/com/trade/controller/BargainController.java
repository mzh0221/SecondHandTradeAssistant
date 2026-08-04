package com.trade.controller;

import com.trade.dto.AcceptRequest;
import com.trade.dto.AiReplyRequest;
import com.trade.dto.BargainSessionView;
import com.trade.dto.OfferRequest;
import com.trade.dto.RejectRequest;
import com.trade.dto.ResetRequest;
import com.trade.dto.Result;
import com.trade.dto.SessionCreateRequest;
import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.exception.ForbiddenException;
import com.trade.exception.UnauthorizedException;
import com.trade.mapper.BargainSessionMapper;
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
 * 议价接口：发起议价 / 查询会话 / 出价 / 还价 / 接受 / 拒绝 / AI 话术 / 重新议价。
 * 状态机逻辑全部收敛在 BargainStateMachine（状态模式）。
 * <p>
 * 安全约定：所有接口要求登录；买家侧操作（创建/出价/AI 话术）校验
 * Token 与会话买家一致，防止越权操控他人议价；接受（成交）仅卖家本人可操作。
 */
@RestController
@RequestMapping("/api/bargain")
public class BargainController {

    private final BargainStateMachine stateMachine;
    private final AuthService authService;
    private final ItemMapper itemMapper;
    private final BargainSessionMapper bargainSessionMapper;

    public BargainController(BargainStateMachine stateMachine, AuthService authService,
                             ItemMapper itemMapper, BargainSessionMapper bargainSessionMapper) {
        this.stateMachine = stateMachine;
        this.authService = authService;
        this.itemMapper = itemMapper;
        this.bargainSessionMapper = bargainSessionMapper;
    }

    /**
     * 2.1 发起议价（买家出价创建会话）。
     * 买家身份取当前登录用户，前端无需再传 buyerId。
     */
    @PostMapping("/sessions")
    public Result<BargainSessionView> createSession(@RequestBody SessionCreateRequest req,
                                                    @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        return Result.ok(stateMachine.createSession(req.getItemId(), user.getId(), req.getOfferPrice()));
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
     * 2.5 卖家接受（成交确认）：status -> ACCEPTED，item.status -> SOLD。
     * 仅卖家本人可接受；买家无权对自己的议价直接成交。
     */
    @PostMapping("/sessions/{sessionId}/accept")
    public Result<BargainSessionView> accept(@PathVariable Long sessionId,
                                             @RequestBody AcceptRequest req,
                                             @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        requireSeller(sessionId, user);
        return Result.ok(stateMachine.accept(sessionId, req.getContent()));
    }

    /**
     * 2.6 拒绝（结束议价）：status -> REJECTED。买家/卖家均可结束。
     * 拒绝方由后端按登录用户与商品归属自动判定，前端无需再传 by。
     */
    @PostMapping("/sessions/{sessionId}/reject")
    public Result<BargainSessionView> reject(@PathVariable Long sessionId,
                                             @RequestBody RejectRequest req,
                                             @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        String by = req.getBy();
        if (by == null || by.isBlank()) {
            by = resolveRole(sessionId, user);
        }
        if ("BUYER".equalsIgnoreCase(by)) {
            requireBuyerSession(sessionId, user);
        } else if ("SELLER".equalsIgnoreCase(by)) {
            requireSeller(sessionId, user);
        }
        return Result.ok(stateMachine.reject(sessionId, by, req.getContent()));
    }

    /**
     * 2.8 重新议价：删除该商品上与当前用户相关的全部旧会话（含 REJECTED/ACCEPTED），
     * 使商品回到“未议价”状态。用于 REJECTED 后点“重新议价”的场景：
     * 若只清前端状态而后端旧会话仍在，轮询会拉回旧会话导致界面闪回，故在此一并删除。
     * 安全：仅删除当前登录用户参与（买家发起或卖家商品）的会话，不影响其他买家。
     */
    @PostMapping("/sessions/reset")
    public Result<BargainSessionView> reset(@RequestBody ResetRequest req,
                                            @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        Long itemId = req.getItemId();
        Item item = itemMapper.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("商品不存在: id=" + itemId);
        }
        bargainSessionMapper.deleteByItemAndParty(itemId, user.getId());
        return Result.ok(null);
    }

    /**
     * 2.7 AI 议价话术（调用 Python 服务，不可用时返回降级话术）。
     * 说话方由后端按登录用户与商品归属自动判定，前端无需再传 sender。
     */
    @PostMapping("/sessions/{sessionId}/ai-reply")
    public Result<Map<String, String>> aiReply(@PathVariable Long sessionId,
                                               @RequestBody AiReplyRequest req,
                                               @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = requireLogin(auth);
        String sender = req.getSender();
        if (sender == null || sender.isBlank()) {
            sender = resolveRole(sessionId, user);
        }
        if ("BUYER".equalsIgnoreCase(sender)) {
            requireBuyerSession(sessionId, user);
        }
        String content = stateMachine.aiReply(sessionId, sender, req.getContext());
        return Result.ok(Map.of("content", content));
    }

    /**
     * 角色自动判定：当前登录用户是该商品卖家（seller_id 匹配）-> SELLER，否则 BUYER。
     * 替代前端“当前角色”手动选择。
     */
    private String resolveRole(Long sessionId, User user) {
        BargainSessionView view = stateMachine.getSession(sessionId);
        Item item = itemMapper.findById(view.getItemId());
        if (item != null && item.getSellerId() != null && item.getSellerId().equals(user.getId())) {
            return "SELLER";
        }
        return "BUYER";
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
     * 卖家身份校验：商品绑定账号（seller_id 非空）时，仅卖家本人可还价/接受/拒绝；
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
