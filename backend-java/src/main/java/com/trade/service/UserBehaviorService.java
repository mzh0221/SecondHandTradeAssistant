package com.trade.service;

import com.trade.dto.Notification;
import com.trade.dto.Recommendation;
import com.trade.entity.Item;
import com.trade.entity.UserLog;
import com.trade.mapper.ItemMapper;
import com.trade.mapper.UserLogMapper;
import com.trade.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户行为服务：收藏/取消收藏、收藏列表、记录浏览、浏览列表。
 * <p>
 * 将原先散落在 UserController 中的业务逻辑收敛到 Service 层：
 * - 收藏切换采用"先 DELETE 看影响行数，为 0 再 INSERT IGNORE"的原子写法，
 *   消除并发双击下 count→insert/delete 竞态导致的收藏状态不一致；
 * - 对 userId/itemId 做存在性校验，错误统一抛 IllegalArgumentException 由全局处理器返回 400。
 */
@Service
public class UserBehaviorService {

    /** 行为类型：收藏 */
    public static final String ACTION_FAVORITE = "FAVORITE";
    /** 行为类型：浏览 */
    public static final String ACTION_BROWSE = "BROWSE";

    private final UserMapper userMapper;
    private final UserLogMapper userLogMapper;
    private final ItemMapper itemMapper;
    private final PushService pushService;

    public UserBehaviorService(UserMapper userMapper, UserLogMapper userLogMapper,
                               ItemMapper itemMapper, PushService pushService) {
        this.userMapper = userMapper;
        this.userLogMapper = userLogMapper;
        this.itemMapper = itemMapper;
        this.pushService = pushService;
    }

    /**
     * 收藏 / 取消收藏（再次收藏同一商品则取消）。
     *
     * @return true=已收藏；false=已取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(Long userId, Long itemId) {
        requireUser(userId);
        requireItem(itemId);
        // 原子切换：先删，删到说明原来已收藏（返回取消）；删不到说明未收藏，再插入（INSERT IGNORE 兜底并发）
        int deleted = userLogMapper.delete(userId, itemId, ACTION_FAVORITE);
        if (deleted > 0) {
            return false;
        }
        UserLog log = new UserLog();
        log.setUserId(userId);
        log.setItemId(itemId);
        log.setActionType(ACTION_FAVORITE);
        userLogMapper.insert(log);
        return true;
    }

    /** 收藏列表 */
    public List<Item> favorites(Long userId) {
        requireUser(userId);
        return userLogMapper.findItemsByUserAndAction(userId, ACTION_FAVORITE);
    }

    /** 记录浏览（INSERT IGNORE 去重） */
    @Transactional(rollbackFor = Exception.class)
    public void recordBrowse(Long userId, Long itemId) {
        requireUser(userId);
        requireItem(itemId);
        UserLog log = new UserLog();
        log.setUserId(userId);
        log.setItemId(itemId);
        log.setActionType(ACTION_BROWSE);
        userLogMapper.insert(log);
    }

    /** 浏览记录 */
    public List<Item> browse(Long userId) {
        requireUser(userId);
        return userLogMapper.findItemsByUserAndAction(userId, ACTION_BROWSE);
    }

    /** 主动推送：收藏/浏览类别的同类新上架（长期记忆） */
    public List<Recommendation> recommendations(Long userId) {
        requireUser(userId);
        return pushService.getRecommendations(userId);
    }

    /**
     * 推送消息（红点）。
     *
     * @param markRead 是否在返回后标记为已读：消息页查看传 true；导航栏未读统计传 false（只读不标记）
     */
    public List<Notification> notifications(Long userId, boolean markRead) {
        requireUser(userId);
        return pushService.getNotifications(userId, markRead);
    }

    /** 校验用户存在 */
    private void requireUser(Long userId) {
        if (userMapper.findById(userId) == null) {
            throw new IllegalArgumentException("用户不存在：userId=" + userId);
        }
    }

    /** 校验商品存在 */
    private void requireItem(Long itemId) {
        if (itemId == null) {
            throw new IllegalArgumentException("itemId 不能为空");
        }
        if (itemMapper.findById(itemId) == null) {
            throw new IllegalArgumentException("商品不存在：itemId=" + itemId);
        }
    }
}
