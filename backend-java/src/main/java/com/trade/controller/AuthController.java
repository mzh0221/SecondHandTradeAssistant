package com.trade.controller;

import com.trade.dto.LoginRequest;
import com.trade.dto.LoginResult;
import com.trade.dto.RegisterRequest;
import com.trade.dto.Result;
import com.trade.entity.User;
import com.trade.exception.UnauthorizedException;
import com.trade.service.AuthService;
import com.trade.util.AuthTokenUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册 / 登录 / 当前用户 / 登出。
 * <pre>
 *   POST /api/auth/register  注册 {username, name?, password}   -> {token, user}
 *   POST /api/auth/login     登录 {username, password}          -> {token, user}
 *   GET  /api/auth/me        当前用户（Header: Authorization: Bearer {token}） -> {user}
 *   POST /api/auth/logout    登出（Header: Authorization: Bearer {token}）     -> {ok:true}
 * </pre>
 * 错误约定：注册参数非法返回 400；登录失败/登录态失效返回 401（由全局异常处理器统一处理）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 注册：成功自动登录，返回 token + 用户信息 */
    @PostMapping("/register")
    public Result<LoginResult> register(@RequestBody RegisterRequest req) {
        if (req == null || req.getUsername() == null || req.getPassword() == null) {
            throw new IllegalArgumentException("用户名和密码不能为空");
        }
        User user = authService.register(req.getUsername(), req.getName(), req.getPassword());
        return Result.ok(new LoginResult(authService.createToken(user.getId()), user));
    }

    /** 登录：校验用户名密码，成功签发 token */
    @PostMapping("/login")
    public Result<LoginResult> login(@RequestBody LoginRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("请求参数缺失");
        }
        User user = authService.login(req.getUsername(), req.getPassword());
        if (user == null) {
            throw new UnauthorizedException("用户名或密码错误");
        }
        return Result.ok(new LoginResult(authService.createToken(user.getId()), user));
    }

    /** 当前用户：按 Authorization: Bearer {token} 换取用户信息 */
    @GetMapping("/me")
    public Result<User> me(@RequestHeader(value = "Authorization", required = false) String auth) {
        User user = authService.getUserByToken(AuthTokenUtil.extract(auth));
        if (user == null) {
            throw new UnauthorizedException("登录已失效，请重新登录");
        }
        return Result.ok(user);
    }

    /** 登出：销毁 token */
    @PostMapping("/logout")
    public Result<Boolean> logout(@RequestHeader(value = "Authorization", required = false) String auth) {
        authService.logout(AuthTokenUtil.extract(auth));
        return Result.ok(Boolean.TRUE);
    }
}
