package com.trade.mapper;

import com.trade.entity.BargainMessage;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 议价消息 Mapper（注解式 SQL）。
 */
@Mapper
public interface BargainMessageMapper {

    /** 追加一条议价消息（出价/还价/接受/拒绝），回填自增主键 */
    @Insert("INSERT INTO bargain_message(session_id, sender, role, price, content, created_at) " +
            "VALUES(#{sessionId}, #{sender}, #{role}, #{price}, #{content}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(BargainMessage message);

    /** 查询会话全部消息（按时间正序，前端聊天窗顺序展示） */
    @Select("SELECT * FROM bargain_message WHERE session_id = #{sessionId} ORDER BY created_at ASC, id ASC")
    List<BargainMessage> findBySessionId(@Param("sessionId") Long sessionId);

    /** 批量删除指定会话的消息（管理端删除用户时级联清理） */
    @Delete("<script>" +
            "DELETE FROM bargain_message WHERE session_id IN " +
            "<foreach collection='sessionIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>" +
            "</script>")
    int deleteBySessionIds(@Param("sessionIds") List<Long> sessionIds);
}
