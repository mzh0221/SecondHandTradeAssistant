package com.trade.mapper;

import com.trade.entity.BargainSession;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

/**
 * 议价会话 Mapper（注解式 SQL）。
 */
@Mapper
public interface BargainSessionMapper {

    /** 新建会话，回填自增主键 */
    @Insert("INSERT INTO bargain_session(item_id, buyer_id, seller_name, item_name, current_price, status, created_at, updated_at) " +
            "VALUES(#{itemId}, #{buyerId}, #{sellerName}, #{itemName}, #{currentPrice}, #{status}, NOW(), NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(BargainSession session);

    /** 按主键查询会话 */
    @Select("SELECT * FROM bargain_session WHERE id = #{id}")
    BargainSession findById(@Param("id") Long id);

    /** 更新会话状态（NEGOTIATING/ACCEPTED/REJECTED） */
    @Update("UPDATE bargain_session SET status = #{status}, updated_at = NOW() WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    /** 更新当前协商价 */
    @Update("UPDATE bargain_session SET current_price = #{price}, updated_at = NOW() WHERE id = #{id}")
    int updatePrice(@Param("id") Long id, @Param("price") BigDecimal price);

    /** 删除某买家发起的全部会话（管理端删除用户时级联清理） */
    @Delete("DELETE FROM bargain_session WHERE buyer_id = #{buyerId}")
    int deleteByBuyerId(@Param("buyerId") Long buyerId);

    /** 查询某买家发起的全部会话 ID（管理端删除用户时先清理其消息） */
    @Select("SELECT id FROM bargain_session WHERE buyer_id = #{buyerId}")
    List<Long> findIdsByBuyerId(@Param("buyerId") Long buyerId);

    /**
     * 查询某类别（可选成色）的历史成交价（status=ACCEPTED 会话的最终成交价）。
     * 价格评估用：课题进阶要求对比"同类商品历史成交价"。
     */
    @Select("<script>" +
            "SELECT b.current_price FROM bargain_session b JOIN item i ON b.item_id = i.id " +
            "WHERE b.status = 'ACCEPTED' AND i.category = #{category}" +
            "<if test='condition != null and condition != \"\"'> AND i.item_condition = #{condition}</if>" +
            " ORDER BY b.updated_at DESC" +
            "</script>")
    List<BigDecimal> findDealPricesByCategory(@Param("category") String category,
                                              @Param("condition") String condition);

    /** 统计某商品当前进行中的议价会话数（防同一商品重复议价） */
    @Select("SELECT COUNT(*) FROM bargain_session WHERE item_id = #{itemId} AND status = 'NEGOTIATING'")
    long countActiveByItem(@Param("itemId") Long itemId);

    /** 统计某买家对某商品进行中的议价会话数（防同一买家重复发起） */
    @Select("SELECT COUNT(*) FROM bargain_session WHERE item_id = #{itemId} AND buyer_id = #{buyerId} AND status = 'NEGOTIATING'")
    long countActiveByItemAndBuyer(@Param("itemId") Long itemId, @Param("buyerId") Long buyerId);
}
