package com.trade.controller;

import com.trade.dto.Result;
import com.trade.entity.Item;
import com.trade.entity.User;
import com.trade.exception.ForbiddenException;
import com.trade.service.AdminService;
import com.trade.service.AuthService;
import com.trade.util.AuthTokenUtil;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端接口：仅管理员（role=ADMIN）可调用，权限统一基于请求头 Token 校验，
 * 非管理员抛 ForbiddenException 由全局异常处理器返回 code=403。
 * <pre>
 *   GET  /api/admin/stats                           平台统计
 *   GET  /api/admin/items                           全部商品（含已售/下架）
 *   PUT  /api/admin/items/{id}/status               商品上下架/标记已售  {status: ON_SALE|OFF|SOLD}
 *   GET  /api/admin/users                           全部用户
 *   PUT  /api/admin/users/{id}/role                 设置角色  {role: USER|ADMIN}
 *   DELETE /api/admin/users/{id}                    删除用户
 * </pre>
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AuthService authService;

    public AdminController(AdminService adminService, AuthService authService) {
        this.adminService = adminService;
        this.authService = authService;
    }

    /** 平台统计 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        return Result.ok(adminService.stats());
    }

    /** 全部商品（含已售/下架） */
    @GetMapping("/items")
    public Result<List<Item>> items(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        return Result.ok(adminService.listItems());
    }

    /** 商品上下架/标记已售 */
    @PutMapping("/items/{id}/status")
    public Result<Boolean> updateItemStatus(@PathVariable Long id,
                                            @RequestBody Map<String, String> body,
                                            @RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        adminService.updateItemStatus(id, body == null ? null : body.get("status"));
        return Result.ok(Boolean.TRUE);
    }

    /** 全部用户 */
    @GetMapping("/users")
    public Result<List<User>> users(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        return Result.ok(adminService.listUsers());
    }

    /** 设置用户角色 */
    @PutMapping("/users/{id}/role")
    public Result<Boolean> setUserRole(@PathVariable Long id,
                                       @RequestBody Map<String, String> body,
                                       @RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        adminService.setUserRole(id, body == null ? null : body.get("role"));
        return Result.ok(Boolean.TRUE);
    }

    /** 删除用户 */
    @DeleteMapping("/users/{id}")
    public Result<Boolean> deleteUser(@PathVariable Long id,
                                      @RequestHeader(value = "Authorization", required = false) String auth) {
        User admin = requireAdmin(auth);
        if (admin.getId().equals(id)) {
            throw new IllegalArgumentException("不能删除当前登录的管理员账号");
        }
        adminService.deleteUser(id);
        return Result.ok(Boolean.TRUE);
    }

    /** 从 Token 换取管理员身份；非管理员抛 403 */
    private User requireAdmin(String auth) {
        User admin = authService.getAdminByToken(AuthTokenUtil.extract(auth));
        if (admin == null) {
            throw new ForbiddenException("无管理员权限");
        }
        return admin;
    }
}
