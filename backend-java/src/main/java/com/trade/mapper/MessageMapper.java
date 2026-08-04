package com.trade.mapper;

import com.trade.entity.Message;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 站内信 Mapper。
 */
public interface MessageMapper {

    /** 发送消息，回填自增主键 */
    @Insert("INSERT INTO message(sender_id, receiver_id, content, item_id, is_read, created_at) " +
            "VALUES(#{senderId}, #{receiverId}, #{content}, #{itemId}, 0, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Message message);

    /** 查询两个用户之间的全部往来消息（按时间升序） */
    @Select("SELECT * FROM message " +
            "WHERE (sender_id = #{userId} AND receiver_id = #{otherId}) " +
            "   OR (sender_id = #{otherId} AND receiver_id = #{userId}) " +
            "ORDER BY created_at ASC, id ASC")
    List<Message> findBetween(@Param("userId") Long userId, @Param("otherId") Long otherId);

    /** 查询某用户的全部相关消息（发出或收到，按时间倒序，用于聚合会话列表） */
    @Select("SELECT * FROM message WHERE sender_id = #{userId} OR receiver_id = #{userId} " +
            "ORDER BY created_at DESC, id DESC")
    List<Message> findRelated(@Param("userId") Long userId);

    /** 将某用户收到的、来自另一用户的消息全部标记已读 */
    @Update("UPDATE message SET is_read = 1 WHERE sender_id = #{otherId} AND receiver_id = #{userId} AND is_read = 0")
    int markRead(@Param("userId") Long userId, @Param("otherId") Long otherId);

    /** 某用户未读消息总数（导航栏红点） */
    @Select("SELECT COUNT(*) FROM message WHERE receiver_id = #{userId} AND is_read = 0")
    long countUnread(@Param("userId") Long userId);

    /** 删除某用户的全部消息（管理端删除用户时级联清理） */
    @Delete("DELETE FROM message WHERE sender_id = #{userId} OR receiver_id = #{userId}")
    int deleteByUser(@Param("userId") Long userId);
}
