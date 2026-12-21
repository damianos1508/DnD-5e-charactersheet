package dev.charsheet;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * In the image, the built frontend lies in {@code static/}. Its pages exist only in the browser, so a reload or a
 * bookmark of one gets the app itself, which then shows the page.
 */
@Controller
class FrontendController {

    @GetMapping("/characters/**")
    String page() {
        return "forward:/index.html";
    }
}
