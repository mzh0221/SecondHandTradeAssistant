package com.trade.controller;

import com.trade.dto.Notification;
import com.trade.dto.Recommendation;
import com.trade.dto.Result;
import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.exception.ForbiddenException;
import com.trade.exception.UnauthorizedException;
import com.trade.mapper.BargainSessionMapper;
import com.trade.mapper.ItemMapper;
import com.trade.service.AuthService;
import com.trade.service.UserBehaviorService;
import com.trade.util.AuthTokenUtil;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户行为接口：收藏/取消收藏、收藏列表、浏览记录、主动推送、推送消息（红点）。
 * <p>
 * 安全约定：所有接口要求登录，且必须操作"当前登录用户"自己的数据——
 * 请求头携带 {@code Authorization: Bearer {token}}，路径中的 userId 必须与 Token 对应用户一致，
 * 否则返回 401/403，防止越权读取或篡改他人收藏/浏览记录。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserBehaviorService userBehaviorService;
    private final AuthService authService;
    private final ItemMapper itemMapper;
    private final BargainSessionMapper bargainSessionMapper;

    public UserController(UserBehaviorService userBehaviorService, AuthService authService,
                          ItemMapper itemMapper, BargainSessionMapper bargainSessionMapper) {
        this.userBehaviorService = userBehaviorService;
        this.authService = authService;
        this.itemMapper = itemMapper;
        this.bargainSessionMapper = bargainSessionMapper;
    }

    /**
     * 3.1 收藏 / 取消收藏（再次调用同一商品则取消）。
     */
    @PostMapping("/{userId}/favorites")
    public Result<Map<String, Boolean>> toggleFavorite(@PathVariable Long userId,
                                                       @RequestBody Map<String, Long> body,
                                                       @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        Long itemId = body == null ? null : body.get("itemId");
        boolean favorited = userBehaviorService.toggleFavorite(userId, itemId);
        return Result.ok(Map.of("favorited", favorited));
    }

    /**
     * 3.2 收藏列表。
     */
    @GetMapping("/{userId}/favorites")
    public Result<Map<String, List<Item>>> favorites(@PathVariable Long userId,
                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        List<Item> list = userBehaviorService.favorites(userId);
        return Result.ok(Map.of("list", list));
    }

    /**
     * 3.3 记录浏览。
     */
    @PostMapping("/{userId}/browse")
    public Result<Map<String, Boolean>> recordBrowse(@PathVariable Long userId,
                                                     @RequestBody Map<String, Long> body,
                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        Long itemId = body == null ? null : body.get("itemId");
        userBehaviorService.recordBrowse(userId, itemId);
        return Result.ok(Map.of("ok", true));
    }

    /**
     * 3.4 浏览记录。
     */
    @GetMapping("/{userId}/browse")
    public Result<Map<String, List<Item>>> browse(@PathVariable Long userId,
                                                  @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        List<Item> list = userBehaviorService.browse(userId);
        return Result.ok(Map.of("list", list));
    }

    /**
     * 3.5 主动推送（长期记忆：收藏/浏览类别的同类新上架）。
     */
    @GetMapping("/{userId}/recommendations")
    public Result<Map<String, List<Recommendation>>> recommendations(@PathVariable Long userId,
                                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        List<Recommendation> list = userBehaviorService.recommendations(userId);
        return Result.ok(Map.of("list", list));
    }

    /**
     * 3.6 推送消息（红点）：返回 { list, unread }。
     * Query 参数 markRead：默认 true（查看后标记已读）；导航栏未读统计传 false 只读不标记。
     */
    @GetMapping("/{userId}/notifications")
    public Result<Map<String, Object>> notifications(@PathVariable Long userId,
                                                     @RequestParam(defaultValue = "true") boolean markRead,
                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        List<Notification> list = userBehaviorService.notifications(userId, markRead);
        long unread = list.stream().filter(n -> !n.isRead()).count();
        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("unread", unread);
        return Result.ok(data);
    }

    /**
     * 3.7 我发布的商品（含已售/下架，按时间倒序；“我的-我发布的”用）。
     */
    @GetMapping("/{userId}/published")
    public Result<Map<String, List<Item>>> published(@PathVariable Long userId,
                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        return Result.ok(Map.of("list", itemMapper.findBySellerId(userId)));
    }

    /**
     * 3.8 我购买的商品（议价会话 ACCEPTED 的成交商品，按成交时间倒序；“我的-我购买的”用）。
     */
    @GetMapping("/{userId}/purchased")
    public Result<Map<String, List<Item>>> purchased(@PathVariable Long userId,
                                                     @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSelf(userId, auth);
        return Result.ok(Map.of("list", bargainSessionMapper.findAcceptedItemsByBuyer(userId)));
    }

    /**
     * 鉴权：Token 对应的登录用户必须与路径 userId 一致，防止越权访问他人数据。
     */
    private void requireSelf(Long userId, String auth) {
        User user = authService.getUserByToken(AuthTokenUtil.extract(auth));
        if (user == null) {
            throw new UnauthorizedException("请先登录");
        }
        if (!user.getId().equals(userId)) {
            throw new ForbiddenException("无权访问其他用户的数据");
        }
    }
}
