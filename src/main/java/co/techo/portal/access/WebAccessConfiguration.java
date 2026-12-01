package co.techo.portal.access;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebAccessConfiguration implements WebMvcConfigurer {

    private final AccessInterceptor interceptor;
    private final CallerArgumentResolver callers;

    public WebAccessConfiguration(AccessInterceptor interceptor, CallerArgumentResolver callers) {
        this.interceptor = interceptor;
        this.callers = callers;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(callers);
    }
}
