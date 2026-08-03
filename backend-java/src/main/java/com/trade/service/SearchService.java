package com.trade.service;

import com.trade.dto.PageResult;
import com.trade.entity.Item;
import com.trade.mapper.ItemMapper;
import com.trade.util.LevenshteinUtil;
import com.trade.util.SynonymLoader;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 商品搜索服务：支持 模糊关键词 + 同义词扩展 + 价格区间 + 排序 + 分页。
 * <p>
 * 关键词命中链路：
 * 1. SynonymLoader 同义词扩展（如"自行车" -> [自行车, 单车, 山地车]）；
 * 2. SQL LIKE 模糊匹配 name/description，得到候选集；
 * 3. LevenshteinUtil 编辑距离做二次模糊过滤；
 * 4. Java 侧排序 + 内存分页。
 * 无关键词时走纯 SQL 分页。
 */
@Service
public class SearchService {

    private final ItemMapper itemMapper;
    private final SynonymLoader synonymLoader;

    public SearchService(ItemMapper itemMapper, SynonymLoader synonymLoader) {
        this.itemMapper = itemMapper;
        this.synonymLoader = synonymLoader;
    }

    /**
     * 搜索商品（搜索 + 筛选 + 排序 + 分页）。
     *
     * @param keyword   关键词（可空，支持同义词）
     * @param category  类别精确匹配（可空）
     * @param minPrice  最低价（可空）
     * @param maxPrice  最高价（可空）
     * @param sortBy    排序字段：price / created_at（默认 created_at）
     * @param sortOrder 排序方向：asc / desc（默认 desc）
     * @param page      页码（默认 1）
     * @param size      每页条数（默认 12）
     * @return 分页结果
     */
    public PageResult<Item> search(String keyword, String category,
                                   BigDecimal minPrice, BigDecimal maxPrice,
                                   String sortBy, String sortOrder,
                                   int page, int size) {
        // ---- 参数归一化与白名单校验（防止 SQL 注入） ----
        if (page < 1) {
            page = 1;
        }
        size = Math.max(1, Math.min(size, 100));
        // 排序字段白名单：仅允许 price / created_at
        String sortCol = "price".equalsIgnoreCase(sortBy) ? "price" : "created_at";
        // 排序方向白名单：仅允许 asc / desc
        String sortDir = "asc".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        String cat = (category == null || category.isBlank()) ? null : category.trim();
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        // ---- 无关键词：直接走 SQL 分页 ----
        if (kw == null) {
            long total = itemMapper.countByFilter(cat, minPrice, maxPrice);
            List<Item> list = itemMapper.findPage(cat, minPrice, maxPrice, sortCol, sortDir,
                    (page - 1) * size, size);
            return new PageResult<>(total, page, size, list);
        }

        // ---- 有关键词：同义词扩展 -> SQL 候选 -> 编辑距离过滤 -> Java 分页 ----
        List<String> keywords = synonymLoader.expand(kw);
        List<Item> candidates = itemMapper.searchByKeyword(keywords, cat, minPrice, maxPrice);

        // 编辑距离级模糊过滤：任一扩展词命中商品名/描述即保留
        List<Item> matched = candidates.stream()
                .filter(item -> keywords.stream().anyMatch(k ->
                        LevenshteinUtil.fuzzyMatch(item.getName(), k)
                                || (item.getDescription() != null
                                && LevenshteinUtil.fuzzyMatch(item.getDescription(), k))))
                .collect(Collectors.toList());

        // 排序
        Comparator<Item> comparator = buildComparator(sortCol, sortDir);
        matched.sort(comparator);

        // 内存分页
        long total = matched.size();
        int from = Math.min((page - 1) * size, (int) total);
        int to = Math.min(from + size, (int) total);
        List<Item> pageList = new ArrayList<>(matched.subList(from, to));
        return new PageResult<>(total, page, size, pageList);
    }

    /** 构造排序比较器（价格/时间，升/降序；null 恒排最后） */
    private Comparator<Item> buildComparator(String sortCol, String sortDir) {
        Comparator<Item> base = "price".equals(sortCol)
                ? Comparator.comparing(Item::getPrice,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                : Comparator.comparing(Item::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()));
        return "DESC".equals(sortDir) ? Comparator.nullsLast(base.reversed()) : base;
    }
}
