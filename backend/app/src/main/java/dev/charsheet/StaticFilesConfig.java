package dev.charsheet;

import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** How long browsers keep the files of the built frontend (ADR 19). */
@Configuration
class StaticFilesConfig implements WebMvcConfigurer {

    /**
     * The build names these files by their content, so a new version never reuses a name and a kept file never
     * goes stale. Everything else keeps Spring Security's "no-store", so a new version shows at once.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/_app/immutable/**")
                .addResourceLocations("classpath:/static/_app/immutable/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }
}
