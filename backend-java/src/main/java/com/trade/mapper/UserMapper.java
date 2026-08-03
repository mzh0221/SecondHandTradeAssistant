package com.trade.mapper;

import com.trade.entity.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户 Mapper（注解式 SQL）。
 * 注意：users 是 MySQL 保留字，表名必须加反引号。
 */
@Mapper
public interface UserMapper {

    /** 按主键查询用户 */
    @Select("SELECT * FROM users WHERE id = #{id}")
    User findById(@Param("id") Long id);

    /** 按登录用户名查询用户（登录校验用） */
    @Select("SELECT * FROM users WHERE username = #{username}")
    User findByUsername(@Param("username") String username);

    /** 新增用户（注册），回填自增主键 */
    @Insert("INSERT INTO users(username, name, password_hash, role, avatar) "
            + "VALUES(#{username}, #{name}, #{passwordHash}, #{role}, #{avatar})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    /** 全部用户列表（管理端用） */
    @Select("SELECT * FROM users ORDER BY id ASC")
    List<User> findAll();

    /** 更新用户角色（管理端用：普通用户 <-> 管理员） */
    @Update("UPDATE users SET role = #{role} WHERE id = #{id}")
    int updateRole(@Param("id") Long id, @Param("role") String role);

    /** 删除用户（管理端用） */
    @Delete("DELETE FROM users WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /** 用户总数（管理端统计用） */
    @Select("SELECT COUNT(*) FROM users")
    long countAll();

    /** 指定角色用户数（管理端统计用） */
    @Select("SELECT COUNT(*) FROM users WHERE role = #{role}")
    long countByRole(@Param("role") String role);
}
