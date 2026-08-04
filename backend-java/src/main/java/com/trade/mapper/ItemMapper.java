package com.trade.mapper;

import com.trade.entity.Item;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品 Mapper（注解式 SQL）。
 * 说明：排序字段不使用 ${} 拼接，而是通过 <choose> 硬编码白名单分支（price/created_at），
 * 从根本上消除 SQL 注入风险；排序方向同样限定为 ASC/DESC 字面量。
 */
@Mapper
public interface ItemMapper {

    /** 按主键查询（不限状态，详情页需要） */
    @Select("SELECT * FROM item WHERE id = #{id}")
    Item findById(@Param("id") Long id);

    /** 按 ID 集合批量查询（推送/联查用，避免 N+1） */
    @Select("<script>" +
            "SELECT * FROM item WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            "</script>")
    List<Item> findByIds(@Param("ids") List<Long> ids);

    /**
     * 条件分页查询（默认只返回在售商品，支持类别/价格区间过滤与排序）。
     * 排序白名单：sortBy 仅允许 price/created_at，sortOrder 仅允许 ASC/DESC，其余回退默认值。
     */
    @Select("<script>" +
            "SELECT * FROM item WHERE status = 'ON_SALE'" +
            "<if test='category != null and category != \"\"'> AND category = #{category}</if>" +
            "<if test='minPrice != null'> AND price &gt;= #{minPrice}</if>" +
            "<if test='maxPrice != null'> AND price &lt;= #{maxPrice}</if>" +
            " ORDER BY " +
            "<choose>" +
            "<when test='sortBy == \"price\"'>price</when>" +
            "<otherwise>created_at</otherwise>" +
            "</choose>" +
            " " +
            "<choose>" +
            "<when test='sortOrder == \"ASC\"'>ASC</when>" +
            "<otherwise>DESC</otherwise>" +
            "</choose>" +
            ", id DESC" +
            " LIMIT #{offset}, #{size}" +
            "</script>")
    List<Item> findPage(@Param("category") String category,
                        @Param("minPrice") BigDecimal minPrice,
                        @Param("maxPrice") BigDecimal maxPrice,
                        @Param("sortBy") String sortBy,
                        @Param("sortOrder") String sortOrder,
                        @Param("offset") int offset,
                        @Param("size") int size);

    /** 条件总数统计（与 findPage 条件一致） */
    @Select("<script>" +
            "SELECT COUNT(*) FROM item WHERE status = 'ON_SALE'" +
            "<if test='category != null and category != \"\"'> AND category = #{category}</if>" +
            "<if test='minPrice != null'> AND price &gt;= #{minPrice}</if>" +
            "<if test='maxPrice != null'> AND price &lt;= #{maxPrice}</if>" +
            "</script>")
    long countByFilter(@Param("category") String category,
                       @Param("minPrice") BigDecimal minPrice,
                       @Param("maxPrice") BigDecimal maxPrice);

    /**
     * 关键词模糊查询：对每个扩展词做 name/description 的 LIKE 匹配，
     * 返回候选集供 SearchService 再做同义词/编辑距离级过滤与 Java 侧分页。
     */
    @Select("<script>" +
            "SELECT * FROM item WHERE status = 'ON_SALE'" +
            "<if test='category != null and category != \"\"'> AND category = #{category}</if>" +
            "<if test='minPrice != null'> AND price &gt;= #{minPrice}</if>" +
            "<if test='maxPrice != null'> AND price &lt;= #{maxPrice}</if>" +
            "<foreach collection='keywords' item='kw' open=' AND (' close=')' separator=' OR '>" +
            "name LIKE CONCAT('%', #{kw}, '%') OR description LIKE CONCAT('%', #{kw}, '%')" +
            "</foreach>" +
            "</script>")
    List<Item> searchByKeyword(@Param("keywords") List<String> keywords,
                               @Param("category") String category,
                               @Param("minPrice") BigDecimal minPrice,
                               @Param("maxPrice") BigDecimal maxPrice);

    /** 查询某类别（可选成色）在售商品的价格列表（价格评估用） */
    @Select("<script>" +
            "SELECT price FROM item WHERE category = #{category} AND status = 'ON_SALE'" +
            "<if test='condition != null and condition != \"\"'> AND item_condition = #{condition}</if>" +
            "</script>")
    List<BigDecimal> findPricesByCategoryOnSale(@Param("category") String category,
                                                @Param("condition") String condition);

    /** 查询某类别全部在售商品（推送用） */
    @Select("SELECT * FROM item WHERE category = #{category} AND status = 'ON_SALE'")
    List<Item> findOnSaleByCategory(@Param("category") String category);

    /** 查询全部商品（含已售/下架，管理端用，按时间倒序） */
    @Select("SELECT * FROM item ORDER BY created_at DESC, id DESC")
    List<Item> findAllForAdmin();

    /** 查询某卖家发布的全部商品（含已售/下架，按时间倒序；“我的-我发布的”用） */
    @Select("SELECT * FROM item WHERE seller_id = #{sellerId} ORDER BY created_at DESC, id DESC")
    List<Item> findBySellerId(@Param("sellerId") Long sellerId);

    /** 各状态商品数量（管理端统计用） */
    @Select("SELECT status, COUNT(*) AS cnt FROM item GROUP BY status")
    List<java.util.Map<String, Object>> countByStatus();

    /** 在售商品总数（管理端统计用） */
    @Select("SELECT COUNT(*) FROM item")
    long countAll();

    /** 各类别在售商品数量（管理端统计用） */
    @Select("SELECT category, COUNT(*) AS cnt FROM item WHERE status = 'ON_SALE' GROUP BY category")
    List<java.util.Map<String, Object>> countByCategoryOnSale();

    /** 新增商品，回填自增主键 */
    @Insert("INSERT INTO item(name, category, item_condition, price, description, seller, seller_id, status, created_at) " +
            "VALUES(#{name}, #{category}, #{itemCondition}, #{price}, #{description}, #{seller}, #{sellerId}, #{status}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Item item);

    /** 更新商品状态（ON_SALE/SOLD/OFF） */
    @Update("UPDATE item SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    /**
     * 条件更新：仅在商品仍为 ON_SALE 时置为指定状态（防并发"一物多卖"）。
     *
     * @return 影响行数：1=更新成功；0=商品已非在售（可能已被他人成交），调用方应拒绝操作
     */
    @Update("UPDATE item SET status = #{status} WHERE id = #{id} AND status = 'ON_SALE'")
    int updateStatusIfOnSale(@Param("id") Long id, @Param("status") String status);
}
