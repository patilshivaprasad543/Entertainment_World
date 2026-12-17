package com.example.demo.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the JSP views migrated from the React frontend.
 */
@Controller
public class JspPageController {

    @GetMapping({"/", "/index", "/index.html"})
    public String home() {
        return "index";
    }

    @GetMapping("/events-login")
    public String eventsLogin() {
        return "forward:/events-login.html";
    }

    @GetMapping("/brands-login")
    public String brandsLogin() {
        return "forward:/brands-login.html";
    }
}
