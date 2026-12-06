package com.ansu.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 根路径与无扩展名的前端路由回退到 index.html。
 * 静态资源（/assets/**）由 StaticResourceConfig 直接返回，不经过这里。
 */
@Controller
public class SpaForwardController {

    @GetMapping({"/", "/login"})
    public String index() {
        return "forward:/index.html";
    }
}
