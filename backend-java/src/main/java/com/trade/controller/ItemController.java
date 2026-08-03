package com.trade.controller;

import com.trade.dto.ExtractRequest;
import com.trade.dto.ExtractResult;
import com.trade.dto.ItemCreateRequest;
import com.trade.dto.ItemDetail;
import com.trade.dto.PageResult;
import com.trade.dto.Result;
import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.exception.UnauthorizedException;
import com.trade.service.AuthService;
import com.trade.service.ItemService;
import com.trade.service.SearchService;
import com.trade.util.AuthTokenUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 商品接口：列表搜索 / 详情（含价格评估）/ 发布（自动提取）/ 智能提取。
 */
@RestController
@RequestMapping("/api/items")
public class ItemController {

    private final ItemService itemService;
    private final SearchService searchService;
    private final AuthService authService;

    public ItemController(ItemService itemService, SearchService searchService, AuthService authService) {
        this.itemService = itemService;
        this.searchService = searchService;
        this.authService = authService;
    }

    /**
     * 1.1 查询商品列表（搜索 + 筛选 + 排序 + 分页）。
     */
    @GetMapping
    public Result<PageResult<Item>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false, defaultValue = "created_at") String sortBy,
            @RequestParam(required = false, defaultValue = "desc") String sortOrder,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "12") int size) {
        return Result.ok(searchService.search(keyword, category, minPrice, maxPrice,
                sortBy, sortOrder, page, size));
    }

    /**
     * 1.2 商品详情（含价格评估）。
     */
    @GetMapping("/{id}")
    public Result<ItemDetail> detail(@PathVariable Long id) {
        return Result.ok(itemService.getDetail(id));
    }

    /**
     * 1.3 发布商品（需登录，卖家身份取自 Token；自动提取：description 非空时提取，显式字段优先）。
     */
    @PostMapping
    public Result<Item> create(@RequestBody ItemCreateRequest req,
                               @RequestHeader(value = "Authorization", required = false) String auth) {
        User user = authService.getUserByToken(AuthTokenUtil.extract(auth));
        if (user == null) {
            throw new UnauthorizedException("请先登录后再发布商品");
        }
        // 卖家身份由 Token 决定，覆盖请求体中的 seller，防止冒充他人发布
        return Result.ok(itemService.create(req, user.getId(), user.getName()));
    }

    /**
     * 1.4 智能提取（发布页"智能提取"按钮）。
     */
    @PostMapping("/extract")
    public Result<ExtractResult> extract(@RequestBody ExtractRequest req) {
        return Result.ok(itemService.extractText(req.getText()));
    }
}
