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

    /**
     * 删除某商品上与指定用户相关的会话（“重新议价”用）。
     * 买家发起“重新议价”时，删除该商品上自己参与的旧会话（含 REJECTED/ACCEPTED），
     * 使商品回到“未议价”状态，避免轮询拉回旧会话导致界面闪回。
     */
    @Delete("DELETE b FROM bargain_session b JOIN item i ON b.item_id = i.id " +
            "WHERE b.item_id = #{itemId} AND (b.buyer_id = #{userId} OR i.seller_id = #{userId})")
    int deleteByItemAndParty(@Param("itemId") Long itemId, @Param("userId") Long userId);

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

    /**
     * 查询某商品上、与指定用户相关的最近一个会话（买家视角：自己发起的；
     * 卖家视角：自己商品上被发起的）。消息页议价面板用。
     */
    @Select("SELECT b.* FROM bargain_session b JOIN item i ON b.item_id = i.id " +
            "WHERE b.item_id = #{itemId} AND (b.buyer_id = #{userId} OR i.seller_id = #{userId}) " +
            "ORDER BY b.id DESC LIMIT 1")
    BargainSession findLatestByItemAndParty(@Param("itemId") Long itemId, @Param("userId") Long userId);

    /**
     * 查询某买家已成交（ACCEPTED）的商品列表（“我的-我购买的”用）。
     * JOIN item 直接返回商品，按成交时间倒序。
     */
    @Select("SELECT i.* FROM bargain_session b JOIN item i ON b.item_id = i.id " +
            "WHERE b.buyer_id = #{buyerId} AND b.status = 'ACCEPTED' " +
            "ORDER BY b.updated_at DESC, b.id DESC")
    List<com.trade.entity.Item> findAcceptedItemsByBuyer(@Param("buyerId") Long buyerId);
}
