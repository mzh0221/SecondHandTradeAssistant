package com.trade.service;

import com.trade.dto.Notification;
import com.trade.dto.Recommendation;
import com.trade.entity.Item;
import com.trade.entity.UserLog;
import com.trade.mapper.ItemMapper;
import com.trade.mapper.UserLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 主动推送服务（长期记忆驱动）。
 * <p>
 * 原理：用户收藏/浏览行为写入 user_log（长期记忆），
 * 推送时按用户收藏/浏览过的类别，找到"该类别最近交互之后新上架"且在售的同类商品，
 * 生成推荐列表与红点通知。
 * <p>
 * 说明：schema 中无独立通知表，通知由推荐结果实时生成；
 * 已读状态由后端内存维护（ConcurrentHashMap，Demo 简化方案，重启即清零）。
 */
@Service
public class PushService {

    /** 单次推荐上限 */
    private static final int MAX_RECOMMEND = 20;

    private final UserLogMapper userLogMapper;
    private final ItemMapper itemMapper;

    /** 已读商品ID集合：userId -> 已读 itemId 集合（内存态，Demo 简化） */
    private final Map<Long, Set<Long>> readItemIds = new ConcurrentHashMap<>();

    public PushService(UserLogMapper userLogMapper, ItemMapper itemMapper) {
        this.userLogMapper = userLogMapper;
        this.itemMapper = itemMapper;
    }

    /**
     * 主动推送：基于收藏/浏览类别，推荐同类新上架商品。
     *
     * @return 推荐列表 [{ item, reason }]
     */
    public List<Recommendation> getRecommendations(Long userId) {
        // 1. 汇总用户兴趣：类别 -> (该类别最近交互时间, 交互行为类型集合)
        Map<String, CategoryInterest> interests = new LinkedHashMap<>();
        Set<Long> interactedItemIds = new HashSet<>();
        List<UserLog> logs = userLogMapper.findByUser(userId);
        if (logs.isEmpty()) {
            return new ArrayList<>();
        }
        // 批量加载行为涉及的物品，避免逐条 N+1 查询
        Set<Long> logItemIds = new HashSet<>();
        for (UserLog log : logs) {
            if (log.getItemId() != null) {
                logItemIds.add(log.getItemId());
            }
        }
        Map<Long, Item> itemById = new LinkedHashMap<>();
        if (!logItemIds.isEmpty()) {
            for (Item it : itemMapper.findByIds(new ArrayList<>(logItemIds))) {
                itemById.put(it.getId(), it);
            }
        }
        for (UserLog log : logs) {
            Item item = itemById.get(log.getItemId());
            if (item == null) {
                continue; // 商品可能已被删除，跳过
            }
            interactedItemIds.add(item.getId());
            CategoryInterest interest = interests.computeIfAbsent(
                    item.getCategory(), k -> new CategoryInterest());
            interest.actions.add(log.getActionType());
            if (interest.lastTime == null
                    || (log.getCreatedAt() != null && log.getCreatedAt().isAfter(interest.lastTime))) {
                interest.lastTime = log.getCreatedAt();
            }
        }
        if (interests.isEmpty()) {
            return new ArrayList<>();
        }

        // 2. 每个兴趣类别找"新上架"（晚于该类别最近交互时间）且未交互过的在售商品
        List<Recommendation> result = new ArrayList<>();
        for (Map.Entry<String, CategoryInterest> e : interests.entrySet()) {
            String category = e.getKey();
            CategoryInterest interest = e.getValue();
            // 推荐原因：优先收藏，其次浏览
            String reason = interest.actions.contains("FAVORITE")
                    ? "因为您收藏过同类[" + category + "]商品"
                    : "因为您浏览过同类[" + category + "]商品";

            List<Item> items = itemMapper.findOnSaleByCategory(category);
            // 新上架优先（发布时间倒序）
            items.sort(Comparator.comparing(Item::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());

            // 第一路：严格"新上架"（晚于该类别最近交互时间）且未交互过的商品
            List<Item> fresh = new ArrayList<>();
            for (Item it : items) {
                if (interactedItemIds.contains(it.getId())) {
                    continue;
                }
                if (interest.lastTime != null && it.getCreatedAt() != null
                        && !it.getCreatedAt().isAfter(interest.lastTime)) {
                    continue;
                }
                fresh.add(it);
            }
            // 第二路（降级）：同类目下其他未交互过的在售商品
            // 保证演示与冷启动场景也能立即获得推荐；有新上架时 fresh 优先。
            List<Item> candidates = fresh.isEmpty() ? items : fresh;
            for (Item it : candidates) {
                if (interactedItemIds.contains(it.getId())) {
                    continue;
                }
                result.add(new Recommendation(it, reason));
                if (result.size() >= MAX_RECOMMEND) {
                    return result;
                }
            }
        }
        return result;
    }

    /**
     * 推送消息（红点）：由推荐结果生成通知列表与未读数。
     * <p>
     * markRead=true（消息页查看）时，先标记已读再返回，与站内信"打开即已读"行为一致；
     * markRead=false（导航栏未读统计）时只读不标记，保证新推送不会被轮询误吞。
     */
    public List<Notification> getNotifications(Long userId, boolean markRead) {
        List<Recommendation> recs = getRecommendations(userId);
        // 查看场景先标记已读，再基于最新已读集合构建返回结果
        if (markRead && !recs.isEmpty()) {
            readItemIds.computeIfAbsent(userId, k -> new HashSet<>())
                    .addAll(recs.stream().map(r -> r.getItem().getId()).toList());
        }
        Set<Long> read = readItemIds.getOrDefault(userId, Set.of());

        List<Notification> notifications = new ArrayList<>();
        for (Recommendation r : recs) {
            Item item = r.getItem();
            Notification n = new Notification();
            n.setId(item.getId());
            n.setItemId(item.getId());
            n.setContent("您关注的[" + item.getCategory() + "]有新品上架："
                    + item.getName() + "（" + item.getPrice() + "元）");
            n.setRead(read.contains(item.getId()));
            n.setCreatedAt(item.getCreatedAt());
            notifications.add(n);
        }
        return notifications;
    }

    /** 用户对某类别的兴趣摘要（最近交互时间 + 行为类型） */
    private static class CategoryInterest {
        LocalDateTime lastTime;
        Set<String> actions = new HashSet<>();
    }
}
