package com.agileflow;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Lets the Angular app handle its own page routes. A reload on /boards/3 must return
 * the app's index page, not a 404. Keep this list in step with frontend/src/app/app.routes.ts.
 * The page itself is only present when the web app is built into the jar (see the Dockerfile).
 */
@Controller
class WebAppRoutes {

    @GetMapping({"/login", "/register", "/boards", "/boards/{boardId}"})
    String index() {
        return "forward:/index.html";
    }
}
