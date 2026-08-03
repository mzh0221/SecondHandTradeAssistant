package com.trade.service;

import com.trade.entity.User;
import com.trade.mapper.UserMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 认证服务：注册、登录、Token 发放与校验。
 * <p>
 * 设计说明：
 * 1. 密码使用 BCrypt 加盐哈希存储（spring-security-crypto，仅引入加密模块，不引入完整 Spring Security）；
 * 2. Token 为 UUID 随机串，服务端内存维护 token -> 会话（Demo 简化方案，重启即失效；
 *    生产环境建议改用 Redis 或 JWT 无状态令牌，见 docs/SUMMARY.md 改进方向）；
 * 3. Token 有效期 24 小时，校验时惰性清理过期会话；同一用户登录时自动失效旧 Token（单会话）；
 * 4. 注册时对用户名唯一性、格式与密码长度做校验。
 */
@Service
public class AuthService {

    /** 用户名合法字符：字母数字下划线，3~20 位 */
    private static final String USERNAME_PATTERN = "^[A-Za-z0-9_]{3,20}$";

    /** 密码最小长度 */
    private static final int PASSWORD_MIN = 6;
    private static final int PASSWORD_MAX = 32;

    /** Token 有效期 */
    private static final Duration TOKEN_TTL = Duration.ofHours(24);

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** token -> 会话（含用户与过期时间，内存令牌表，Demo 简化） */
    private final Map<String, Session> tokenStore = new ConcurrentHashMap<>();

    public AuthService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * 注册新用户：用户名唯一 + 格式校验，密码 BCrypt 哈希入库。
     *
     * @return 创建后的用户（含回填 id）
     */
    public User register(String username, String name, String password) {
        String uname = trim(username);
        String pwd = password == null ? "" : password;

        if (!uname.matches(USERNAME_PATTERN)) {
            throw new IllegalArgumentException("用户名须为 3~20 位字母、数字或下划线");
        }
        if (pwd.length() < PASSWORD_MIN || pwd.length() > PASSWORD_MAX) {
            throw new IllegalArgumentException("密码长度须为 6~32 位");
        }
        if (userMapper.findByUsername(uname) != null) {
            throw new IllegalArgumentException("用户名已被占用：" + uname);
        }

        User user = new User();
        user.setUsername(uname);
        user.setName((name == null || name.isBlank()) ? uname : trim(name));
        user.setPasswordHash(encoder.encode(pwd));
        user.setRole(User.ROLE_USER); // 注册用户默认普通用户
        userMapper.insert(user);
        return user;
    }

    /**
     * 登录校验：用户名存在且密码匹配返回用户，否则返回 null。
     */
    public User login(String username, String password) {
        if (username == null || password == null) {
            return null;
        }
        User user = userMapper.findByUsername(trim(username));
        if (user == null) {
            return null;
        }
        return encoder.matches(password, user.getPasswordHash()) ? user : null;
    }

    /**
     * 为用户生成新 Token：同一用户旧 Token 自动失效（单会话，防止旧 Token 泄露被滥用）。
     */
    public String createToken(Long userId) {
        // 使该用户已有会话全部失效（单会话约定）
        tokenStore.entrySet().removeIf(e -> e.getValue().userId.equals(userId));
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenStore.put(token, new Session(userId, Instant.now().plus(TOKEN_TTL)));
        return token;
    }

    /**
     * 校验 Token 并返回对应用户；无效或已过期返回 null（过期会话惰性清理）。
     */
    public User getUserByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session session = tokenStore.get(token);
        if (session == null) {
            return null;
        }
        if (session.expireAt.isBefore(Instant.now())) {
            tokenStore.remove(token); // 过期清理
            return null;
        }
        return userMapper.findById(session.userId);
    }

    /**
     * 校验 Token 对应的用户是否为管理员。
     *
     * @return 管理员用户；token 无效或非管理员返回 null
     */
    public User getAdminByToken(String token) {
        User user = getUserByToken(token);
        if (user == null || !User.ROLE_ADMIN.equals(user.getRole())) {
            return null;
        }
        return user;
    }

    /** 注销 Token */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            tokenStore.remove(token);
        }
    }

    /** 内存会话：用户 + 过期时间 */
    private static final class Session {
        final Long userId;
        final Instant expireAt;

        Session(Long userId, Instant expireAt) {
            this.userId = userId;
            this.expireAt = expireAt;
        }
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
