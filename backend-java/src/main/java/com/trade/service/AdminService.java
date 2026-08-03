package com.trade.service;

import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.mapper.BargainMessageMapper;
import com.trade.mapper.BargainSessionMapper;
import com.trade.mapper.ItemMapper;
import com.trade.mapper.UserLogMapper;
import com.trade.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端服务：平台统计、商品管理（上下架）、用户管理（列表/角色/删除）。
 * 仅管理员可调用（权限校验在 AdminController 中基于 Token 完成）。
 */
@Service
public class AdminService {

    /** 商品状态：在售 */
    public static final String STATUS_ON_SALE = "ON_SALE";
    /** 商品状态：已售 */
    public static final String STATUS_SOLD = "SOLD";
    /** 商品状态：下架 */
    public static final String STATUS_OFF = "OFF";

    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final UserLogMapper userLogMapper;
    private final BargainSessionMapper bargainSessionMapper;
    private final BargainMessageMapper bargainMessageMapper;

    public AdminService(ItemMapper itemMapper, UserMapper userMapper,
                        UserLogMapper userLogMapper,
                        BargainSessionMapper bargainSessionMapper,
                        BargainMessageMapper bargainMessageMapper) {
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
        this.userLogMapper = userLogMapper;
        this.bargainSessionMapper = bargainSessionMapper;
        this.bargainMessageMapper = bargainMessageMapper;
    }

    /**
     * 平台统计：商品总数/在售/已售/下架、用户总数、管理员数、各类别在售商品数。
     * 全部基于 SQL 聚合，避免把全表加载进内存。
     */
    public Map<String, Object> stats() {
        Map<String, Object> stat = new HashMap<>();
        stat.put("itemTotal", itemMapper.countAll());

        Map<String, Long> statusCount = new HashMap<>();
        for (Map<String, Object> row : itemMapper.countByStatus()) {
            statusCount.put(String.valueOf(row.get("status")),
                    ((Number) row.get("cnt")).longValue());
        }
        stat.put("itemOnSale", statusCount.getOrDefault(STATUS_ON_SALE, 0L));
        stat.put("itemSold", statusCount.getOrDefault(STATUS_SOLD, 0L));
        stat.put("itemOff", statusCount.getOrDefault(STATUS_OFF, 0L));

        stat.put("userTotal", userMapper.countAll());
        stat.put("adminCount", userMapper.countByRole(User.ROLE_ADMIN));

        Map<String, Long> categoryCount = new HashMap<>();
        for (Map<String, Object> row : itemMapper.countByCategoryOnSale()) {
            categoryCount.put(String.valueOf(row.get("category")),
                    ((Number) row.get("cnt")).longValue());
        }
        stat.put("categoryCount", categoryCount);
        return stat;
    }

    /** 全部商品（含已售/下架） */
    public List<Item> listItems() {
        return itemMapper.findAllForAdmin();
    }

    /**
     * 更新商品状态（上架/下架/标记已售）。
     *
     * @throws IllegalArgumentException 目标状态非法时
     */
    public void updateItemStatus(Long itemId, String status) {
        if (itemMapper.findById(itemId) == null) {
            throw new IllegalArgumentException("商品不存在：" + itemId);
        }
        if (!(STATUS_ON_SALE.equals(status) || STATUS_OFF.equals(status) || STATUS_SOLD.equals(status))) {
            throw new IllegalArgumentException("非法商品状态：" + status);
        }
        itemMapper.updateStatus(itemId, status);
    }

    /** 全部用户 */
    public List<User> listUsers() {
        return userMapper.findAll();
    }

    /**
     * 设置用户角色（USER/ADMIN）。
     *
     * @throws IllegalArgumentException 目标不存在或角色非法时
     */
    public void setUserRole(Long userId, String role) {
        if (userMapper.findById(userId) == null) {
            throw new IllegalArgumentException("用户不存在：" + userId);
        }
        if (!(User.ROLE_USER.equals(role) || User.ROLE_ADMIN.equals(role))) {
            throw new IllegalArgumentException("非法角色：" + role);
        }
        userMapper.updateRole(userId, role);
    }

    /**
     * 删除用户：事务内级联清理其收藏/浏览记录与议价会话（含消息），
     * 避免删除用户后留下悬空引用导致脏数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long userId) {
        if (userMapper.findById(userId) == null) {
            throw new IllegalArgumentException("用户不存在：" + userId);
        }
        // 先清理该买家发起的议价会话及其消息
        List<Long> sessionIds = bargainSessionMapper.findIdsByBuyerId(userId);
        if (!sessionIds.isEmpty()) {
            bargainMessageMapper.deleteBySessionIds(sessionIds);
        }
        bargainSessionMapper.deleteByBuyerId(userId);
        // 再清理行为日志，最后删除用户
        userLogMapper.deleteByUserId(userId);
        userMapper.deleteById(userId);
    }
}
