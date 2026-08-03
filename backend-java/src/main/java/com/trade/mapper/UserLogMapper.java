package com.trade.mapper;

import com.trade.entity.Item;
import com.trade.entity.UserLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户行为日志 Mapper（收藏/浏览，驱动长期记忆推送）。
 */
@Mapper
public interface UserLogMapper {

    /**
     * 新增行为日志。INSERT IGNORE 依赖表上的唯一键
     * uk_user_item_action(user_id, item_id, action_type) 去重。
     */
    @Insert("INSERT IGNORE INTO user_log(user_id, item_id, action_type, created_at) " +
            "VALUES(#{userId}, #{itemId}, #{actionType}, NOW())")
    int insert(UserLog log);

    /** 删除一条行为日志（取消收藏） */
    @Delete("DELETE FROM user_log WHERE user_id = #{userId} AND item_id = #{itemId} AND action_type = #{actionType}")
    int delete(@Param("userId") Long userId,
               @Param("itemId") Long itemId,
               @Param("actionType") String actionType);

    /** 删除用户全部行为日志（管理端删除用户时级联清理） */
    @Delete("DELETE FROM user_log WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /** 查询用户全部行为日志（推送用，按时间倒序） */
    @Select("SELECT * FROM user_log WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<UserLog> findByUser(@Param("userId") Long userId);

    /** 联表查询用户某类行为对应的商品列表（收藏列表/浏览记录） */
    @Select("SELECT i.* FROM user_log l JOIN item i ON l.item_id = i.id " +
            "WHERE l.user_id = #{userId} AND l.action_type = #{actionType} " +
            "ORDER BY l.created_at DESC, l.id DESC")
    List<Item> findItemsByUserAndAction(@Param("userId") Long userId,
                                        @Param("actionType") String actionType);
}
