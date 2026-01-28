package com.interview.push.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.push.entity.SysUser;

/**
 * 用户服务接口
 */
public interface SysUserService extends IService<SysUser> {
    
    /**
     * 根据用户名查询用户
     */
    SysUser getByUsername(String username);
    
    /**
     * 登录
     */
    SysUser login(String username, String password);
}
